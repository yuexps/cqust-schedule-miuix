const internals = window.__TAURI_INTERNALS__;

async function invoke(cmd, args) {
  if (!internals?.invoke) {
    throw new Error('未检测到 Tauri 运行环境');
  }
  return await internals.invoke(cmd, args);
}

async function listen(event, handler) {
  if (!internals?.invoke || !internals.transformCallback) return () => {};
  const id = internals.transformCallback((evt) => {
    if (evt && 'payload' in evt) handler(evt.payload);
  });
  const unlistenId = await internals.invoke('plugin:event|listen', {
    event,
    target: { kind: 'Any' },
    handler: id,
  });
  return () => {
    void internals.invoke('plugin:event|unlisten', { event, eventId: unlistenId });
  };
}

const LAST_APPLE_ID_KEY = 'cqust:last-apple-id';

const state = {
  variant: 'pure',
  source: 'gitee',
  metaByVariant: { pure: null, widget: null },
  meta: null,
  isCached: false,
  installerUpdateUrl: '',
  installerUpdateForce: false,
  devices: [],
  device: null,
  authMode: 'apple',
  account: null,
  p12Info: null,
  p12Base64: '',
  profileBase64: '',
  teams: [],
  selectedTeamId: null,
  signedFileName: null,
  busy: false,
  loggingIn: false,
  twoFactorSubmitting: false,
  twoFactorNumbers: [],
  twoFactorIsSms: false,
};

const el = (id) => document.getElementById(id);

