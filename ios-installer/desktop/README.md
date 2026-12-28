# 重科课表 iOS 安装器

基于 Tauri 2 与 Rust 构建的 Windows 桌面端工具，用于将重科课表 iOS 安装包签名并安装到 iPhone。

## 主要功能

- **Apple ID / P12 证书双模式**：支持免费或付费 Apple ID 在线签名（含双重认证、多节点自动回退、证书满 3 张选择吊销及系统凭据记住密码），也支持导入 `.p12` + `.mobileprovision` 离线重签（含匹配度、有效期与 UDID 校验）。
- **双包独立缓存**：支持「纯净版」与「小组件版」零延迟切换，自动从 `https://cqust.msfxp.top/latest.json` 获取最新版本并做 SHA-256 校验，两版各自保留最新一份本地缓存。
- **自动检测与直装**：启动时自动检测已连接 iPhone；签名完成后直接上传安装已签名的 `.app`，避免重复签名。

## Windows 构建

需安装 Rust 工具链与 Visual Studio Build Tools（MSVC）：

```powershell
Set-Location ios-installer\desktop\src-tauri
cmd /c "call ""C:\Program Files (x86)\Microsoft Visual Studio\18\BuildTools\VC\Auxiliary\Build\vcvars64.bat"" >nul && cargo build --release"
```

产物位于 `ios-installer/desktop/src-tauri/target/release/cqust-schedule-ios-installer.exe`。

## 开源致谢

- [isideload](https://github.com/nab138/isideload)（MIT）
- [idevice](https://github.com/jkcoxson/idevice)（MIT）
- [Tauri](https://github.com/tauri-apps/tauri)（MIT / Apache-2.0）
