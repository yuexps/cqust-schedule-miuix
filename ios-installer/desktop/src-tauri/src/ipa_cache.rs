use std::path::{Path, PathBuf};

use futures_util::StreamExt;
use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};
use tauri::{AppHandle, Emitter, Manager};
use tokio::io::AsyncWriteExt;

const LATEST_MANIFEST_URL: &str = "https://cqust.msfxp.top/latest.json";

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct ProgressEventPayload {
    pub phase: String,
    pub percent: u8,
    pub status: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
struct ManifestPayload {
    tag_name: String,
    assets: Vec<ManifestAsset>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ManifestAsset {
    pub name: String,
    pub size: Option<u64>,
    pub sha256: Option<String>,
    pub github_download_url: Option<String>,
    pub gitee_download_url: Option<String>,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct PureIpaMeta {
    pub tag_name: String,
    pub file_name: String,
    pub size: u64,
    pub sha256: String,
    pub gitee_available: bool,
    pub github_available: bool,
}

pub fn emit_progress(app: &AppHandle, phase: &str, percent: u8, status: impl Into<String>) {
    let _ = app.emit(
        "desktop-progress",
        ProgressEventPayload {
            phase: phase.to_string(),
            percent,
            status: status.into(),
        },
    );
}

pub async fn fetch_manifest() -> Result<(String, Vec<ManifestAsset>), String> {
    let client = reqwest::Client::builder()
        .user_agent("cqust-schedule-ios-installer/0.1")
        .build()
        .map_err(|e| format!("初始化网络客户端失败：{e}"))?;

    let manifest: ManifestPayload = client
        .get(LATEST_MANIFEST_URL)
        .send()
        .await
        .map_err(|e| format!("获取最新版本失败：{e}"))?
        .error_for_status()
        .map_err(|e| format!("获取最新版本响应异常：{e}"))?
        .json()
        .await
        .map_err(|e| format!("解析最新版本清单失败：{e}"))?;

    Ok((manifest.tag_name, manifest.assets))
}

pub fn pick_variant_asset(assets: &[ManifestAsset], variant: &str) -> Result<ManifestAsset, String> {
    let want_widget = variant == "widget";
    assets
        .iter()
        .find(|a| {
            let lower = a.name.to_lowercase();
            if want_widget {
                lower.ends_with("-ios-arm64-widget-unsigned.ipa")
            } else {
                lower.ends_with("-ios-arm64-unsigned.ipa") && !lower.contains("-widget")
            }
        })
        .cloned()
        .ok_or_else(|| {
            if want_widget {
                "最新版本清单中未找到小组件版 IPA".to_string()
            } else {
                "最新版本清单中未找到纯净版 IPA".to_string()
            }
        })
}

pub async fn resolve_asset(variant: &str) -> Result<(String, ManifestAsset), String> {
    let (tag_name, assets) = fetch_manifest().await?;
    let asset = pick_variant_asset(&assets, variant)?;
    Ok((tag_name, asset))
}

pub fn get_cache_dir(app: &AppHandle) -> Result<PathBuf, String> {
    let dir = app
        .path()
        .app_local_data_dir()
        .map_err(|e| format!("无法获取应用数据目录：{e}"))?
        .join("cache");
    std::fs::create_dir_all(&dir).map_err(|e| format!("创建缓存目录失败：{e}"))?;
    Ok(dir)
}

fn compute_file_sha256(path: &Path) -> Result<String, String> {
    use std::io::Read;
    let mut file = std::fs::File::open(path).map_err(|e| format!("读取安装包失败：{e}"))?;
    let mut hasher = Sha256::new();
    let mut buf = [0u8; 64 * 1024];
    loop {
        let n = file.read(&mut buf).map_err(|e| format!("读取安装包失败：{e}"))?;
        if n == 0 {
            break;
        }
        hasher.update(&buf[..n]);
    }
    Ok(hex::encode(hasher.finalize()))
}

pub fn is_valid_cached_ipa(path: &Path, expected_sha256: Option<&str>) -> bool {
    let Ok(meta) = std::fs::metadata(path) else {
        return false;
    };
    if meta.len() <= 1024 * 1024 {
        return false;
    }
    match expected_sha256.map(str::trim).filter(|s| !s.is_empty()) {
        Some(expected) => compute_file_sha256(path)
            .map(|actual| actual.eq_ignore_ascii_case(expected))
            .unwrap_or(false),
        None => true,
    }
}

pub fn cleanup_old_ipa_cache(cache_dir: &Path, keep_file_name: &str) {
    let Ok(entries) = std::fs::read_dir(cache_dir) else {
        return;
    };
    let clear_all = keep_file_name.is_empty();
    let keep_is_widget = keep_file_name.to_lowercase().contains("-widget");
    for entry in entries.flatten() {
        let path = entry.path();
        if !path.is_file() {
            continue;
        }
        let name = path.file_name().and_then(|n| n.to_str()).unwrap_or("");
        if !clear_all && name == keep_file_name {
            continue;
        }
        let lower = name.to_lowercase();
        if lower.ends_with(".ipa.part") {
            let _ = std::fs::remove_file(&path);
            continue;
        }
        if !lower.ends_with(".ipa") {
            continue;
        }
        // 下载时仅清理同类型旧版本，纯净版与小组件版各保留一份
        if clear_all || lower.contains("-widget") == keep_is_widget {
            let _ = std::fs::remove_file(&path);
        }
    }
}

pub async fn ensure_local_ipa(
    app: &AppHandle,
    preferred_source: &str,
    variant: &str,
) -> Result<(PathBuf, String), String> {
    let (tag_name, asset) = resolve_asset(variant).await?;
    let cache_dir = get_cache_dir(app)?;
    let local_path = cache_dir.join(&asset.name);
    let expected_sha = asset.sha256.as_deref();

    if is_valid_cached_ipa(&local_path, expected_sha) {
        emit_progress(app, "downloading", 100, "已命中本地缓存");
        return Ok((local_path, asset.name));
    }

    let gitee_url = asset.gitee_download_url.clone().unwrap_or_default();
    let github_url = asset.github_download_url.clone().unwrap_or_default();
    let candidates = if preferred_source == "github" {
        vec![("GitHub", github_url), ("Gitee", gitee_url)]
    } else {
        vec![("Gitee", gitee_url), ("GitHub", github_url)]
    };

    let client = reqwest::Client::builder()
        .user_agent("cqust-schedule-ios-installer/0.1")
        .build()
        .map_err(|e| format!("初始化下载客户端失败：{e}"))?;

    let mut last_err = "没有可用的下载链接".to_string();
    for (label, url) in candidates {
        if url.is_empty() {
            continue;
        }
        emit_progress(app, "downloading", 5, format!("正在通过 {label} 下载 {tag_name}…"));
        let res = match client.get(&url).send().await {
            Ok(r) if r.status().is_success() => r,
            Ok(r) => {
                last_err = format!("{label} 返回 HTTP {}", r.status());
                continue;
            }
            Err(e) => {
                last_err = format!("{label} 下载失败：{e}");
                continue;
            }
        };

        let total = res.content_length().or(asset.size).unwrap_or(0);
        let tmp_path = local_path.with_extension("ipa.part");
        let mut file = tokio::fs::File::create(&tmp_path)
            .await
            .map_err(|e| format!("创建临时安装包失败：{e}"))?;

        let mut stream = res.bytes_stream();
        let mut downloaded: u64 = 0;
        while let Some(chunk) = stream.next().await {
            let bytes = match chunk {
                Ok(b) => b,
                Err(e) => {
                    last_err = format!("{label} 读取数据失败：{e}");
                    let _ = tokio::fs::remove_file(&tmp_path).await;
                    downloaded = 0;
                    break;
                }
            };
            file.write_all(&bytes)
                .await
                .map_err(|e| format!("写入安装包失败：{e}"))?;
            downloaded += bytes.len() as u64;
            if total > 0 {
                let percent = ((downloaded as f64 / total as f64) * 100.0).min(100.0) as u8;
                emit_progress(app, "downloading", percent, format!("正在通过 {label} 下载…"));
            }
        }
        file.flush()
            .await
            .map_err(|e| format!("刷新安装包失败：{e}"))?;
        drop(file);

        if downloaded > 1024 * 1024 && tmp_path.exists() {
            if let Some(expected) = expected_sha.map(str::trim).filter(|s| !s.is_empty()) {
                let actual = compute_file_sha256(&tmp_path)?;
                if !actual.eq_ignore_ascii_case(expected) {
                    let _ = std::fs::remove_file(&tmp_path);
                    last_err = format!("{label} 下载文件 SHA-256 校验失败，请切换下载源重试");
                    continue;
                }
            }
            let _ = std::fs::rename(&tmp_path, &local_path);
            cleanup_old_ipa_cache(&cache_dir, &asset.name);
            emit_progress(app, "downloading", 100, "安装包下载完成");
            return Ok((local_path, asset.name));
        }
    }

    Err(last_err)
}