function formatSize(bytes) {
  if (!bytes || bytes <= 0) return '未知大小';
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

function setBadge(id, num, status) {
  const node = el(id);
  node.className = 'step-num';
  if (status === 'done') {
    node.classList.add('done');
    node.textContent = '✓';
  } else {
    node.textContent = String(num);
    if (status === 'active') node.classList.add('active');
  }
}

function setButtonStyle(id, isPrimary) {
  const btn = el(id);
  btn.classList.remove('btn-accent', 'btn-ghost');
  btn.classList.add(isPrimary ? 'btn-accent' : 'btn-ghost');
}

function render() {
  const isP12Mode = state.authMode === 'p12';
  const step1Done = Boolean(state.device);
  const step2Done = isP12Mode ? Boolean(state.p12Info) : Boolean(state.account);
  const step3Done = Boolean(state.signedFileName);
  const activeStep = !step1Done ? 1 : !step2Done ? 2 : !step3Done ? 3 : 4;

  // 左侧元信息
  if (state.meta) {
    el('versionText').textContent = state.meta.tagName;
    el('sizeText').textContent = formatSize(state.meta.size);
    el('shaText').textContent = state.meta.sha256 ? state.meta.sha256.slice(0, 8) : '—';
  }
  const cacheEl = el('cacheStatus');
  cacheEl.textContent = state.isCached ? '已缓存' : '未缓存';
  cacheEl.className = state.isCached ? 'meta-value ok' : 'meta-value';
  el('clearCacheBtn').classList.toggle('hidden', !state.isCached || state.busy);

  // 左侧底部状态
  el('dotDevice').className = step1Done ? 'dot ok' : 'dot';
  const deviceLabel = step1Done
    ? state.device.name || `${state.device.udid.slice(0, 8)}…`
    : '未连接 iPhone';
  el('labelDevice').textContent = deviceLabel;
  el('labelDevice').title = step1Done ? `${state.device.name || ''} ${state.device.udid}`.trim() : '';
  el('dotAccount').className = step2Done ? 'dot ok' : 'dot';
  const credentialLabel = isP12Mode
    ? state.p12Info?.profileName || '未导入 P12 证书'
    : state.account?.appleId || '未登录 Apple ID';
  el('labelAccount').textContent = credentialLabel;
  el('labelAccount').title = step2Done ? credentialLabel : '';

  // 忙碌时禁用侧边栏切换
  for (const btn of document.querySelectorAll('.seg-btn, .variant-btn, .auth-tab-btn')) {
    btn.disabled = state.busy;
  }

  // 步骤徽章与按钮状态
  setBadge('badge1', 1, step1Done ? 'done' : activeStep === 1 ? 'active' : 'idle');
  setBadge('badge2', 2, step2Done ? 'done' : activeStep === 2 ? 'active' : 'idle');
  setBadge('badge3', 3, step3Done ? 'done' : activeStep === 3 ? 'active' : 'idle');
  setBadge('badge4', 4, activeStep === 4 ? 'active' : 'idle');

  el('deviceDesc').textContent = step1Done
    ? `已连接 · ${state.device.name ? `${state.device.name} · ` : ''}${state.device.udid.slice(0, 10)}…`
    : '数据线连接电脑后，在手机上点击「信任此电脑」';
  el('deviceDesc').title = step1Done ? `${state.device.name || ''} ${state.device.udid}`.trim() : '';
  el('connectBtn').textContent = state.busy && !step1Done ? '连接中…' : step1Done ? '重新连接' : '连接设备';
  setButtonStyle('connectBtn', activeStep === 1);
  el('connectBtn').disabled = state.busy;

  el('authStepTitle').textContent = isP12Mode ? '导入 P12 证书' : '登录 Apple ID';
  el('accountDesc').textContent = isP12Mode
    ? state.p12Info
      ? `已导入 · ${state.p12Info.profileName}${state.p12Info.expiration ? ` · 至 ${state.p12Info.expiration}` : ''}`
      : '选择 .p12 证书、密码与描述文件'
    : state.account
      ? `已登录 · ${state.account.appleId}`
      : '免费 Apple ID 即可，凭证仅本地直连 Apple';
  el('accountDesc').title = step2Done ? credentialLabel : '';
  el('loginBtn').textContent = isP12Mode
    ? state.p12Info
      ? '更换证书'
      : '导入证书'
    : state.account
      ? '切换账号'
      : '登录账号';
  setButtonStyle('loginBtn', activeStep === 2);
  el('loginBtn').disabled = state.busy;

  const tipTrust = el('tipTrust');
  if (tipTrust) {
    tipTrust.innerHTML = isP12Mode
      ? '<strong>信任证书</strong>：如提示未受信任，前往设置 → 通用 → VPN 与设备管理'
      : '<strong>信任证书</strong>：设置 → 通用 → VPN 与设备管理 → 信任你的 Apple ID 证书';
  }
  const tipRenew = el('tipRenew');
  if (tipRenew) {
    tipRenew.innerHTML = isP12Mode
      ? '<strong>证书续签</strong>：以描述文件有效期为准，到期后覆盖安装'
      : '<strong>7 天续签</strong>：到期后覆盖安装，课表数据不丢失';
  }

  el('signDesc').textContent = step3Done
    ? `已签名 · ${state.signedFileName}`
    : state.isCached
      ? '已缓存，点击直接签名'
      : '点击后自动下载并签名';
  el('signDesc').title = step3Done ? state.signedFileName : '';
  el('signBtn').textContent = step3Done ? '重新签名' : '开始签名';
  setButtonStyle('signBtn', activeStep === 3);
  el('signBtn').disabled = state.busy || !step1Done || !step2Done;

  el('installDesc').textContent = step3Done
    ? '点击安装到已连接的 iPhone'
    : '完成第 3 步签名后可直接安装';
  setButtonStyle('installBtn', activeStep === 4);
  el('installBtn').disabled = state.busy || !step1Done || !step3Done;
}

function showProgress(title, status, percent, mode = 'busy') {
  el('progressModal').classList.remove('hidden');
  el('progressTitle').textContent = title;
  el('progressStatus').textContent = status;
  const fill = el('progressFill');
  fill.style.width = `${Math.max(4, Math.min(100, percent))}%`;
  fill.className = 'progress-fill';
  if (mode === 'done') fill.classList.add('done');
  if (mode === 'failed') fill.classList.add('failed');
  el('progressActions').classList.toggle('hidden', mode === 'busy');
}

function hideProgress() {
  el('progressModal').classList.add('hidden');
}

function applyDevices(devices) {
  state.devices = devices;
  state.device = devices[0];
  state.signedFileName = null;
  const select = el('deviceSelect');
  select.innerHTML = '';
  for (const dev of devices) {
    const opt = document.createElement('option');
    opt.value = dev.udid;
    opt.textContent = dev.name ? `${dev.name} (${dev.udid.slice(0, 8)}…)` : dev.udid;
    select.appendChild(opt);
  }
  el('devicePickerRow').classList.toggle('hidden', devices.length <= 1);
}

async function autoDetectDevices() {
  try {
    const devices = await invoke('list_devices');
    if (Array.isArray(devices) && devices.length > 0 && !state.device) {
      applyDevices(devices);
      render();
    }
  } catch {
    // 启动静默检测失败时不弹出错误提示
  }
}

function setSegmentedActive(btn, activeIndex) {
  const seg = btn.closest('.segmented');
  if (seg) seg.dataset.active = String(activeIndex);
}

function applyVariantMeta(variant) {
  const entry = state.metaByVariant[variant];
  if (!entry) return;
  state.meta = entry.meta;
  state.isCached = entry.isCached;
}

async function loadMeta(shouldAutoDetect = true) {
  try {
    const all = await invoke('get_all_ipa_meta');
    state.metaByVariant.pure = all?.pure || null;
    state.metaByVariant.widget = all?.widget || null;
    applyVariantMeta(state.variant);
  } catch (err) {
    el('versionText').textContent = '获取失败';
    el('sizeText').textContent = '—';
    el('deviceErrorText').textContent = String(err);
    el('deviceError').classList.remove('hidden');
  }
  render();
  if (shouldAutoDetect) {
    void autoDetectDevices();
  }
}

// 绑定包类型切换
for (const btn of document.querySelectorAll('.variant-btn')) {
  btn.addEventListener('click', () => {
    if (state.busy || state.variant === btn.dataset.variant) return;
    state.variant = btn.dataset.variant;
    state.signedFileName = null;
    for (const item of document.querySelectorAll('.variant-btn')) {
      item.classList.toggle('active', item === btn);
    }
    setSegmentedActive(btn, state.variant === 'widget' ? 1 : 0);
    applyVariantMeta(state.variant);
    render();
  });
}

// 绑定下载源切换
for (const btn of document.querySelectorAll('.seg-btn')) {
  btn.addEventListener('click', () => {
    if (state.busy) return;
    state.source = btn.dataset.source;
    for (const item of document.querySelectorAll('.seg-btn')) {
      item.classList.toggle('active', item === btn);
    }
    setSegmentedActive(btn, state.source === 'github' ? 1 : 0);
  });
}

// 清除缓存
el('clearCacheBtn').addEventListener('click', async () => {
  try {
    await invoke('clear_ipa_cache');
    state.isCached = false;
    if (state.metaByVariant.pure) state.metaByVariant.pure.isCached = false;
    if (state.metaByVariant.widget) state.metaByVariant.widget.isCached = false;
    state.signedFileName = null;
    render();
  } catch (err) {
    showProgress('清除失败', String(err), 100, 'failed');
  }
});

// 打开微软商店安装 iTunes
el('downloadItunesBtn').addEventListener('click', () => {
  void invoke('open_external', { url: 'ms-windows-store://pdp/?ProductId=9PB2MZ1ZMB1S' });
});

// 1. 连接设备
el('connectBtn').addEventListener('click', async () => {
  state.busy = true;
  el('deviceError').classList.add('hidden');
  el('downloadItunesBtn').classList.add('hidden');
  render();
  try {
    const devices = await invoke('list_devices');
    if (!devices || devices.length === 0) {
      throw new Error('未检测到已连接的 iPhone，请检查数据线并点击手机上的「信任此电脑」。');
    }
    applyDevices(devices);
  } catch (err) {
    state.devices = [];
    state.device = null;
    state.signedFileName = null;
    el('devicePickerRow').classList.add('hidden');
    const msg = String(err);
    el('deviceErrorText').textContent = msg;
    el('deviceError').classList.remove('hidden');
    if (msg.includes('iTunes')) {
      el('downloadItunesBtn').classList.remove('hidden');
    }
  } finally {
    state.busy = false;
    render();
  }
});

// 多设备 / 多团队下拉切换
el('deviceSelect').addEventListener('change', (e) => {
  const found = state.devices.find((d) => d.udid === e.target.value);
  if (found) {
    state.device = found;
    state.signedFileName = null;
    render();
  }
});

el('teamSelect').addEventListener('change', (e) => {
  state.selectedTeamId = e.target.value || null;
  state.signedFileName = null;
  render();
});

function setAuthMode(mode) {
  if (state.authMode !== mode) {
    state.signedFileName = null;
  }
  state.authMode = mode;
  for (const btn of document.querySelectorAll('.auth-tab-btn')) {
    const isActive = btn.dataset.authMode === mode;
    btn.classList.toggle('active', isActive);
    if (isActive) setSegmentedActive(btn, mode === 'p12' ? 1 : 0);
  }
  el('loginTitle').textContent = mode === 'p12' ? '导入 P12 证书' : '登录 Apple ID';
  el('appleAuthPanel').classList.toggle('hidden', mode !== 'apple');
  el('p12AuthPanel').classList.toggle('hidden', mode !== 'p12');
  el('loginSubmitBtn').textContent = mode === 'p12' ? '确定' : '登录';
  el('loginError').classList.add('hidden');
  el('teamPickerRow').classList.toggle('hidden', mode === 'p12' || state.teams.length <= 1);
  render();
}

function readFileAsBase64(file) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => {
      const result = String(reader.result || '');
      const comma = result.indexOf(',');
      resolve(comma >= 0 ? result.slice(comma + 1) : result);
    };
    reader.onerror = () => reject(new Error('读取文件失败'));
    reader.readAsDataURL(file);
  });
}

