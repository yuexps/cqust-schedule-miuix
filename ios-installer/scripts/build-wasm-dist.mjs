import { cp, lstat, mkdir, readlink, rm, symlink } from "node:fs/promises";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { execFileSync } from "node:child_process";

const scriptsDir = dirname(fileURLToPath(import.meta.url));
const rootDir = resolve(scriptsDir, "..");

function runBuildScript(scriptPath) {
  execFileSync(process.execPath, [scriptPath], { stdio: "inherit", cwd: rootDir });
}

// 构建 openssl 与 libcurl 的预编译 dist
runBuildScript(resolve(rootDir, "wasm/openssl/build.mjs"));
runBuildScript(resolve(rootDir, "wasm/libcurl-wasm/build.mjs"));

// 跨平台链接或复制 wasm/openssl/pkg -> wasm/openssl/binary
const opensslPkgDir = resolve(rootDir, "wasm/openssl/pkg");
const opensslBinaryDir = resolve(rootDir, "wasm/openssl/binary");
let needsBinarySync = true;
try {
  const stat = await lstat(opensslBinaryDir);
  if (stat.isSymbolicLink()) {
    const target = await readlink(opensslBinaryDir);
    if (target === "pkg" || resolve(dirname(opensslBinaryDir), target) === opensslPkgDir) {
      needsBinarySync = false;
    }
  }
} catch {
  // 目标不存在，需要创建
}

if (needsBinarySync) {
  await rm(opensslBinaryDir, { recursive: true, force: true });
  try {
    await symlink("pkg", opensslBinaryDir, process.platform === "win32" ? "junction" : "dir");
  } catch {
    await cp(opensslPkgDir, opensslBinaryDir, { recursive: true });
  }
}

// 复制 zsign-wasm 预编译产物到 js/dist
const zsignSrcDir = resolve(rootDir, "wasm/zsign-wasm/js/npm");
const zsignDistDir = resolve(rootDir, "wasm/zsign-wasm/js/dist");
await rm(zsignDistDir, { recursive: true, force: true });
await mkdir(zsignDistDir, { recursive: true });
await cp(zsignSrcDir, zsignDistDir, { recursive: true });
