# 重科课表 iOS 专用网页安装器

基于 [lbr77/SideImpactor](https://github.com/lbr77/SideImpactor)（MIT License）改造。

## 改造内容

1. **后端 (`backend/src/index.ts`)**
   - 移除根路径 `/` 的 JSON 健康检查响应，使根路径正常托管前端 SPA，健康检查保留在 `/healthz`。
   - 新增同源接口 `GET /api/latest`：读取 `https://cqust.msfxp.top/latest.json`，仅返回最新**纯净自签版**（`*-ios-arm64-unsigned.ipa`）的元信息。
   - 新增同源接口 `GET /api/ipa?source=gitee|github`：严格校验上游域名白名单（仅允许本仓库 GitHub / Gitee Release 的纯净版 IPA），支持双源自动回退并流式返回给前端，解决浏览器 CORS 问题且防止被滥用为通用代理。
   - 保留 `/wisp/` WebSocket 代理，用于前端 `libcurl-wasm` 访问 Apple 签名接口。

2. **前端 (`frontend/`)**
   - 移除手动上传 `.ipa` 的入口，隐藏桌面小组件版。
   - 打开页面自动请求 `/api/latest` 并通过 `/api/ipa` 预加载最新纯净自签版安装包（支持 Gitee / GitHub 源切换与重试）。
   - 补充桌面端 WebUSB 浏览器兼容性提示（仅支持桌面版 Chrome / Edge 等 Chromium 浏览器）。

## 部署到 Cloudflare Workers

> 前置要求：已安装 [Bun](https://bun.sh/)，并拥有 Cloudflare 账号。

```bash
cd ios-installer

# 1. 安装依赖（跳过原生 WASM 编译脚本）
bun install --ignore-scripts

# 2. 准备预编译 WASM 产物并构建前端
bun run build:frontend

# 3. 登录并部署（前端静态资源 + /api/* + /wisp/ 同域部署）
cd backend
bun x wrangler login
bun run deploy
```

部署完成后，Cloudflare 会根据 `backend/wrangler.jsonc` 中的 `routes` 自动将 `sign.cqust.msfxp.top` 绑定到 Worker `cqust-schedule-ios-installer`（前提：`msfxp.top` 托管在同一 Cloudflare 账号下）。

- 主站 `cqust.msfxp.top`：继续走 EdgeOne（保障国内访问速度）
- 安装器 `sign.cqust.msfxp.top`：直连 Cloudflare Worker（前端静态资源 + `/api/*` + `/wisp/` 同源托管）

> 如需更换子域名，修改 `backend/wrangler.jsonc` 中的 `routes[0].pattern` 后重新执行 `bun run deploy` 即可。

## 上线后接入主站

安装器验证可用后，再在 `website/src/components/IosGuideView.vue` 或 `DownloadSection.vue` 中添加「网页在线安装（Beta · 仅桌面 Chrome/Edge）」跳转入口即可。

## 注意事项

- 免费 Apple ID 签名有效期为 7 天，到期后重新连接设备覆盖安装即可。
- `/wisp/` 如需限制访问频率或防滥用，可在 Worker 中配置 `ACCESS_PASSWORD` 或 `ACCESS_TOKEN_HASH` 环境变量。
- 本目录保留上游 SideImpactor 的 `LICENSE`（MIT）。