for (const btn of document.querySelectorAll('.auth-tab-btn')) {
  btn.addEventListener('click', () => {
    if (state.busy || state.loggingIn) return;
    setAuthMode(btn.dataset.authMode);
  });
}

el('p12FileInput').addEventListener('change', async (e) => {
  const file = e.target.files?.[0];
  if (!file) return;
  if (file.size > 2 * 1024 * 1024) {
    el('loginError').textContent = 'P12 文件过大，请确认选择了正确的 .p12 证书';
    el('loginError').classList.remove('hidden');
    e.target.value = '';
    return;
  }
  try {
    state.p12Base64 = await readFileAsBase64(file);
    el('p12FileName').textContent = file.name;
    el('p12FileName').classList.add('selected');
    el('loginError').classList.add('hidden');
  } catch (err) {
    el('loginError').textContent = String(err);
    el('loginError').classList.remove('hidden');
  }
});

el('profileFileInput').addEventListener('change', async (e) => {
  const file = e.target.files?.[0];
  if (!file) return;
  if (file.size > 5 * 1024 * 1024) {
    el('loginError').textContent = '描述文件过大，请确认选择了正确的 .mobileprovision 文件';
    el('loginError').classList.remove('hidden');
    e.target.value = '';
    return;
  }
  try {
    state.profileBase64 = await readFileAsBase64(file);
    el('profileFileName').textContent = file.name;
    el('profileFileName').classList.add('selected');
    el('loginError').classList.add('hidden');
  } catch (err) {
    el('loginError').textContent = String(err);
    el('loginError').classList.remove('hidden');
  }
});

