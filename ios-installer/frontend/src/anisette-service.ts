import { Anisette, loadWasmModule } from '@lbr77/anisette-js';
import { initLibcurl } from './anisette-libcurl-init';
import { LibcurlHttpClient } from './anisette-libcurl-http';

export interface AnisetteData {
  machineID: string;
  oneTimePassword: string;
  localUserID: string;
  routingInfo: number;
  deviceUniqueIdentifier: string;
  deviceDescription: string;
  deviceSerialNumber: string;
  date: Date;
  locale: string;
  timeZone: string;
}

let anisetteInstance: Anisette | null = null;

export async function initAnisette(): Promise<Anisette> {
  if (anisetteInstance) {
    return anisetteInstance;
  }

  await initLibcurl();
  const httpClient = new LibcurlHttpClient();

  const wasmModule = await loadWasmModule();
  const [storeservicescore, coreadi] = await Promise.all([
    fetch('/anisette/libstoreservicescore.so')
      .then((response) => response.arrayBuffer())
      .then((arr) => new Uint8Array(arr)),
    fetch('/anisette/libCoreADI.so')
      .then((response) => response.arrayBuffer())
      .then((arr) => new Uint8Array(arr)),
  ]);

  anisetteInstance = await Anisette.fromSo(storeservicescore, coreadi, wasmModule, {
    httpClient,
    init: {
      libraryPath: './anisette/',
    },
  });

  return anisetteInstance;
}

export async function provisionAnisette(): Promise<void> {
  const anisette = await initAnisette();
  if (!anisette.isProvisioned) {
    await anisette.provision();
  }
}

function mapHeadersToAnisetteData(headers: {
  'X-Apple-I-MD-M': string;
  'X-Apple-I-MD': string;
  'X-Apple-I-MD-LU': string;
  'X-Apple-I-MD-RINFO'?: string;
  'X-Mme-Device-Id': string;
  'X-MMe-Client-Info'?: string;
  'X-Apple-I-SRL-NO'?: string;
  'X-Apple-I-Client-Time'?: string;
  'X-Apple-Locale'?: string;
  'X-Apple-I-TimeZone'?: string;
}): AnisetteData {
  return {
    machineID: headers['X-Apple-I-MD-M'],
    oneTimePassword: headers['X-Apple-I-MD'],
    localUserID: headers['X-Apple-I-MD-LU'],
    routingInfo: Number.parseInt(headers['X-Apple-I-MD-RINFO'] || '17106176', 10),
    deviceUniqueIdentifier: headers['X-Mme-Device-Id'],
    deviceDescription:
      headers['X-MMe-Client-Info'] ||
      '<MacBookPro13,3> <Mac OS X;10.12.6;16G29> <com.apple.AuthKit/1 (com.apple.akd/1.0)>',
    deviceSerialNumber: headers['X-Apple-I-SRL-NO'] || '0',
    date: headers['X-Apple-I-Client-Time'] ? new Date(headers['X-Apple-I-Client-Time']) : new Date(),
    locale: headers['X-Apple-Locale'] || 'en_US',
    timeZone: headers['X-Apple-I-TimeZone'] || 'UTC',
  };
}

// 优先通过同源后端拉取远程 Anisette v3 数据，避开浏览器 WASM 模拟器的 401/503
export async function fetchRemoteAnisetteData(): Promise<AnisetteData> {
  const res = await fetch('/api/anisette', {
    method: 'GET',
    headers: { Accept: 'application/json' },
  });
  if (!res.ok) {
    throw new Error(`Anisette 服务请求失败：HTTP ${res.status}`);
  }
  const headers = (await res.json()) as Record<string, string>;
  if (!headers['X-Apple-I-MD'] || !headers['X-Apple-I-MD-M'] || !headers['X-Apple-I-MD-LU'] || !headers['X-Mme-Device-Id']) {
    throw new Error('Anisette 返回字段不完整');
  }
  return mapHeadersToAnisetteData({
    ...headers,
    'X-Apple-I-MD-M': headers['X-Apple-I-MD-M'],
    'X-Apple-I-MD': headers['X-Apple-I-MD'],
    'X-Apple-I-MD-LU': headers['X-Apple-I-MD-LU'],
    'X-Mme-Device-Id': headers['X-Mme-Device-Id'],
  });
}

export async function getAnisetteData(): Promise<AnisetteData> {
  const anisette = await initAnisette();

  if (!anisette.isProvisioned) {
    await anisette.provision();
  }

  const headers = await anisette.getData();
  return mapHeadersToAnisetteData(headers);
}

export function clearAnisetteCache(): void {
  anisetteInstance = null;
}
