use std::collections::BTreeMap;
use std::io::Read;
use std::path::{Path, PathBuf};

use apple_codesign_quick::{
    Bundle, BundleInputs, BundleSigner, ProvisioningProfile, RustCryptoCmsSigner, SigningIdentity,
};
use base64::Engine;
use isideload::sideload::cert_identity::{APPLE_ROOT, APPLE_WWDR_G3_CERTIFICATE_DER};
use p12_keystore::{KeyStore, Pkcs12ImportPolicy};
use plist::{Dictionary, Value};
use rsa::pkcs8::DecodePrivateKey;
use rsa::RsaPrivateKey;
use serde::Serialize;
use x509_cert::der::Decode;
use x509_cert::Certificate;

pub struct SavedP12Session {
    pub team_id: String,
    pub private_key: RsaPrivateKey,
    pub certificate: Certificate,
    pub profile_bytes: Vec<u8>,
    pub profile: ProvisioningProfile,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct P12InfoResult {
    pub profile_name: String,
    pub team_id: String,
    pub expiration: Option<String>,
    pub device_count: Option<usize>,
}

// 解析并校验用户导入的 P12 证书与描述文件
pub fn parse_and_validate_p12(
    p12_base64: &str,
    password: &str,
    profile_base64: &str,
) -> Result<(P12InfoResult, SavedP12Session), String> {
    let p12_bytes = base64::engine::general_purpose::STANDARD
        .decode(p12_base64.trim())
        .map_err(|_| "P12 文件数据格式无效".to_string())?;
    let profile_bytes = base64::engine::general_purpose::STANDARD
        .decode(profile_base64.trim())
        .map_err(|_| "描述文件数据格式无效".to_string())?;

    let keystore = KeyStore::from_pkcs12(&p12_bytes, password, Pkcs12ImportPolicy::Strict)
        .or_else(|_| KeyStore::from_pkcs12(&p12_bytes, password, Pkcs12ImportPolicy::Relaxed))
        .map_err(|_| "P12 解析失败，请检查文件是否损坏或密码是否正确".to_string())?;

    let (_, chain) = keystore
        .private_key_chain()
        .ok_or_else(|| "P12 中未找到匹配的私钥和证书链".to_string())?;

    let private_key = RsaPrivateKey::from_pkcs8_der(chain.key().as_der())
        .map_err(|e| format!("读取 P12 私钥失败：{e}"))?;

    let cert_der = chain
        .certs()
        .first()
        .ok_or_else(|| "P12 中缺少签名证书".to_string())?
        .as_der()
        .to_vec();
    let certificate = Certificate::from_der(&cert_der)
        .map_err(|e| format!("解析 P12 证书失败：{e}"))?;

    let profile = ProvisioningProfile::parse(&profile_bytes)
        .map_err(|e| format!("解析描述文件失败：{e}"))?;

    let plist = profile.plist();
    let dev_certs = plist
        .get("DeveloperCertificates")
        .and_then(Value::as_array)
        .cloned()
        .unwrap_or_default();
    if !dev_certs.is_empty() {
        let matched = dev_certs
            .iter()
            .filter_map(Value::as_data)
            .any(|bytes| bytes == cert_der.as_slice());
        if !matched {
            return Err("P12 证书与所选描述文件不匹配".to_string());
        }
    }

    let profile_name = plist
        .get("Name")
        .and_then(Value::as_string)
        .unwrap_or("自定义证书")
        .to_string();
    let team_id = profile.team_id().to_string();
    let expiration_date = plist.get("ExpirationDate").and_then(Value::as_date);
    if let Some(exp) = expiration_date {
        let exp_time: std::time::SystemTime = exp.into();
        if exp_time < std::time::SystemTime::now() {
            return Err("所选描述文件已过期，请更换有效证书".to_string());
        }
    }
    let expiration = expiration_date
        .map(|d| d.to_xml_format().chars().take(10).collect::<String>());
    let device_count = plist
        .get("ProvisionedDevices")
        .and_then(Value::as_array)
        .map(|arr| arr.len());

    let info = P12InfoResult {
        profile_name: profile_name.clone(),
        team_id: team_id.clone(),
        expiration,
        device_count,
    };

    let session = SavedP12Session {
        team_id,
        private_key,
        certificate,
        profile_bytes,
        profile,
    };

    Ok((info, session))
}

fn build_certificate_chain(profile: &ProvisioningProfile) -> Result<Vec<Certificate>, String> {
    let mut chain = Vec::new();
    for der in profile.certificate_chain_der() {
        if let Ok(cert) = Certificate::from_der(der) {
            chain.push(cert);
        }
    }
    if chain.is_empty() {
        if let Ok(wwdr) = Certificate::from_der(APPLE_WWDR_G3_CERTIFICATE_DER) {
            chain.push(wwdr);
        }
        if let Ok(root) = Certificate::from_der(APPLE_ROOT) {
            chain.push(root);
        }
    }
    Ok(chain)
}

fn extract_ipa(ipa_path: &Path, dest_dir: &Path) -> Result<(), String> {
    let file = std::fs::File::open(ipa_path).map_err(|e| format!("打开安装包失败：{e}"))?;
    let mut archive = zip::ZipArchive::new(file).map_err(|e| format!("读取 IPA 压缩包失败：{e}"))?;

    for i in 0..archive.len() {
        let mut entry = archive
            .by_index(i)
            .map_err(|e| format!("解压条目失败：{e}"))?;
        let Some(rel_path) = entry.enclosed_name() else {
            continue;
        };
        let out_path = dest_dir.join(rel_path);
        if entry.is_dir() {
            std::fs::create_dir_all(&out_path).map_err(|e| format!("创建目录失败：{e}"))?;
        } else {
            if let Some(parent) = out_path.parent() {
                std::fs::create_dir_all(parent).map_err(|e| format!("创建目录失败：{e}"))?;
            }
            let mut out_file =
                std::fs::File::create(&out_path).map_err(|e| format!("写入文件失败：{e}"))?;
            std::io::copy(&mut entry, &mut out_file).map_err(|e| format!("解压文件失败：{e}"))?;
        }
    }
    Ok(())
}

fn find_main_app_dir(extract_dir: &Path) -> Result<PathBuf, String> {
    let payload_dir = extract_dir.join("Payload");
    let entries = std::fs::read_dir(&payload_dir)
        .map_err(|_| "IPA 中未找到 Payload 目录".to_string())?;
    for entry in entries.flatten() {
        let path = entry.path();
        if path.is_dir() && path.extension().and_then(|s| s.to_str()) == Some("app") {
            return Ok(path);
        }
    }
    Err("IPA 的 Payload 目录中未找到 .app 主程序".to_string())
}

fn read_bundle_id(app_dir: &Path) -> Option<String> {
    let info_path = app_dir.join("Info.plist");
    let mut buf = Vec::new();
    std::fs::File::open(info_path).ok()?.read_to_end(&mut buf).ok()?;
    let dict = Value::from_reader_xml(buf.as_slice())
        .or_else(|_| plist::from_bytes(&buf))
        .ok()?
        .into_dictionary()?;
    dict.get("CFBundleIdentifier")
        .and_then(Value::as_string)
        .map(|s| s.to_string())
}

fn build_entitlements_plist(profile: &ProvisioningProfile, bundle_id: &str) -> Dictionary {
    let mut ent = profile.entitlements().clone();
    let app_id = format!("{}.{}", profile.team_id(), bundle_id);
    ent.insert("application-identifier".to_string(), Value::String(app_id));
    ent.insert(
        "com.apple.developer.team-identifier".to_string(),
        Value::String(profile.team_id().to_string()),
    );
    ent
}

// 使用 P12 证书与描述文件离线重签 IPA，返回已签名 .app 目录路径
pub fn sign_ipa_with_p12(
    raw_ipa_path: &Path,
    session: &SavedP12Session,
    target_udid: &str,
) -> Result<PathBuf, String> {
    if let Some(devices) = session
        .profile
        .plist()
        .get("ProvisionedDevices")
        .and_then(Value::as_array)
    {
        let allowed = devices
            .iter()
            .filter_map(Value::as_string)
            .any(|udid| udid.eq_ignore_ascii_case(target_udid));
        if !allowed {
            return Err("当前 iPhone 的 UDID 不在该描述文件的授权列表中".to_string());
        }
    }

    let stamp = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.as_millis())
        .unwrap_or(0);
    let extract_dir = std::env::temp_dir().join(format!("cqust-p12-{stamp}"));
    std::fs::create_dir_all(&extract_dir).map_err(|e| format!("创建临时签名目录失败：{e}"))?;