// 2. 签名凭证弹窗
async function openLoginModal() {
  el('loginError').classList.add('hidden');
  setAuthMode(state.authMode);
  el('passwordInput').value = '';
  el('rememberPasswordInput').checked = true;
  try {
    const savedEmail = localStorage.getItem(LAST_APPLE_ID_KEY) || '';
    if (savedEmail && !el('appleIdInput').value.trim()) {
      el('appleIdInput').value = savedEmail;
    }
    const email = el('appleIdInput').value.trim();
    if (email) {
      const savedPwd = await invoke('get_saved_password', { appleId: email });
      if (savedPwd) {
        el('passwordInput').value = savedPwd;
        el('rememberPasswordInput').checked = true;
      }
    }
  } catch {
    // 读取凭据失败时降级为手动输入
  }
  el('loginModal').classList.remove('hidden');
  if (state.authMode === 'apple') {
    if (el('appleIdInput').value.trim()) {
      el('passwordInput').focus();
    } else {
      el('appleIdInput').focus();
    }
  }
}

function closeLoginModal() {
  if (state.loggingIn) return;
  el('loginModal').classList.add('hidden');
}

el('loginBtn').addEventListener('click', openLoginModal);
el('loginCloseBtn').addEventListener('click', closeLoginModal);
el('loginCancelBtn').addEventListener('click', closeLoginModal);

el('appleIdInput').addEventListener('input', () => {
  el('loginError').classList.add('hidden');
});

