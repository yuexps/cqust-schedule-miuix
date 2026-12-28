import { connect } from "cloudflare:sockets";
import { server as wisp } from "@mercuryworkshop/wisp-js/server";

const APPLE_HOSTNAME_WHITELIST = [
  /^auth\.itunes\.apple\.com$/,
  /^buy\.itunes\.apple\.com$/,
  /^init\.itunes\.apple\.com$/,
  /^p\d+-buy\.itunes\.apple\.com$/,
  /^gsa\.apple\.com$/,
  /^developerservices2\.apple\.com$/,
];

wisp.options.hostname_whitelist = APPLE_HOSTNAME_WHITELIST;
wisp.options.port_whitelist = [443];
wisp.options.allow_direct_ip = false;
wisp.options.allow_private_ips = false;
wisp.options.allow_loopback_ips = false;
wisp.options.allow_udp_streams = false;
wisp.options.allow_tcp_streams = true;
wisp.options.wisp_version = 1;

class AsyncQueue<T> {
  private queue: T[] = [];
  private resolvers: Array<(value: T | null) => void> = [];
  private closed = false;

  put(value: T): void {
    if (this.closed) {
      return;
    }
    const resolver = this.resolvers.shift();
    if (resolver) {
      resolver(value);
      return;
    }
    this.queue.push(value);
  }

  async get(): Promise<T | null> {
    if (this.queue.length > 0) {
      return this.queue.shift() ?? null;
    }
    if (this.closed) {
      return null;
    }
    return await new Promise<T | null>((resolve) => {
      this.resolvers.push(resolve);
    });
  }

  close(): void {
    if (this.closed) {
      return;
    }
    this.closed = true;
    while (this.resolvers.length > 0) {
      const resolver = this.resolvers.shift();
      resolver?.(null);
    }
    this.queue.length = 0;
  }
}

class WorkerTCPSocket {
  hostname: string;
  port: number;

  private socket: Socket | null = null;
  private reader: ReadableStreamDefaultReader | null = null;
  private writer: WritableStreamDefaultWriter<Uint8Array> | null = null;
  private recvQueue = new AsyncQueue<Uint8Array>();

  constructor(hostname: string, port: number) {
    this.hostname = hostname;
    this.port = port;
  }

  async connect(): Promise<void> {
    this.socket = connect(
      { hostname: this.hostname, port: this.port },
      { secureTransport: "off", allowHalfOpen: false },
    );

    this.reader = this.socket.readable.getReader();
    this.writer = this.socket.writable.getWriter();

    void this.pumpReadable();
  }

  private async pumpReadable(): Promise<void> {
    if (!this.reader) {
      return;
    }

    try {
      while (true) {
        const { value, done } = await this.reader.read();
        if (done) {
          break;
        }
        if (value) {
          this.recvQueue.put(value instanceof Uint8Array ? value : new Uint8Array(value));
        }
      }
    } catch {
      // Ignore socket read errors and surface as stream close.
    } finally {
      this.recvQueue.close();
      await this.close();
    }
  }

  async recv(): Promise<Uint8Array | null> {
    return await this.recvQueue.get();
  }

  async send(data: Uint8Array | ArrayBuffer | ArrayBufferView): Promise<void> {
    if (!this.writer) {
      throw new Error("TCP socket writer is not ready");
    }

    let chunk: Uint8Array;
    if (data instanceof Uint8Array) {
      chunk = data;
    } else if (data instanceof ArrayBuffer) {
      chunk = new Uint8Array(data);
    } else {
      chunk = new Uint8Array(data.buffer, data.byteOffset, data.byteLength);
    }

    await this.writer.write(chunk);
  }

  async close(): Promise<void> {
    this.recvQueue.close();

    try {
      await this.reader?.cancel();
    } catch {
      // Ignore close errors.
    }

    try {
      await this.writer?.close();
    } catch {
      // Ignore close errors.
    }

    try {
      await this.socket?.close();
    } catch {
      // Ignore close errors.
    }

    this.reader = null;
    this.writer = null;
    this.socket = null;
  }

  pause(): void {}

  resume(): void {}
}

class WorkerWebSocketCompat {
  readonly OPEN = 1;

