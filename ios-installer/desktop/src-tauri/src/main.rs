#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

mod apple_auth;
mod device;
mod ipa_cache;
mod p12_sign;

use std::path::PathBuf;
use std::sync::Arc;

use idevice::usbmuxd::{UsbmuxdAddr, UsbmuxdConnection};
use isideload::auth::apple_account::TwoFactorCallbackResponse;
use isideload::dev::devices::DevicesApi;
use isideload::sideload::{builder::MaxCertsBehavior, install, SideloaderBuilder, TeamSelection};
use isideload::util::callbacks::{ExtensionsBehaviorCallbackBox, MaxCertsCallbackBox};
use isideload::util::device::IdeviceInfo;
use isideload::util::keyring_storage::KeyringStorage;
use isideload::util::storage::SideloadingStorage;
use serde::Serialize;
use tauri::{AppHandle, State};
use tokio::sync::{oneshot, Mutex};

use apple_auth::{
    login_apple_account, make_max_certs_cb, map_apple_error, LoginResult, SavedSession,
    CREDENTIAL_SERVICE_NAME,
};
use device::{enumerate_devices, open_whitelisted_url, DeviceInfo};
use ipa_cache::{
    cleanup_old_ipa_cache, emit_progress, ensure_local_ipa, fetch_manifest, get_cache_dir,
    is_valid_cached_ipa, pick_variant_asset, PureIpaMeta,
};
use p12_sign::{parse_and_validate_p12, sign_ipa_with_p12, P12InfoResult, SavedP12Session};

#[derive(Default)]
struct AppState {
    account_session: Mutex<Option<SavedSession>>,
    p12_session: Mutex<Option<SavedP12Session>>,
    two_factor_tx: Mutex<Option<oneshot::Sender<TwoFactorCallbackResponse>>>,
    max_certs_tx: Mutex<Option<oneshot::Sender<Option<Vec<String>>>>>,
    signed_bundle: Mutex<Option<SignedBundle>>,
}

struct SignedBundle {
    app_dir: PathBuf,
    target_udid: String,
    team_id: String,
}