el('loginSubmitBtn').addEventListener('click', async () => {
  if (state.loggingIn) return;
  if (state.authMode === 'p12') {
    const password = el('p12PasswordInput').value;
    if (!state.p12Base64 || !state.profileBase64) {
      el('loginError').textContent = '请选择 .p12 证书和 .mobileprovision 描述文件';
      el('loginError').classList.remove('hidden');
      return;
    }
    state.loggingIn = true;
    el('loginError').classList.add('hidden');
    el('loginSubmitBtn').disabled = true;
    el('loginCancelBtn').disabled = true;
    el('loginCloseBtn').disabled = true;
    el('loginSubmitBtn').textContent = '校验中…';
    try {
      const info = await invoke('load_p12_credentials', {
        p12Base64: state.p12Base64,
        password,
        profileBase64: state.profileBase64,
      });
      state.p12Info = info;
      state.account = null;
      state.teams = [];
      state.selectedTeamId = info.teamId;
      el('teamPickerRow').classList.add('hidden');
      state.signedFileName = null;
      state.loggingIn = false;
      closeLoginModal();
    } catch (err) {
      el('loginError').textContent = String(err);
      el('loginError').classList.remove('hidden');
    } finally {
      state.loggingIn = false;
      el('loginSubmitBtn').disabled = false;
      el('loginCancelBtn').disabled = false;
      el('loginCloseBtn').disabled = false;
      el('loginSubmitBtn').textContent = '确定';
      render();
    }
    return;
  }

  const appleId = el('appleIdInput').value.trim();
  const password = el('passwordInput').value;
  if (!appleId || !password) {
    el('loginError').textContent = '请输入 Apple ID 和密码';
    el('loginError').classList.remove('hidden');
    return;
  }
  state.loggingIn = true;
  el('loginError').classList.add('hidden');
  el('loginSubmitBtn').disabled = true;
  el('loginCancelBtn').disabled = true;
  el('loginCloseBtn').disabled = true;
  el('loginSubmitBtn').textContent = '登录中…';
  try {
    const rememberPassword = el('rememberPasswordInput').checked;
    const result = await invoke('apple_login', { appleId, password, rememberPassword });
    try {
      localStorage.setItem(LAST_APPLE_ID_KEY, appleId);
    } catch {
      // 忽略 localStorage 不可用
    }
    state.account = result;
    state.p12Info = null;
    state.teams = Array.isArray(result.teams) ? result.teams : [];
    state.selectedTeamId = result.teamId || null;
    const teamSelect = el('teamSelect');
    teamSelect.innerHTML = '';
    for (const t of state.teams) {
      const opt = document.createElement('option');
      opt.value = t.teamId;
      opt.textContent = `${t.name} (${t.teamId})`;
      teamSelect.appendChild(opt);
    }
    el('teamPickerRow').classList.toggle('hidden', state.teams.length <= 1);
    state.signedFileName = null;
    state.loggingIn = false;
    closeLoginModal();
  } catch (err) {
    el('loginError').textContent = String(err);
    el('loginError').classList.remove('hidden');
  } finally {
    state.loggingIn = false;
    el('loginSubmitBtn').disabled = false;
    el('loginCancelBtn').disabled = false;
    el('loginCloseBtn').disabled = false;
    el('loginSubmitBtn').textContent = state.authMode === 'p12' ? '确定' : '登录';
    render();
  }
});

el('passwordInput').addEventListener('keydown', (e) => {
  if (e.key === 'Enter') el('loginSubmitBtn').click();
});

el('p12PasswordInput').addEventListener('keydown', (e) => {
  if (e.key === 'Enter') el('loginSubmitBtn').click();
});

// 双重认证弹窗
function closeTwoFactor(cancel) {
  el('twoFactorModal').classList.add('hidden');
  el('twoFactorPhones').classList.add('hidden');
  if (cancel) {
    void invoke('submit_two_factor', { action: 'abort' });
  }
}

el('twoFactorCloseBtn').addEventListener('click', () => closeTwoFactor(true));
el('twoFactorCancelBtn').addEventListener('click', () => closeTwoFactor(true));

el('twoFactorSmsBtn').addEventListener('click', () => {
  const phonesBox = el('twoFactorPhones');
  if (state.twoFactorIsSms) {
    void invoke('submit_two_factor', { action: 'device' });
    el('twoFactorModal').classList.add('hidden');
    return;
  }
  if (!state.twoFactorNumbers.length) return;
  if (state.twoFactorNumbers.length === 1) {
    void invoke('submit_two_factor', { action: 'sms', phoneId: state.twoFactorNumbers[0].id });
    el('twoFactorModal').classList.add('hidden');
    return;
  }
  phonesBox.innerHTML = '';
  for (const num of state.twoFactorNumbers) {
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'phone-item';
    btn.textContent = num.numberWithDialCode || num.obfuscatedNumber;
    btn.addEventListener('click', () => {
      void invoke('submit_two_factor', { action: 'sms', phoneId: num.id });
      el('twoFactorModal').classList.add('hidden');
    });
    phonesBox.appendChild(btn);
  }
  phonesBox.classList.remove('hidden');
});