    if let Err(err) = extract_ipa(raw_ipa_path, &extract_dir) {
        let _ = std::fs::remove_dir_all(&extract_dir);
        return Err(err);
    }

    let app_dir = match find_main_app_dir(&extract_dir) {
        Ok(dir) => dir,
        Err(err) => {
            let _ = std::fs::remove_dir_all(&extract_dir);
            return Err(err);
        }
    };

    let bundle_id = read_bundle_id(&app_dir).unwrap_or_else(|| "top.msfxp.schedule.ios".to_string());
    let entitlements_dict = build_entitlements_plist(&session.profile, &bundle_id);

    // 清理旧签名并写入描述文件
    let old_sig = app_dir.join("_CodeSignature");
    if old_sig.exists() {
        let _ = std::fs::remove_dir_all(&old_sig);
    }
    std::fs::write(app_dir.join("embedded.mobileprovision"), &session.profile_bytes)
        .map_err(|e| format!("写入描述文件失败：{e}"))?;

    let cert_chain = build_certificate_chain(&session.profile)?;
    let signer = RustCryptoCmsSigner::new(
        session.private_key.clone(),
        session.certificate.clone(),
        cert_chain,
    );
    let identity = SigningIdentity::certificate(&signer)
        .map_err(|e| format!("初始化签名身份失败：{e}"))?;

    let mut bundle = Bundle::open(&app_dir).map_err(|e| format!("打开应用包失败：{e}"))?;
    let mut profiles: BTreeMap<PathBuf, BundleInputs> = BTreeMap::new();
    profiles.insert(
        PathBuf::new(),
        BundleInputs {
            entitlements: entitlements_dict,
            profile: Some(session.profile_bytes.clone()),
        },
    );

    let bundle_signer = BundleSigner {
        identity,
        bundles: profiles,
    };
    if let Err(err) = bundle_signer.sign(&mut bundle) {
        let _ = std::fs::remove_dir_all(&extract_dir);
        return Err(format!("P12 重签失败：{err}"));
    }

    Ok(app_dir)
}
