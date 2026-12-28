use idevice::lockdown::LockdownClient;
use idevice::usbmuxd::{UsbmuxdAddr, UsbmuxdConnection};
use idevice::IdeviceService;
use serde::Serialize;

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct DeviceInfo {
    pub udid: String,
    pub name: Option<String>,
}

pub async fn enumerate_devices() -> Result<Vec<DeviceInfo>, String> {
    let mut usbmuxd = UsbmuxdConnection::default()
        .await
        .map_err(|_| {
            "未检测到 Apple 驱动服务，请先安装并打开一次 iTunes 后重新连接。".to_string()
        })?;

    let devices = usbmuxd
        .get_devices()
        .await
        .map_err(|e| format!("读取已连接设备失败：{e}"))?;

    let mut result = Vec::new();
    let addr = UsbmuxdAddr::from_env_var()
        .map_err(|e| format!("读取 Apple 驱动地址失败：{e}"))?;

    for dev in devices {
        let udid = dev.udid.clone();
        let provider = dev.to_provider(addr.clone(), "cqust-schedule-ios-installer");
        let name = match LockdownClient::connect(&provider).await {
            Ok(mut lockdown) => lockdown
                .get_value(Some("DeviceName"), None)
                .await
                .ok()
                .and_then(|v| v.as_string().map(|s| s.to_string())),
            Err(_) => None,
        };
        result.push(DeviceInfo { udid, name });
    }

    Ok(result)
}

pub fn open_whitelisted_url(url: &str) -> Result<(), String> {
    let parsed = reqwest::Url::parse(url).map_err(|_| "无效的链接".to_string())?;
    let is_allowed_store = parsed.scheme() == "ms-windows-store"
        && parsed.host_str() == Some("pdp")
        && parsed.query() == Some("ProductId=9PB2MZ1ZMB1S");
    let is_allowed_https = parsed.scheme() == "https"
        && matches!(
            parsed.host_str().unwrap_or(""),
            "cqust.msfxp.top" | "www.apple.com" | "apps.microsoft.com" | "github.com"
        );
    if !is_allowed_store && !is_allowed_https {
        return Err("不在允许打开的链接列表中".to_string());
    }
    #[cfg(target_os = "windows")]
    {
        use std::os::windows::process::CommandExt;
        const CREATE_NO_WINDOW: u32 = 0x0800_0000;
        std::process::Command::new("cmd")
            .args(["/C", "start", "", parsed.as_str()])
            .creation_flags(CREATE_NO_WINDOW)
            .spawn()
            .map_err(|e| format!("打开链接失败：{e}"))?;
    }
    #[cfg(not(target_os = "windows"))]
    {
        let _ = parsed;
    }
    Ok(())
}