el('twoFactorResendBtn').addEventListener('click', () => {
  void invoke('submit_two_factor', { action: 'resend' });
  el('twoFactorHint').textContent = '已请求重新发送验证码，请稍候查收。';
});

el('twoFactorSubmitBtn').addEventListener('click', async () => {
  if (state.twoFactorSubmitting) return;
  const code = el('twoFactorInput').value.trim();
  if (!code) {
    el('twoFactorError').textContent = '请输入验证码';
    el('twoFactorError').classList.remove('hidden');
    return;
  }
  state.twoFactorSubmitting = true;
  el('twoFactorSubmitBtn').disabled = true;
  el('twoFactorSubmitBtn').textContent = '验证中…';
  try {
    await invoke('submit_two_factor', { action: 'code', code });
    closeTwoFactor(false);
  } catch (err) {
    el('twoFactorError').textContent = String(err);
    el('twoFactorError').classList.remove('hidden');
  } finally {
    state.twoFactorSubmitting = false;
    el('twoFactorSubmitBtn').disabled = false;
    el('twoFactorSubmitBtn').textContent = '验证';
  }
});

el('twoFactorInput').addEventListener('keydown', (e) => {
  if (e.key === 'Enter') el('twoFactorSubmitBtn').click();
});

// 证书满 3 张选择吊销弹窗
function closeMaxCerts(cancel) {
  el('maxCertsModal').classList.add('hidden');
  if (cancel) {
    void invoke('submit_max_certs', { serialNumbers: null });
  }
}

el('maxCertsCloseBtn').addEventListener('click', () => closeMaxCerts(true));
el('maxCertsCancelBtn').addEventListener('click', () => closeMaxCerts(true));

el('maxCertsSubmitBtn').addEventListener('click', async () => {
  const checked = [...el('maxCertsList').querySelectorAll('input[type="checkbox"]:checked')].map((i) => i.value);
  if (!checked.length) {
    el('maxCertsError').textContent = '请至少选择 1 张旧证书。';
    el('maxCertsError').classList.remove('hidden');
    return;
  }
  const btn = el('maxCertsSubmitBtn');
  btn.disabled = true;
  btn.textContent = '提交中…';
  try {
    await invoke('submit_max_certs', { serialNumbers: checked });
    closeMaxCerts(false);
  } catch (err) {
    el('maxCertsError').textContent = String(err);
    el('maxCertsError').classList.remove('hidden');
  } finally {
    btn.disabled = false;
    btn.textContent = '吊销并继续';
  }
});

// Esc 键安全关闭弹窗
document.addEventListener('keydown', (e) => {
  if (e.key !== 'Escape') return;
  if (!el('updateModal').classList.contains('hidden')) {
    if (!state.installerUpdateForce) el('updateModal').classList.add('hidden');
  } else if (!el('maxCertsModal').classList.contains('hidden')) {
    closeMaxCerts(true);
  } else if (!el('twoFactorModal').classList.contains('hidden')) {
    closeTwoFactor(true);
  } else if (!el('loginModal').classList.contains('hidden')) {
    closeLoginModal();
  } else if (!el('progressModal').classList.contains('hidden') && !state.busy) {
    hideProgress();
  }
});

// 3. 开始签名
el('signBtn').addEventListener('click', async () => {
  const hasCred = state.authMode === 'p12' ? Boolean(state.p12Info) : Boolean(state.account);
  if (!state.device || !hasCred) return;
  state.busy = true;
  render();
  showProgress('正在签名安装包', '准备下载或校验缓存…', 5, 'busy');
  try {
    const res = await invoke('sign_latest_ipa', {
      source: state.source,
      targetUdid: state.device.udid,
      teamId: state.selectedTeamId,
      variant: state.variant,
    });
    state.signedFileName = res.fileName;
    state.isCached = true;
    if (state.metaByVariant[state.variant]) {
      state.metaByVariant[state.variant].isCached = true;
    }
    showProgress('签名完成', '现在可以点击「安装到设备」', 100, 'done');
  } catch (err) {
    showProgress('签名失败', String(err), 100, 'failed');
  } finally {
    state.busy = false;
    render();
  }
});

