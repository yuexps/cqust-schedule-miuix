export type IpaSource = 'gitee' | 'github';

export interface LatestPureIpaMeta {
  tagName: string;
  fileName: string;
  size: number;
  sha256: string;
  sources: {
    gitee: boolean;
    github: boolean;
  };
}

export interface IpaDownloadResult {
  file: File;
  source: IpaSource | 'cache';
}

const IPA_CACHE_NAME = 'cqust-schedule-pure-ipa-v1';

// 构建唯一的本地缓存键（按版本号 + 文件名 + sha256 区分）
function buildCacheKey(meta: LatestPureIpaMeta): string {
  const digest = meta.sha256 ? meta.sha256.slice(0, 16) : meta.tagName;
  return `/__cache__/ipa/${encodeURIComponent(meta.fileName)}?v=${encodeURIComponent(digest)}`;
}

// 格式化字节数为两位小数 MB 文本
export function formatBytes(bytes: number): string {
  if (!Number.isFinite(bytes) || bytes <= 0) return '';
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

// 检查当前版本纯净版 IPA 是否已缓存在浏览器本地
export async function hasCachedPureIpa(meta: LatestPureIpaMeta): Promise<boolean> {
  if (typeof caches === 'undefined') return false;
  try {
    const cache = await caches.open(IPA_CACHE_NAME);
    const matched = await cache.match(buildCacheKey(meta));
    return Boolean(matched);
  } catch {
    return false;
  }
}

async function readCachedPureIpa(meta: LatestPureIpaMeta): Promise<File | null> {
  if (typeof caches === 'undefined') return null;
  try {
    const cache = await caches.open(IPA_CACHE_NAME);
    const matched = await cache.match(buildCacheKey(meta));
    if (!matched) return null;
    const blob = await matched.blob();
    if (blob.size <= 0) return null;
    return new File([blob], meta.fileName, { type: 'application/octet-stream' });
  } catch {
    return null;
  }
}

async function writeCachedPureIpa(meta: LatestPureIpaMeta, bytes: Uint8Array): Promise<void> {
  if (typeof caches === 'undefined') return;
  try {
    const cache = await caches.open(IPA_CACHE_NAME);
    const buffer = bytes.buffer.slice(bytes.byteOffset, bytes.byteOffset + bytes.byteLength) as ArrayBuffer;
    const response = new Response(buffer, {
      status: 200,
      headers: {
        'content-type': 'application/octet-stream',
        'content-length': String(bytes.byteLength),
      },
    });
    await cache.put(buildCacheKey(meta), response);
  } catch {
    // 浏览器配额不足或隐私模式时静默跳过缓存
  }
}

// 获取最新纯净自签版 IPA 元信息（仅几百字节，不下载安装包）
export async function fetchLatestPureIpa(signal?: AbortSignal): Promise<LatestPureIpaMeta> {
  const res = await fetch('/api/latest', {
    method: 'GET',
    headers: { Accept: 'application/json' },
    signal,
  });
  if (!res.ok) {
    let detail = `HTTP ${res.status}`;
    try {
      const payload = (await res.json()) as { error?: string };
      if (payload?.error) detail = payload.error;
    } catch {
      // 忽略非 JSON 错误体
    }
    throw new Error(`获取最新版本失败：${detail}`);
  }
  const data = (await res.json()) as Partial<LatestPureIpaMeta>;
  if (!data.tagName || !data.fileName) {
    throw new Error('最新版本响应缺少必要字段');
  }
  return {
    tagName: data.tagName,
    fileName: data.fileName,
    size: typeof data.size === 'number' ? data.size : 0,
    sha256: typeof data.sha256 === 'string' ? data.sha256 : '',
    sources: {
      gitee: Boolean(data.sources?.gitee),
      github: Boolean(data.sources?.github),
    },
  };
}

// 优先读取本地缓存，未命中则通过同源代理流式下载并写入缓存
export async function downloadLatestPureIpa(
  meta: LatestPureIpaMeta,
  preferredSource: IpaSource,
  onProgress?: (percent: number, loaded: number, total: number) => void,
  signal?: AbortSignal,
): Promise<IpaDownloadResult> {
  const cachedFile = await readCachedPureIpa(meta);
  if (cachedFile) {
    onProgress?.(100, cachedFile.size, cachedFile.size);
    return { file: cachedFile, source: 'cache' };
  }

  const res = await fetch(`/api/ipa?source=${preferredSource}`, {
    method: 'GET',
    signal,
  });
  if (!res.ok || !res.body) {
    let detail = `HTTP ${res.status}`;
    try {
      const payload = (await res.json()) as { error?: string };
      if (payload?.error) detail = payload.error;
    } catch {
      // 忽略非 JSON 错误体
    }
    throw new Error(`下载安装包失败：${detail}`);
  }

  const headerSize = Number(res.headers.get('content-length') || 0);
  const total = Number.isFinite(headerSize) && headerSize > 0 ? headerSize : meta.size;
  const usedSource = res.headers.get('x-ipa-source') === 'github' ? 'github' : preferredSource;

  const reader = res.body.getReader();
  const chunks: Uint8Array[] = [];
  let loaded = 0;

  while (true) {
    const { done, value } = await reader.read();
    if (done) break;
    if (value) {
      chunks.push(value);
      loaded += value.byteLength;
      if (onProgress && total > 0) {
        onProgress(Math.min(100, Math.round((loaded / total) * 100)), loaded, total);
      }
    }
  }

  const merged = new Uint8Array(loaded);
  let offset = 0;
  for (const chunk of chunks) {
    merged.set(chunk, offset);
    offset += chunk.byteLength;
  }

  await writeCachedPureIpa(meta, merged);
  const file = new File([merged], meta.fileName, { type: 'application/octet-stream' });
  return { file, source: usedSource };
}
