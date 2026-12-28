use std::sync::Arc;

use isideload::anisette::remote_v3::RemoteV3AnisetteProvider;
use isideload::auth::apple_account::{
    AppleAccount, TwoFactorCallbackParams, TwoFactorCallbackResponse,
};
use isideload::dev::certificates::DevelopmentCertificate;
use isideload::dev::developer_session::DeveloperSession;
use isideload::dev::teams::{DeveloperTeam, TeamsApi};
use isideload::util::callbacks::MaxCertsCallbackBox;
use isideload::util::keyring_storage::KeyringStorage;
use isideload::util::storage::SideloadingStorage;
use serde::Serialize;
use tauri::{AppHandle, Emitter};
use tokio::sync::oneshot;

use crate::AppState;

pub const CREDENTIAL_SERVICE_NAME: &str = "cqust-schedule-ios-installer-apple-id";
const ANISETTE_URLS: &[&str] = &[
    "https://ani.jkcoxson.com",
    "https://ani.iloader.app",
    "https://ani.sidestore.io",
];

pub struct SavedSession {
    pub apple_id: String,
    pub dev_session: DeveloperSession,
    pub teams: Vec<DeveloperTeam>,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct TeamDto {
    pub team_id: String,
    pub name: String,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct CertDto {
    pub serial_number: String,
    pub name: String,
    pub machine_name: String,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct LoginResult {
    pub apple_id: String,
    pub team_id: String,
    pub team_name: String,
    pub teams: Vec<TeamDto>,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct TrustedPhoneDto {
    pub id: u32,
    pub number_with_dial_code: String,
    pub obfuscated_number: String,
    pub push_mode: String,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct TwoFactorEventPayload {
    pub sms: bool,
    pub unknown: bool,
    pub last_error: Option<String>,
    pub numbers: Vec<TrustedPhoneDto>,
}

pub fn map_apple_error(raw: impl std::fmt::Display) -> String {
    let msg = raw.to_string();
    if msg.contains("429") || msg.to_lowercase().contains("too many requests") {
        return "请求过于频繁，请稍等几分钟再试。".to_string();
    }
    if msg.contains("maximum number of App IDs")
        || msg.contains("10 App IDs")
        || msg.contains("7460")
    {
        return "免费 Apple ID 本周 App ID 额度已满，请等待 7 天或换个账号重试。".to_string();
    }
    if msg.contains("503") || msg.contains("Service Temporarily Unavailable") {
        return "Apple 认证服务暂时繁忙，请稍等几分钟再试。".to_string();
    }
    if msg.contains("-20970") {
        return "Apple 认证服务暂未接受本次请求，请勿反复重试以免锁号。".to_string();
    }
    if msg.contains("401") || msg.contains("Unauthorized") {
        return "Apple 认证请求未通过，请稍后重试。".to_string();
    }
    if msg.contains("PairingDialogResponsePending") || msg.contains("InvalidHostID") {
        return "请保持 iPhone 解锁，在手机弹窗点击「信任此电脑」后重试。".to_string();
    }
    if msg.contains("PasswordProtected") || msg.contains("locked") {
        return "iPhone 当前处于锁定状态，请先解锁屏幕再试。".to_string();
    }
    if msg.contains("timed out") || msg.contains("timeout") {
        return "连接超时，请检查网络后重试。".to_string();
    }
    if msg.contains("startMachineProvisioning") || msg.contains("Failed to provision") {
        return "初始化 Apple 认证环境失败，请检查网络或稍后再试。".to_string();
    }
    // 去除 rootcause 堆栈中的本地文件路径和符号
    msg.lines()
        .filter(|line| {
            let t = line.trim();
            !t.is_empty() && !t.contains(".cargo\\registry") && !t.contains(".rs:")
        })
        .map(|l| l.trim().trim_start_matches(['●', '├', '│', '└', '╰', '─', ' ']))
        .find(|l| !l.is_empty())
        .unwrap_or("操作失败，请稍后重试")
        .to_string()
}

pub async fn login_apple_account(
    app: AppHandle,
    state: Arc<AppState>,
    apple_id: String,
    password: String,
    remember_password: bool,
) -> Result<(LoginResult, SavedSession), String> {
    let trimmed_id = apple_id.trim().to_string();
    if trimmed_id.is_empty() || password.is_empty() {
        return Err("请输入 Apple ID 和密码".to_string());
    }

    let app_for_2fa = app.clone();
    let state_for_2fa = state.clone();

    let two_factor_cb = move |params: TwoFactorCallbackParams| {
        let app_handle = app_for_2fa.clone();
        let shared = state_for_2fa.clone();
        async move {
            let (tx, rx) = oneshot::channel::<TwoFactorCallbackResponse>();
            {
                let mut guard = shared.two_factor_tx.lock().await;
                *guard = Some(tx);
            }

            let numbers = params
                .numbers
                .iter()
                .map(|n| TrustedPhoneDto {
                    id: n.id,
                    number_with_dial_code: n.number_with_dial_code.clone(),
                    obfuscated_number: n.number_with_dial_code.clone(),
                    push_mode: "sms".to_string(),
                })
                .collect();

            let _ = app_handle.emit(
                "desktop-2fa-required",
                TwoFactorEventPayload {
                    sms: params.sms,
                    unknown: params.unknown,
                    last_error: params.last_error,
                    numbers,
                },
            );

            match rx.await {
                Ok(resp) => Ok(resp),
                Err(_) => Ok(TwoFactorCallbackResponse::Abort),
            }
        }
    };

    let mut account_opt = None;
    let mut last_login_err = String::new();

    for ani_url in ANISETTE_URLS {
        let anisette = RemoteV3AnisetteProvider::default_provider()
            .map_err(|e| format!("初始化 Apple 认证服务失败：{}", map_apple_error(e)))?
            .set_url(ani_url)
            .set_serial_number("0".to_string())
            .set_storage(Box::new(KeyringStorage::new(
                "cqust-schedule-ios-installer-anisette".to_string(),
            )));

        match AppleAccount::builder(&trimmed_id.to_lowercase())
            .anisette_provider(anisette)
            .login(&password, two_factor_cb.clone())
            .await
        {
            Ok(acc) => {
                account_opt = Some(acc);
                break;
            }
            Err(e) => {
                let raw = e.to_string();
                last_login_err = map_apple_error(&e);
                let should_retry_node = raw.contains("503")
                    || raw.contains("502")
                    || raw.contains("startMachineProvisioning")
                    || raw.contains("Failed to get anisette")
                    || raw.contains("timed out");
                if !should_retry_node {
                    return Err(format!("Apple ID 登录失败：{last_login_err}"));
                }
            }
        }
    }

    let mut account =
        account_opt.ok_or_else(|| format!("Apple ID 登录失败：{last_login_err}"))?;

    let mut dev_session = DeveloperSession::from_account(&mut account)
        .await
        .map_err(|e| format!("获取开发者会话失败：{e}"))?;

    let teams = dev_session
        .list_teams()
        .await
        .map_err(|e| format!("获取开发者团队失败：{e}"))?;

    let team = teams
        .first()
        .ok_or_else(|| "当前 Apple ID 没有可用的签名团队".to_string())?;

    let team_dtos: Vec<TeamDto> = teams
        .iter()
        .map(|t| TeamDto {
            team_id: t.team_id.clone(),
            name: t.name.clone().unwrap_or_else(|| "Personal Team".to_string()),
        })
        .collect();

    let result = LoginResult {
        apple_id: trimmed_id.clone(),
        team_id: team.team_id.clone(),
        team_name: team
            .name
            .clone()
            .unwrap_or_else(|| "Personal Team".to_string()),
        teams: team_dtos,
    };

    let storage = KeyringStorage::new(CREDENTIAL_SERVICE_NAME.to_string());
    let key = trimmed_id.to_lowercase();
    if remember_password {
        let _ = storage.store(&key, &password);
    } else {
        let _ = storage.delete(&key);
    }

    Ok((
        result,
        SavedSession {
            apple_id: trimmed_id,
            dev_session,
            teams,
        },
    ))
}

pub fn make_max_certs_cb(app: AppHandle, shared: Arc<AppState>) -> MaxCertsCallbackBox {
    Box::new(move |certs: Vec<DevelopmentCertificate>| {
        let app_handle = app.clone();
        let state_ref = shared.clone();
        Box::pin(async move {
            let (tx, rx) = oneshot::channel::<Option<Vec<String>>>();
            {
                let mut guard = state_ref.max_certs_tx.lock().await;
                *guard = Some(tx);
            }
            let payload: Vec<CertDto> = certs
                .into_iter()
                .map(|c| CertDto {
                    serial_number: c.serial_number.unwrap_or_default(),
                    name: c.name.unwrap_or_else(|| "开发证书".to_string()),
                    machine_name: c.machine_name.unwrap_or_else(|| "未知设备".to_string()),
                })
                .collect();
            let _ = app_handle.emit("desktop-max-certs-required", payload);
            match rx.await {
                Ok(selection) => Ok(selection),
                Err(_) => Ok(None),
            }
        })
    })
}