// 4. 安装到设备
el('installBtn').addEventListener('click', async () => {
  if (!state.device || !state.signedFileName) return;
  state.busy = true;
  render();
  showProgress('正在安装到 iPhone', '正在连接设备并传输安装包…', 5, 'busy');
  try {
    await invoke('install_signed_ipa', {
      targetUdid: state.device.udid,
      teamId: state.selectedTeamId,
    });
    state.signedFileName = null;
    const doneMsg = state.authMode === 'p12'
      ? '安装完成，可在手机直接打开重科课表'
      : '首次安装需在手机设置中信任证书，续签可直接打开';
    showProgress('安装完成', doneMsg, 100, 'done');
  } catch (err) {
    showProgress('安装失败', String(err), 100, 'failed');
  } finally {
    state.busy = false;
    render();
  }
});

el('progressCloseBtn').addEventListener('click', hideProgress);

// 监听 Rust 事件
void listen('desktop-progress', (payload) => {
  const titles = {
    downloading: '正在下载安装包',
    signing: '正在签名安装包',
    installing: '正在安装到 iPhone',
  };
  showProgress(titles[payload.phase] || '处理中…', payload.status, payload.percent, 'busy');
});

void listen('desktop-2fa-required', (payload) => {
  state.twoFactorNumbers = Array.isArray(payload.numbers) ? payload.numbers : [];
  state.twoFactorIsSms = Boolean(payload.sms);
  el('twoFactorError').classList.add('hidden');
  el('twoFactorPhones').classList.add('hidden');
  el('twoFactorInput').value = '';
  el('twoFactorHint').textContent = payload.sms
    ? '请输入短信收到的验证码'
    : '请输入受信任 Apple 设备上收到的 6 位验证码';
  const smsBtn = el('twoFactorSmsBtn');
  if (payload.sms) {
    smsBtn.textContent = '改用设备弹窗码';
    smsBtn.classList.remove('hidden');
  } else if (state.twoFactorNumbers.length > 0) {
    smsBtn.textContent = '改用短信验证码';
    smsBtn.classList.remove('hidden');
  } else {
    smsBtn.classList.add('hidden');
  }
  el('twoFactorResendBtn').classList.toggle('hidden', Boolean(payload.unknown));
  if (payload.lastError) {
    el('twoFactorError').textContent = payload.lastError;
    el('twoFactorError').classList.remove('hidden');
  }
  el('twoFactorModal').classList.remove('hidden');
  el('twoFactorInput').focus();
});

void listen('desktop-max-certs-required', (certs) => {
  el('maxCertsError').classList.add('hidden');
  const list = el('maxCertsList');
  list.innerHTML = '';
  for (const cert of Array.isArray(certs) ? certs : []) {
    const label = document.createElement('label');
    label.className = 'cert-item';
    const input = document.createElement('input');
    input.type = 'checkbox';
    input.value = cert.serialNumber;
    const span = document.createElement('span');
    span.textContent = `${cert.name} · ${cert.machineName}`;
    span.title = span.textContent;
    label.appendChild(input);
    label.appendChild(span);
    list.appendChild(label);
  }
  el('maxCertsModal').classList.remove('hidden');
});

function closeUpdateModal() {
  if (state.installerUpdateForce) return;
  el('updateModal').classList.add('hidden');
}

async function checkInstallerUpdate() {
  try {
    const info = await invoke('check_installer_update');
    if (info?.version && info?.downloadUrl) {
      state.installerUpdateUrl = info.downloadUrl;
      state.installerUpdateForce = Boolean(info.force);
      el('updateVersionDesc').textContent = `当前安装器 v${info.currentVersion}，最新版本 v${info.version}`;
      const notesEl = el('updateNotes');
      if (info.notes) {
        notesEl.textContent = info.notes;
        notesEl.classList.remove('hidden');
      } else {
        notesEl.classList.add('hidden');
      }
      el('updateCloseBtn').classList.toggle('hidden', state.installerUpdateForce);
      el('updateLaterBtn').classList.toggle('hidden', state.installerUpdateForce);
      el('updateModal').classList.remove('hidden');
    }
  } catch {
    // 静默忽略更新检查失败
  }
}

el('updateCloseBtn').addEventListener('click', closeUpdateModal);
el('updateLaterBtn').addEventListener('click', closeUpdateModal);
el('updateNowBtn').addEventListener('click', () => {
  if (state.installerUpdateUrl) {
    void invoke('open_external', { url: state.installerUpdateUrl });
  }
});

render();
void loadMeta();
void checkInstallerUpdate();