  onopen: ((event: Event) => void) | null = null;
  onmessage: ((event: MessageEvent) => void) | null = null;
  onclose: ((event: CloseEvent) => void) | null = null;

  private readonly socket: WebSocket;

  constructor(socket: WebSocket) {
    this.socket = socket;

    this.socket.addEventListener("open", (event) => {
      this.onopen?.(event as Event);
    });
    this.socket.addEventListener("message", (event) => {
      this.onmessage?.(event as MessageEvent);
    });
    this.socket.addEventListener("close", (event) => {
      this.onclose?.(event as CloseEvent);
    });
  }

  get readyState(): number {
    return this.socket.readyState;
  }

  get bufferedAmount(): number {
    // Workers WebSocket server side does not reliably expose bufferedAmount.
    // Returning 0 keeps wisp-js from stalling in its backpressure loop.
    return 0;
  }

  send(message: ArrayBuffer | ArrayBufferView | string): void {
    this.socket.send(message);
  }

  close(code?: number, reason?: string): void {
    this.socket.close(code, reason);
  }
}

class UnsupportedUDPSocket {
  hostname: string;
  port: number;

  constructor(hostname: string, port: number) {
    this.hostname = hostname;
    this.port = port;
  }

  async connect(): Promise<void> {
    throw new Error("UDP streams are disabled in this Worker demo");
  }

  async recv(): Promise<null> {
    return null;
  }

  async send(): Promise<void> {
    throw new Error("UDP streams are disabled in this Worker demo");
  }

  async close(): Promise<void> {}

  pause(): void {}

  resume(): void {}
}

function stripTrailingSlashToken(token: string): string {
  return token.replace(/\/+$/, "");
}

function timingSafeEqualString(a: string, b: string): boolean {
  const encoder = new TextEncoder();
  const aBytes = encoder.encode(a);
  const bBytes = encoder.encode(b);

  if (aBytes.length !== bBytes.length) {
    return false;
  }

  let diff = 0;
  for (let i = 0; i < aBytes.length; i += 1) {
    diff |= aBytes[i] ^ bBytes[i];
  }
  return diff === 0;
}

let passwordHashCache: { source: string; hash: string } | null = null;

async function sha256Hex(input: string): Promise<string> {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(input));
  return [...new Uint8Array(digest)]
    .map((byte) => byte.toString(16).padStart(2, "0"))
    .join("");
}

async function getExpectedToken(env: Env): Promise<string> {
  const runtimeEnv = env as unknown as {
    ACCESS_TOKEN_HASH?: unknown;
    ACCESS_PASSWORD?: unknown;
  };

  const rawHash = runtimeEnv.ACCESS_TOKEN_HASH;
  const hash = typeof rawHash === "string" ? rawHash.trim() : "";
  if (hash) {
    return hash;
  }

  const rawPassword = runtimeEnv.ACCESS_PASSWORD;
  const password = typeof rawPassword === "string" ? rawPassword.trim() : "";
  if (!password) {
    return "";
  }

  if (!passwordHashCache || passwordHashCache.source !== password) {
    passwordHashCache = {
      source: password,
      hash: await sha256Hex(password),
    };
  }

  return passwordHashCache.hash;
}

function isWebSocketUpgrade(request: Request): boolean {
  const upgrade = request.headers.get("Upgrade");
  return upgrade !== null && upgrade.toLowerCase() === "websocket";
}

async function handleWispSession(serverSocket: WebSocket, path: string): Promise<void> {
  const compatSocket = new WorkerWebSocketCompat(serverSocket);

  const conn = new wisp.ServerConnection(compatSocket as unknown as WebSocket, path, {
    TCPSocket: WorkerTCPSocket,
    UDPSocket: UnsupportedUDPSocket,
    ping_interval: 30,
    wisp_version: 1,
  });

  await conn.setup();
  await conn.run();
}

const LATEST_MANIFEST_URL = "https://cqust.msfxp.top/latest.json";
const PURE_IPA_FILENAME_REGEX = /^cqust-schedule-[a-zA-Z0-9._-]+-ios-arm64-unsigned\.ipa$/;
const ALLOWED_IPA_HOSTS = new Map<string, string>([
  ["github.com", "/yuexps/cqust-schedule-miuix/releases/download/"],
  ["gitee.com", "/yuexps/cqust-schedule-miuix/releases/download/"],
]);