fn cleanup_signed_bundle(bundle: Option<SignedBundle>) {
    let Some(b) = bundle else {
        return;
    };
    let cleanup_target = b
        .app_dir
        .parent()
        .filter(|p| p.file_name().and_then(|n| n.to_str()) == Some("Payload"))
        .and_then(|p| p.parent())
        .filter(|p| {
            p.file_name()
                .and_then(|n| n.to_str())
                .map(|s| s.starts_with("cqust-p12-"))
                .unwrap_or(false)
        })
        .map(|p| p.to_path_buf())
        .unwrap_or(b.app_dir);
    if cleanup_target.exists() {
        let _ = std::fs::remove_dir_all(&cleanup_target);
    }
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
struct SignResult {
    signed_path: String,
    file_name: String,
}

#[derive(Debug, Clone, serde::Deserialize)]
struct InstallerManifest {
    version: String,
    download_url: String,
    #[serde(default)]
    force: bool,
    #[serde(default)]
    notes: Option<String>,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
struct InstallerUpdateInfo {
    version: String,
    current_version: String,
    download_url: String,
    force: bool,
    notes: Option<String>,
}

fn parse_semver(v: &str) -> Vec<u32> {
    v.trim()
        .trim_start_matches(['v', 'V'])
        .split('.')
        .map(|s| s.parse::<u32>().unwrap_or(0))
        .collect()
}

fn is_newer_version(remote: &str, current: &str) -> bool {
    let r = parse_semver(remote);
    let c = parse_semver(current);
    let len = r.len().max(c.len());
    for i in 0..len {
        let rv = r.get(i).copied().unwrap_or(0);
        let cv = c.get(i).copied().unwrap_or(0);
        if rv != cv {
            return rv > cv;
        }
    }
    false
}

#[tauri::command]
async fn check_installer_update() -> Option<InstallerUpdateInfo> {
    let ts = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.as_millis())
        .unwrap_or(0);
    let url = format!("https://cqust.msfxp.top/installer-latest.json?_={ts}");
    let client = reqwest::Client::builder()
        .user_agent("cqust-schedule-ios-installer/0.1")
        .build()
        .ok()?;
    let manifest: InstallerManifest = client
        .get(&url)
        .header("Cache-Control", "no-cache")
        .send()
        .await
        .ok()?
        .error_for_status()
        .ok()?
        .json()
        .await
        .ok()?;
    let current = env!("CARGO_PKG_VERSION");
    if is_newer_version(&manifest.version, current) && !manifest.download_url.trim().is_empty() {
        Some(InstallerUpdateInfo {
            version: manifest.version.trim().trim_start_matches(['v', 'V']).to_string(),
            current_version: current.to_string(),
            download_url: manifest.download_url.trim().to_string(),
            force: manifest.force,
            notes: manifest.notes.filter(|s| !s.trim().is_empty()),
        })
    } else {
        None
    }
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
struct VariantMetaEntry {
    meta: PureIpaMeta,
    is_cached: bool,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
struct AllVariantsMeta {
    pure: Option<VariantMetaEntry>,
    widget: Option<VariantMetaEntry>,
}

// 一次拉取全部包类型元信息与各自本地缓存状态，前端切换零网络延迟
#[tauri::command]
async fn get_all_ipa_meta(app: AppHandle) -> Result<AllVariantsMeta, String> {
    let (tag_name, assets) = fetch_manifest().await?;
    let cache_dir = get_cache_dir(&app)?;

    let build_entry = |variant: &str| -> Option<VariantMetaEntry> {
        let asset = pick_variant_asset(&assets, variant).ok()?;
        let local_path = cache_dir.join(&asset.name);
        let is_cached = is_valid_cached_ipa(&local_path, asset.sha256.as_deref());
        Some(VariantMetaEntry {
            meta: PureIpaMeta {
                tag_name: tag_name.clone(),
                file_name: asset.name,
                size: asset.size.unwrap_or(0),
                sha256: asset.sha256.unwrap_or_default(),
                gitee_available: asset.gitee_download_url.is_some(),
                github_available: asset.github_download_url.is_some(),
            },
            is_cached,
        })
    };

    let pure = build_entry("pure");
    let widget = build_entry("widget");
    if pure.is_none() && widget.is_none() {
        return Err("最新版本清单中未找到可用的 iOS 安装包".to_string());
    }
    Ok(AllVariantsMeta { pure, widget })
}

#[tauri::command]
async fn open_external(url: String) -> Result<(), String> {
    open_whitelisted_url(&url)
}

#[tauri::command]
async fn clear_ipa_cache(app: AppHandle, state: State<'_, Arc<AppState>>) -> Result<(), String> {
    let old = state.signed_bundle.lock().await.take();
    cleanup_signed_bundle(old);
    let cache_dir = get_cache_dir(&app)?;
    cleanup_old_ipa_cache(&cache_dir, "");
    Ok(())
}

#[tauri::command]
async fn list_devices() -> Result<Vec<DeviceInfo>, String> {
    enumerate_devices().await
}

#[tauri::command]
async fn apple_logout(state: State<'_, Arc<AppState>>) -> Result<(), String> {
    *state.account_session.lock().await = None;
    *state.p12_session.lock().await = None;
    let old = state.signed_bundle.lock().await.take();
    cleanup_signed_bundle(old);
    Ok(())
}

#[tauri::command]
async fn get_saved_password(apple_id: String) -> Result<Option<String>, String> {
    let trimmed = apple_id.trim().to_lowercase();
    if trimmed.is_empty() {
        return Ok(None);
    }
    let entry = KeyringStorage::new(CREDENTIAL_SERVICE_NAME.to_string());
    entry
        .retrieve(&trimmed)
        .map_err(|e| format!("读取系统凭据失败：{e}"))
}

#[tauri::command]
async fn delete_saved_password(apple_id: String) -> Result<(), String> {
    let trimmed = apple_id.trim().to_lowercase();
    if trimmed.is_empty() {
        return Ok(());
    }
    let entry = KeyringStorage::new(CREDENTIAL_SERVICE_NAME.to_string());
    let _ = entry.delete(&trimmed);
    Ok(())
}

#[tauri::command]
async fn apple_login(
    app: AppHandle,
    state: State<'_, Arc<AppState>>,
    apple_id: String,
    password: String,
    remember_password: Option<bool>,
) -> Result<LoginResult, String> {
    let (result, session) = login_apple_account(
        app,
        state.inner().clone(),
        apple_id,
        password,
        remember_password.unwrap_or(false),
    )
    .await?;

    *state.account_session.lock().await = Some(session);
    *state.p12_session.lock().await = None;
    let old = state.signed_bundle.lock().await.take();
    cleanup_signed_bundle(old);
    Ok(result)
}

#[tauri::command]
async fn load_p12_credentials(
    state: State<'_, Arc<AppState>>,
    p12_base64: String,
    password: String,
    profile_base64: String,
) -> Result<P12InfoResult, String> {
    let (info, session) = parse_and_validate_p12(&p12_base64, &password, &profile_base64)?;
    *state.p12_session.lock().await = Some(session);
    *state.account_session.lock().await = None;
    let old = state.signed_bundle.lock().await.take();
    cleanup_signed_bundle(old);
    Ok(info)
}

#[tauri::command]
async fn submit_two_factor(
    state: State<'_, Arc<AppState>>,
    action: String,
    code: Option<String>,
    phone_id: Option<u32>,
) -> Result<(), String> {
    let tx = state.two_factor_tx.lock().await.take();
    let Some(sender) = tx else {
        return Err("当前没有等待中的双重认证请求".to_string());
    };

    let response = match action.as_str() {
        "code" => {
            TwoFactorCallbackResponse::SubmitCode(code.unwrap_or_default().trim().to_string())
        }
        "sms" => TwoFactorCallbackResponse::SendSms(phone_id.unwrap_or(0)),
        "device" => TwoFactorCallbackResponse::SendToDevices,
        "resend" => TwoFactorCallbackResponse::ResendCode,
        _ => TwoFactorCallbackResponse::Abort,
    };

    sender
        .send(response)
        .map_err(|_| "双重认证通道已关闭".to_string())
}

#[tauri::command]
async fn submit_max_certs(
    state: State<'_, Arc<AppState>>,
    serial_numbers: Option<Vec<String>>,
) -> Result<(), String> {
    let tx = state.max_certs_tx.lock().await.take();
    let Some(sender) = tx else {
        return Err("当前没有等待中的证书选择请求".to_string());
    };
    sender
        .send(serial_numbers)
        .map_err(|_| "证书选择通道已关闭".to_string())
}

#[tauri::command]
async fn sign_latest_ipa(
    app: AppHandle,
    state: State<'_, Arc<AppState>>,
    source: String,
    target_udid: String,
    team_id: Option<String>,
    variant: Option<String>,
) -> Result<SignResult, String> {
    let old = state.signed_bundle.lock().await.take();
    cleanup_signed_bundle(old);

    let selected_variant = variant.as_deref().unwrap_or("pure");
    let (raw_ipa_path, file_name) = ensure_local_ipa(&app, &source, selected_variant).await?;

    // P12 离线重签分支
    let p12_opt = state.p12_session.lock().await;
    if let Some(p12) = p12_opt.as_ref() {
        emit_progress(&app, "signing", 25, "正在使用 P12 证书重签安装包…");
        let signed_path = sign_ipa_with_p12(&raw_ipa_path, p12, &target_udid)?;
        let selected_team_id = p12.team_id.clone();
        drop(p12_opt);

        let signed_name = file_name.replace(".ipa", "-signed.ipa");
        *state.signed_bundle.lock().await = Some(SignedBundle {
            app_dir: signed_path.clone(),
            target_udid,
            team_id: selected_team_id,
        });
        emit_progress(&app, "signing", 100, "签名完成");
        return Ok(SignResult {
            signed_path: signed_path.to_string_lossy().to_string(),
            file_name: signed_name,
        });
    }
    drop(p12_opt);

    // Apple ID 在线签名分支
    emit_progress(&app, "signing", 10, "正在准备签名证书与描述文件…");
    let (mut dev_session, apple_id, selected_team) = {
        let guard = state.account_session.lock().await;
        let saved = guard
            .as_ref()
            .ok_or_else(|| "请先登录 Apple ID 或导入 P12 证书".to_string())?;
        let team = team_id
            .as_deref()
            .and_then(|id| saved.teams.iter().find(|t| t.team_id == id))
            .or_else(|| saved.teams.first())
            .cloned()
            .ok_or_else(|| "当前 Apple ID 没有可用的签名团队".to_string())?;
        (saved.dev_session.clone(), saved.apple_id.clone(), team)
    };

    let mut usbmuxd = UsbmuxdConnection::default()
        .await
        .map_err(|e| format!("连接 Apple 驱动服务失败：{e}"))?;
    let devices = usbmuxd
        .get_devices()
        .await
        .map_err(|e| format!("枚举设备失败：{e}"))?;
    let dev = devices
        .into_iter()
        .find(|d| d.udid == target_udid)
        .ok_or_else(|| "未找到目标 iPhone，请检查数据线连接并重新连接设备".to_string())?;
    let addr = UsbmuxdAddr::from_env_var().map_err(|e| format!("读取 Apple 驱动地址失败：{e}"))?;
    let provider = dev.to_provider(addr, "cqust-schedule-ios-installer");
    let device_info = IdeviceInfo::from_device(&provider)
        .await
        .map_err(|e| format!("读取设备信息失败：{}", map_apple_error(e)))?;
    dev_session
        .ensure_device_registered(&selected_team, &device_info.name, &device_info.udid, None)
        .await
        .map_err(|e| format!("注册设备失败：{}", map_apple_error(e)))?;

    let selected_team_id = selected_team.team_id.clone();
    let max_certs_cb = make_max_certs_cb(app.clone(), state.inner().clone());
    let mut sideloader =
        SideloaderBuilder::<MaxCertsCallbackBox, ExtensionsBehaviorCallbackBox>::new(
            dev_session,
            apple_id,
        )
        .team_selection(TeamSelection::First)
        .max_certs_behavior(MaxCertsBehavior::Prompt(max_certs_cb))
        .storage(Box::new(KeyringStorage::new(
            "cqust-schedule-ios-installer".to_string(),
        )))
        .machine_name("cqust-schedule-ios-installer".to_string())
        .build();

    let app_for_progress = app.clone();
    let progress_cb = move |p: f32| {
        let app_clone = app_for_progress.clone();
        async move {
            let percent = (p * 100.0).clamp(0.0, 100.0) as u8;
            emit_progress(&app_clone, "signing", percent, "正在签名安装包…");
        }
    };

    let (signed_path, _) = sideloader
        .sign_app(
            raw_ipa_path,
            Some(selected_team),
            Some(progress_cb),
            None,
            Some(target_udid.as_str()),
        )
        .await
        .map_err(|e| format!("签名失败：{}", map_apple_error(e)))?;

    let signed_name = file_name.replace(".ipa", "-signed.ipa");
    *state.signed_bundle.lock().await = Some(SignedBundle {
        app_dir: signed_path.clone(),
        target_udid,
        team_id: selected_team_id,
    });

    emit_progress(&app, "signing", 100, "签名完成");
    Ok(SignResult {
        signed_path: signed_path.to_string_lossy().to_string(),
        file_name: signed_name,
    })
}

#[tauri::command]
async fn install_signed_ipa(
    app: AppHandle,
    state: State<'_, Arc<AppState>>,
    target_udid: String,
    team_id: Option<String>,
) -> Result<(), String> {
    let signed_app_dir = {
        let guard = state.signed_bundle.lock().await;
        let bundle = guard
            .as_ref()
            .ok_or_else(|| "请先完成第 3 步签名".to_string())?;
        if bundle.target_udid != target_udid {
            return Err("目标设备已变更，请重新签名".to_string());
        }
        if let Some(tid) = team_id.as_deref() {
            if bundle.team_id != tid {
                return Err("签名团队已变更，请重新签名".to_string());
            }
        }
        if !bundle.app_dir.exists() {
            return Err("临时签名文件已失效，请重新签名".to_string());
        }
        bundle.app_dir.clone()
    };

    emit_progress(&app, "installing", 5, "正在连接 iPhone…");

    let mut usbmuxd = UsbmuxdConnection::default()
        .await
        .map_err(|e| format!("连接 Apple 驱动服务失败：{e}"))?;
    let devices = usbmuxd
        .get_devices()
        .await
        .map_err(|e| format!("枚举设备失败：{e}"))?;
    let dev = devices
        .into_iter()
        .find(|d| d.udid == target_udid)
        .ok_or_else(|| "未找到目标 iPhone，请检查数据线连接并重新连接设备".to_string())?;

    let addr = UsbmuxdAddr::from_env_var().map_err(|e| format!("读取 Apple 驱动地址失败：{e}"))?;
    let provider = dev.to_provider(addr, "cqust-schedule-ios-installer");

    let app_for_progress = app.clone();
    let progress_cb = move |p: u64| {
        let percent = p.clamp(0, 100) as u8;
        let status = if percent < 70 {
            "正在上传安装包到 iPhone…"
        } else {
            "正在安装到 iPhone…"
        };
        emit_progress(&app_for_progress, "installing", percent, status);
    };

    install::install_app(&provider, &signed_app_dir, progress_cb)
        .await
        .map_err(|e| format!("安装失败：{}", map_apple_error(e)))?;

    let finished = state.signed_bundle.lock().await.take();
    cleanup_signed_bundle(finished);

    emit_progress(&app, "installing", 100, "安装完成");
    Ok(())
}

fn main() {
    #[allow(deprecated)]
    let _ = rustls::crypto::ring::default_provider().install_default();
    let _ = isideload::init();

    tauri::Builder::default()
        .manage(Arc::new(AppState::default()))
        .invoke_handler(tauri::generate_handler![
            get_all_ipa_meta,
            check_installer_update,
            open_external,
            clear_ipa_cache,
            list_devices,
            apple_login,
            load_p12_credentials,
            apple_logout,
            get_saved_password,
            delete_saved_password,
            submit_two_factor,
            submit_max_certs,
            sign_latest_ipa,
            install_signed_ipa
        ])
        .run(tauri::generate_context!())
        .expect("启动重科课表安装器失败");
}