type ManifestAsset = {
  name?: unknown;
  size?: unknown;
  sha256?: unknown;
  github_download_url?: unknown;
  gitee_download_url?: unknown;
};

type ManifestPayload = {
  tag_name?: unknown;
  name?: unknown;
  assets?: unknown;
};

type PureIpaInfo = {
  tagName: string;
  fileName: string;
  size: number;
  sha256: string;
  githubUrl: string;
  giteeUrl: string;
};

function isAllowedIpaUrl(rawUrl: unknown, expectedFileName: string): rawUrl is string {
  if (typeof rawUrl !== "string" || !rawUrl.trim()) {
    return false;
  }
  try {
    const parsed = new URL(rawUrl);
    if (parsed.protocol !== "https:") {
      return false;
    }
    const requiredPrefix = ALLOWED_IPA_HOSTS.get(parsed.hostname);
    if (!requiredPrefix || !parsed.pathname.startsWith(requiredPrefix)) {
      return false;
    }
    return parsed.pathname.endsWith(`/${expectedFileName}`);
  } catch {
    return false;
  }
}

async function resolveLatestPureIpa(): Promise<PureIpaInfo> {
  const response = await fetch(LATEST_MANIFEST_URL, {
    headers: { Accept: "application/json" },
    cf: { cacheTtl: 60, cacheEverything: true },
  });
  if (!response.ok) {
    throw new Error(`Failed to fetch latest.json: HTTP ${response.status}`);
  }
  const data = (await response.json()) as ManifestPayload;
  const tagName = typeof data.tag_name === "string" ? data.tag_name.trim() : "";
  const assets = Array.isArray(data.assets) ? (data.assets as ManifestAsset[]) : [];
  const pureAsset = assets.find((asset) => {
    if (typeof asset?.name !== "string") return false;
    const name = asset.name.trim();
    return !name.toLowerCase().includes("-widget") && PURE_IPA_FILENAME_REGEX.test(name);
  });

  if (!tagName || !pureAsset || typeof pureAsset.name !== "string") {
    throw new Error("Pure iOS IPA asset not found in latest.json");
  }

  const fileName = pureAsset.name.trim();
  const size = typeof pureAsset.size === "number" && Number.isFinite(pureAsset.size) ? pureAsset.size : 0;
  const sha256 = typeof pureAsset.sha256 === "string" ? pureAsset.sha256.trim() : "";
  const githubUrl = isAllowedIpaUrl(pureAsset.github_download_url, fileName)
    ? pureAsset.github_download_url
    : "";
  const giteeUrl = isAllowedIpaUrl(pureAsset.gitee_download_url, fileName)
    ? pureAsset.gitee_download_url
    : "";

  if (!githubUrl && !giteeUrl) {
    throw new Error("No allowed download URL for pure iOS IPA");
  }

  return { tagName, fileName, size, sha256, githubUrl, giteeUrl };
}

async function fetchIpaUpstream(info: PureIpaInfo, preferred: "gitee" | "github"): Promise<{ response: Response; source: "gitee" | "github" }> {
  const candidates: Array<{ source: "gitee" | "github"; url: string }> =
    preferred === "github"
      ? [
          { source: "github", url: info.githubUrl },
          { source: "gitee", url: info.giteeUrl },
        ]
      : [
          { source: "gitee", url: info.giteeUrl },
          { source: "github", url: info.githubUrl },
        ];

  let lastError = "No available upstream URL";
  for (const candidate of candidates) {
    if (!candidate.url) continue;
    try {
      const res = await fetch(candidate.url, {
        redirect: "follow",
        headers: {
          "User-Agent": "cqust-schedule-ios-installer/1.0",
        },
      });
      if (res.ok && res.body) {
        return { response: res, source: candidate.source };
      }
      lastError = `${candidate.source} returned HTTP ${res.status}`;
    } catch (error) {
      lastError = `${candidate.source} fetch failed: ${error instanceof Error ? error.message : String(error)}`;
    }
  }
  throw new Error(lastError);
}

function json(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store",
    },
  });
}

export default {
  async fetch(request, env, ctx): Promise<Response> {
    const url = new URL(request.url);

    if (url.pathname === "/healthz") {
      return json(200, {
        ok: true,
        service: "cqust-schedule-ios-installer",
        now: new Date().toISOString(),
      });
    }

    if (url.pathname === "/api/anisette") {
      const runtimeEnv = env as unknown as { ANISETTE_URL?: unknown };
      const customUrl = typeof runtimeEnv.ANISETTE_URL === "string" ? runtimeEnv.ANISETTE_URL.trim() : "";
      const targetUrl = customUrl || "https://ani.sidestore.io/";

      try {
        const res = await fetch(targetUrl, {
          method: "GET",
          headers: { Accept: "application/json", "User-Agent": "cqust-schedule-ios-installer/1.0" },
        });
        if (!res.ok) {
          throw new Error(`Anisette upstream returned HTTP ${res.status}`);
        }
        const payload = (await res.json()) as Record<string, unknown>;
        if (typeof payload["X-Apple-I-MD"] !== "string" || typeof payload["X-Apple-I-MD-M"] !== "string") {
          throw new Error("Invalid Anisette response payload");
        }
        return json(200, payload);
      } catch (error) {
        return json(502, {
          ok: false,
          error: error instanceof Error ? error.message : "Failed to fetch Anisette data",
        });
      }
    }

    if (url.pathname === "/api/latest") {
      try {
        const info = await resolveLatestPureIpa();
        return new Response(
          JSON.stringify({
            tagName: info.tagName,
            fileName: info.fileName,
            size: info.size,
            sha256: info.sha256,
            sources: {
              gitee: Boolean(info.giteeUrl),
              github: Boolean(info.githubUrl),
            },
          }),
          {
            status: 200,
            headers: {
              "content-type": "application/json; charset=utf-8",
              "cache-control": "public, max-age=60",
            },
          },
        );
      } catch (error) {
        return json(502, {
          ok: false,
          error: error instanceof Error ? error.message : "Failed to load release info",
        });
      }
    }

    if (url.pathname === "/api/ipa") {
      const requestedSource = (url.searchParams.get("source") || "gitee").toLowerCase();
      const preferred: "gitee" | "github" = requestedSource === "github" ? "github" : "gitee";

      try {
        const info = await resolveLatestPureIpa();
        const { response: upstream, source } = await fetchIpaUpstream(info, preferred);
        const headers = new Headers();
        headers.set("content-type", "application/octet-stream");
        headers.set("content-disposition", `attachment; filename="${info.fileName}"`);
        headers.set("cache-control", "public, max-age=300");
        headers.set("x-ipa-version", info.tagName);
        headers.set("x-ipa-filename", info.fileName);
        headers.set("x-ipa-source", source);
        if (info.sha256) {
          headers.set("x-ipa-sha256", info.sha256);
        }
        const contentLength = upstream.headers.get("content-length");
        if (contentLength) {
          headers.set("content-length", contentLength);
        } else if (info.size > 0) {
          headers.set("content-length", String(info.size));
        }

        return new Response(upstream.body, { status: 200, headers });
      } catch (error) {
        return json(502, {
          ok: false,
          error: error instanceof Error ? error.message : "Failed to proxy IPA",
        });
      }
    }

    if (url.pathname.startsWith("/wisp")) {
      if (!isWebSocketUpgrade(request)) {
        return json(426, {
          ok: false,
          error: "WebSocket upgrade required for /wisp/",
        });
      }

      if (!url.pathname.endsWith("/")) {
        return json(404, {
          ok: false,
          error: "Only /wisp/ is supported in this demo",
        });
      }

      const expectedToken = await getExpectedToken(env);
      if (expectedToken) {
        const token = stripTrailingSlashToken(url.searchParams.get("token") || "");
        if (!timingSafeEqualString(token, expectedToken)) {
          return json(401, { ok: false, error: "Invalid token" });
        }
      }

      const pair = new WebSocketPair();
      const client = pair[0];
      const server = pair[1];
      server.accept();

      ctx.waitUntil(
        handleWispSession(server, url.pathname).catch((error) => {
          console.error("Wisp session failed", error);
          try {
            server.close(1011, "Internal Wisp Error");
          } catch {
            // Ignore close errors.
          }
        }),
      );

      return new Response(null, {
        status: 101,
        webSocket: client,
      });
    }

    return await env.ASSETS.fetch(request);
  },
} satisfies ExportedHandler<Env>;
