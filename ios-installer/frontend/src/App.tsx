import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import type { DirectUsbMuxClient } from 'webmuxd';
import type { AnisetteData } from './anisette-service';
import type { AppleDeveloperContext, TwoFactorContext } from './apple-signing';

import { Header } from './components/Header';
import { InstallerPage } from './components/InstallerPage';
import { LoginModal } from './components/LoginModal';
import { TrustModal, type TrustModalState } from './components/TrustModal';
import { TwoFactorModal } from './components/TwoFactorModal';
import { ProgressCard, type TaskPhase } from './components/ProgressCard';
import type { IpaLoadState } from './components/CqustIpaCard';

import { ensureClientSelected, isPairingDialogPendingError, pairDeviceFlow, type PairedDeviceInfo } from './flows/pair';
import { checkAnisetteProvisioned, ensureAnisetteData, loginAccount } from './flows/login';
import { signIpaFlow } from './flows/sign';
import { installFlow } from './flows/install';

import {
  APPLE_ACCOUNT_LIST_STORAGE_KEY,
  APPLE_ACCOUNT_SUMMARY_STORAGE_KEY,
  APPLE_ID_STORAGE_KEY,
  SELECTED_DEVICE_UDID_STORAGE_KEY,
  loadText,
  saveText,
  writeJson,
} from './lib/storage';
import { accountKey, buildPreparedSourceKey, formatError } from './lib/ids';
import { listKnownDeviceUdids } from './lib/pair-record';
import {
  loadStoredAccountList,
  loadStoredAccountSummary,
  persistAccountSession,
  persistAccountSummary,
  removeStoredAccountSession,
  restorePersistedAccountContexts,
  setStoredAccountSummary,
  type StoredAccountSummary,
} from './lib/account-session';
import { parseProgressFromLog } from './lib/log-parser';
import { useLog } from './lib/use-log';
import {
  downloadLatestPureIpa,
  fetchLatestPureIpa,
  hasCachedPureIpa,
  type IpaSource,
  type LatestPureIpaMeta,
} from './lib/cqust-ipa';

const TRUST_MODAL_CLOSED: TrustModalState = 'closed';

type BusyState = {
  pair: boolean;
  loginSign: boolean;
  sign: boolean;
  install: boolean;
};

type PairFlowResult =
  | { kind: 'paired'; info: PairedDeviceInfo }
  | { kind: 'pending' }
  | { kind: 'failed' };

const idleBusy: BusyState = { pair: false, loginSign: false, sign: false, install: false };

export function App() {
  const { lines: logLines, addLog: rawAddLog } = useLog();

  // Form (for login modal)
  const [appleId, setAppleId] = useState<string>(() => loadText(APPLE_ID_STORAGE_KEY) ?? '');
  const [password, setPassword] = useState<string>('');

  // Auth / session
  const [loginContext, setLoginContext] = useState<AppleDeveloperContext | null>(null);
  const [savedAccounts, setSavedAccounts] = useState<StoredAccountSummary[]>(() => loadStoredAccountList());
  const accountContextMapRef = useRef<Map<string, AppleDeveloperContext>>(new Map());
  const [accountCacheVersion, setAccountCacheVersion] = useState(0);

  // Login modal
  const [loginModalOpen, setLoginModalOpen] = useState(false);
  const [loginError, setLoginError] = useState<string | null>(null);

  // Device
  const [pairedDeviceInfo, setPairedDeviceInfo] = useState<PairedDeviceInfo | null>(null);
  const [pairError, setPairError] = useState<string | null>(null);
  const [selectedTargetUdid, setSelectedTargetUdid] = useState<string>(
    () => loadText(SELECTED_DEVICE_UDID_STORAGE_KEY) ?? '',
  );
  const [pairRecordsVersion, setPairRecordsVersion] = useState<number>(0);
  const directClientRef = useRef<DirectUsbMuxClient | null>(null);

  // File + signing（仅获取元信息，按需下载 + 浏览器本地缓存）
  const [selectedIpaFile, setSelectedIpaFile] = useState<File | null>(null);
  const [prepared, setPrepared] = useState<{ file: File; sourceKey: string } | null>(null);
  const [ipaMeta, setIpaMeta] = useState<LatestPureIpaMeta | null>(null);
  const [ipaState, setIpaState] = useState<IpaLoadState>('idle');
  const [ipaCached, setIpaCached] = useState<boolean>(false);
  const [ipaProgress, setIpaProgress] = useState<number>(0);
  const [ipaError, setIpaError] = useState<string | null>(null);
  const [ipaSource, setIpaSource] = useState<IpaSource>('gitee');
  const [ipaActualSource, setIpaActualSource] = useState<IpaSource | 'cache' | null>(null);

  // Anisette
  const [anisetteData, setAnisetteData] = useState<AnisetteData | null>(null);
  const [anisetteProvisioned, setAnisetteProvisioned] = useState<boolean>(false);

  // Busy + progress
  const [busy, setBusy] = useState<BusyState>(idleBusy);
  const busyRef = useRef<BusyState>(idleBusy);
  busyRef.current = busy;
  const [taskModal, setTaskModal] = useState<{
    open: boolean;
    phase: TaskPhase;
    percent: number;
    status: string;
  }>({ open: false, phase: 'idle', percent: 0, status: '准备就绪' });
  const lastInstallPercentRef = useRef<number>(0);

  // Modals
  const [trustState, setTrustState] = useState<TrustModalState>(TRUST_MODAL_CLOSED);
  const [twoFactor, setTwoFactor] = useState<{
    open: boolean;
    ctx: TwoFactorContext | null;
    error: string | null;
  }>({ open: false, ctx: null, error: null });
  const twoFactorCancelledRef = useRef(false);

  // Derived
  const isWebUsbSupported = useMemo(() => {
    try {
      return typeof navigator !== 'undefined' && 'usb' in navigator;
    } catch {
      return false;
    }
  }, []);

  const isWindows = useMemo(() => {
    try {
      return typeof navigator !== 'undefined' && /Win/i.test(navigator.userAgent || '');
    } catch {
      return false;
    }
  }, []);

  const knownUdids = useMemo(
    () => listKnownDeviceUdids(pairedDeviceInfo?.udid ?? null),
    [pairRecordsVersion, pairedDeviceInfo],
  );

  void anisetteProvisioned;

  const activeAccountKey = loginContext ? accountKey(loginContext.appleId, loginContext.team.identifier) : null;
  const cachedAccountKeys = useMemo(() => new Set(accountContextMapRef.current.keys()), [accountCacheVersion]);
  const trustOpen = trustState !== TRUST_MODAL_CLOSED;

  // ---- log + progress plumbing ----
  const addLog = useCallback(
    (message: string) => {
      rawAddLog(message);
      const update = parseProgressFromLog(message, lastInstallPercentRef.current);
      if (!update) return;

      if (update.source === 'install') {
        lastInstallPercentRef.current = update.percent;
      }

      if (busyRef.current.sign && update.source === 'sign') {
        setTaskModal((prev) => ({
          ...prev,
          open: true,
          phase: 'signing',
          percent: update.percent,
          status: update.status,
        }));
      } else if (busyRef.current.install && update.source === 'install') {
        setTaskModal((prev) => ({
          ...prev,
          open: true,
          phase: 'installing',
          percent: update.percent,
          status: update.status,
        }));
      }
    },
    [rawAddLog],
  );

  // ---- 仅获取最新版本元信息（绝不自动下载 IPA）----
  const loadMetaOnly = useCallback(async () => {
    setIpaState('meta-loading');
    setIpaError(null);
    try {
      addLog('ipa: checking latest release metadata...');
      const meta = await fetchLatestPureIpa();
      setIpaMeta(meta);
      const cached = await hasCachedPureIpa(meta);
      setIpaCached(cached);
      setIpaState('idle');
      addLog(`ipa: latest ${meta.tagName} (${meta.fileName})${cached ? ' [cached]' : ''}`);
    } catch (error) {
      const msg = formatError(error);
      setIpaError(msg);
      setIpaState('error');
      addLog(`ipa metadata check failed: ${msg}`);
    }
  }, [addLog]);

  // ---- on mount: restore account contexts + check metadata ----
  useEffect(() => {
    const restored = restorePersistedAccountContexts();
    accountContextMapRef.current = restored;
    setAccountCacheVersion((v) => v + 1);
    const summary = loadStoredAccountSummary();
    if (summary) {
      const active = restored.get(accountKey(summary.appleId, summary.teamId));
      if (active) {
        setLoginContext(active);
        setAppleId(active.appleId);
        addLog(`login: restored session ${active.appleId} / ${active.team.identifier}`);
      }
    }
    addLog('ready');
    void loadMetaOnly();
    void (async () => {
      try {
        const provisioned = await checkAnisetteProvisioned();
        setAnisetteProvisioned(provisioned);
      } catch (error) {
        addLog(`anisette status check failed: ${formatError(error)}`);
      }
    })();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // ---- body scroll lock on modal open ----
  useEffect(() => {
    const anyOpen = trustOpen || twoFactor.open || loginModalOpen || taskModal.open;
    document.body.classList.toggle('modal-open', anyOpen);
    return () => {
      document.body.classList.remove('modal-open');
    };
  }, [trustOpen, twoFactor.open, loginModalOpen, taskModal.open]);

  // ---- close WebUSB on unload ----
  useEffect(() => {
    const handler = () => {
      void directClientRef.current?.close();
    };
    window.addEventListener('beforeunload', handler);
    return () => window.removeEventListener('beforeunload', handler);
  }, []);

  // ---- persist appleId ----
  const handleAppleIdBlur = useCallback(() => {
    saveText(APPLE_ID_STORAGE_KEY, appleId.trim());
  }, [appleId]);

  const clearPrepared = useCallback(() => setPrepared(null), []);

  const handleSelectedUdidChange = useCallback(
    (value: string) => {
      setSelectedTargetUdid(value);
      saveText(SELECTED_DEVICE_UDID_STORAGE_KEY, value);
      clearPrepared();
      if (value) {
        addLog(`target udid selected: ${value}`);
      } else {
        addLog('target udid cleared');
      }
    },
    [addLog, clearPrepared],
  );

  useEffect(() => {
    if (selectedTargetUdid.length > 0 && !knownUdids.includes(selectedTargetUdid)) {
      setSelectedTargetUdid('');
      saveText(SELECTED_DEVICE_UDID_STORAGE_KEY, '');
    }
  }, [knownUdids, selectedTargetUdid]);

  const handleIpaSourceChange = useCallback((nextSource: IpaSource) => {
    setIpaSource(nextSource);
    setIpaError(null);
  }, []);

  // ---- 按需拉取最新纯净版 IPA（优先命中本地缓存）----
  const ensureIpaFile = useCallback(async (): Promise<File> => {
    let meta = ipaMeta;
    if (!meta) {
      meta = await fetchLatestPureIpa();
      setIpaMeta(meta);
    }

    if (selectedIpaFile && selectedIpaFile.name === meta.fileName) {
      return selectedIpaFile;
    }

    setIpaState('downloading');
    setIpaError(null);
    setIpaProgress(0);
    setTaskModal({
      open: true,
      phase: 'downloading',
      percent: 0,
      status: ipaCached ? '正在读取本地缓存…' : `正在通过 ${ipaSource === 'gitee' ? 'Gitee' : 'GitHub'} 下载…`,
    });

    try {
      const { file, source: usedSource } = await downloadLatestPureIpa(meta, ipaSource, (percent) => {
        setIpaProgress(percent);
        setTaskModal((prev) => ({
          ...prev,
          open: true,
          phase: 'downloading',
          percent,
          status: usedSourceHint(ipaCached, ipaSource),
        }));
      });
      setSelectedIpaFile(file);
      setIpaActualSource(usedSource);
      setIpaCached(true);
      setIpaProgress(100);
      setIpaState('ready');
      addLog(`ipa ready: ${file.name} (${usedSource})`);
      return file;
    } catch (error) {
      const msg = formatError(error);
      setIpaError(msg);
      setIpaState('error');
      throw error;
    }
  }, [addLog, ipaCached, ipaMeta, ipaSource, selectedIpaFile]);

  // ---- pair flow ----
  const runPairFlow = useCallback(
    async (options: { showSuccess: boolean; startLogMessage: string }): Promise<PairFlowResult> => {
      if (busyRef.current.pair) return { kind: 'failed' };
      setBusy((prev) => ({ ...prev, pair: true }));
      setPairError(null);
      setTrustState('pairing');
      addLog(options.startLogMessage);
      try {
        const info = await pairDeviceFlow({
          log: addLog,
          clientRef: directClientRef,
          onStateChange: () => {},
          onTrustPending: () => {
            setTrustState('pending');
            addLog('pair: waiting for trust confirmation on device');
          },
        });
        setPairedDeviceInfo(info);
        setSelectedTargetUdid(info.udid);
        saveText(SELECTED_DEVICE_UDID_STORAGE_KEY, info.udid);
        setPairRecordsVersion((v) => v + 1);
        setTrustState(options.showSuccess ? 'paired' : TRUST_MODAL_CLOSED);
        return { kind: 'paired', info };
      } catch (error) {
        if (isPairingDialogPendingError(error)) {
          return { kind: 'pending' };
        }
        const rawMsg = formatError(error);
        const msg =
          rawMsg.includes('selectConfiguration') || rawMsg.includes('Unable to set device configuration')
            ? '当前系统无法通过浏览器切换 iPhone USB 配置。请改用 Sideloadly / iloader 安装，或使用 macOS / Linux 电脑重试。'
            : rawMsg;
        setPairError(msg);
        setTrustState(TRUST_MODAL_CLOSED);
        addLog(`pair failed: ${rawMsg}`);
        return { kind: 'failed' };
      } finally {
        setBusy((prev) => ({ ...prev, pair: false }));
      }
    },
    [addLog],
  );

  const handlePair = useCallback(() => {
    void runPairFlow({
      showSuccess: true,
      startLogMessage: 'pair: please continue on your device',
    });
  }, [runPairFlow]);

  const handleTrustRetry = useCallback(() => {
    void runPairFlow({
      showSuccess: true,
      startLogMessage: 'pair: retrying after trust confirmation',
    });
  }, [runPairFlow]);

  // ---- login flow ----
  const handleLogin = useCallback(async () => {
    if (busyRef.current.loginSign) return;
    const trimmedAppleId = appleId.trim();
    if (!trimmedAppleId || !password) {
      addLog('login failed: please input email and password');
      return;
    }

    setBusy((prev) => ({ ...prev, loginSign: true }));
    twoFactorCancelledRef.current = false;
    setLoginError(null);
    let twoFactorOpened = false;
    let twoFactorErrorShown = false;
    try {
      saveText(APPLE_ID_STORAGE_KEY, trimmedAppleId);
      addLog('login: initializing anisette...');

      const { anisetteData: nextAnisette } = await ensureAnisetteData(null, addLog);
      setAnisetteData(nextAnisette);
      setAnisetteProvisioned(true);
      addLog('login: anisette ready, authenticating...');

      const context = await loginAccount({
        appleId: trimmedAppleId,
        password,
        anisetteData: nextAnisette,
        log: addLog,
        onTwoFactorRequired: (ctx) => {
          twoFactorOpened = true;
          setTwoFactor({ open: true, ctx, error: null });
          addLog('login: 2FA required, opening verification dialog');
        },
      });

      setTwoFactor({ open: false, ctx: null, error: null });
      setLoginError(null);
      addLog(`login: authenticated as ${context.appleId} / ${context.team.identifier}`);
      const key = accountKey(context.appleId, context.team.identifier);
      accountContextMapRef.current.set(key, context);
      setAccountCacheVersion((v) => v + 1);
      persistAccountSummary(context);
      persistAccountSession(context, nextAnisette);

      setSavedAccounts(loadStoredAccountList());
      setLoginContext(context);
      setPassword('');
      setLoginModalOpen(false);
      clearPrepared();
    } catch (error) {
      console.error('[login] caught error:', error);
      const msg = formatError(error);
      addLog(`login failed: ${msg}`);
      if (twoFactorOpened && !twoFactorCancelledRef.current) {
        setTwoFactor((prev) => ({ ...prev, error: msg }));
        twoFactorErrorShown = true;
      } else if (!twoFactorOpened) {
        setLoginError(msg);
      }
    } finally {
      if (!twoFactorErrorShown) {
        setTwoFactor({ open: false, ctx: null, error: null });
      }
      setBusy((prev) => ({ ...prev, loginSign: false }));
    }
  }, [addLog, appleId, clearPrepared, password]);

  const handleTwoFactorCancel = useCallback(() => {
    const ctx = twoFactor.ctx;
    twoFactorCancelledRef.current = true;
    setTwoFactor({ open: false, ctx: null, error: null });
    if (ctx) {
      addLog('login: 2FA canceled');
      ctx.submitDeviceCode('__CANCELLED__');
    }
  }, [addLog, twoFactor.ctx]);

  const handleTwoFactorRetry = useCallback(() => {
    setTwoFactor({ open: false, ctx: null, error: null });
    void handleLogin();
  }, [handleLogin]);

  // ---- sign helper (供「仅签名」和「签名并安装」复用) ----
  const performSign = useCallback(
    async (ipaFile: File, targetUdid: string): Promise<File> => {
      if (!loginContext) {
        throw new Error('请先登录 Apple ID');
      }
      setTaskModal({ open: true, phase: 'signing', percent: 10, status: '正在准备签名证书…' });
      const { anisetteData: nextAnisette } = await ensureAnisetteData(anisetteData, addLog);
      setAnisetteData(nextAnisette);
      setAnisetteProvisioned(true);

      const result = await signIpaFlow({
        ipaFile,
        context: loginContext,
        anisetteData: nextAnisette,
        deviceUdid: targetUdid,
        deviceName: pairedDeviceInfo?.udid === targetUdid ? pairedDeviceInfo.name ?? undefined : undefined,
        log: addLog,
      });

      const key = accountKey(result.context.appleId, result.context.team.identifier);
      accountContextMapRef.current.set(key, result.context);
      persistAccountSummary(result.context);
      persistAccountSession(result.context, nextAnisette);
      setSavedAccounts(loadStoredAccountList());
      setLoginContext(result.context);
      setPrepared({
        file: result.signedFile,
        sourceKey: buildPreparedSourceKey(ipaFile, targetUdid),
      });
      return result.signedFile;
    },
    [addLog, anisetteData, loginContext, pairedDeviceInfo],
  );

  // ---- 仅签名 ----
  const handleSign = useCallback(async () => {
    if (busyRef.current.sign || busyRef.current.install) return;
    if (!loginContext) {
      setLoginModalOpen(true);
      return;
    }
    const targetUdid = selectedTargetUdid.trim();
    if (!targetUdid) return;

    setBusy((prev) => ({ ...prev, sign: true }));
    lastInstallPercentRef.current = 0;

    try {
      const ipaFile = await ensureIpaFile();
      await performSign(ipaFile, targetUdid);
      setTaskModal({
        open: true,
        phase: 'done',
        percent: 100,
        status: '签名完成，现在可以导出已签名 IPA 或安装到设备。',
      });
    } catch (error) {
      const msg = formatError(error);
      addLog(`sign failed: ${msg}`);
      setTaskModal({ open: true, phase: 'failed', percent: 0, status: msg });
    } finally {
      setBusy((prev) => ({ ...prev, sign: false }));
    }
  }, [addLog, ensureIpaFile, loginContext, performSign, selectedTargetUdid]);

  // ---- 导出已签名 IPA ----
  const handleDownloadSignedIpa = useCallback(() => {
    if (!prepared?.file) return;
    const url = URL.createObjectURL(prepared.file);
    const link = document.createElement('a');
    link.href = url;
    link.download = prepared.file.name;
    document.body.appendChild(link);
    link.click();
    link.remove();
    URL.revokeObjectURL(url);
  }, [prepared]);

  // ---- 签名并安装（若已签名则直接跳过下载和签名，直接安装）----
  const handleInstall = useCallback(async () => {
    if (busyRef.current.install || busyRef.current.sign) return;
    const targetUdid = selectedTargetUdid.trim();
    if (!targetUdid) return;

    setBusy((prev) => ({ ...prev, install: true }));
    lastInstallPercentRef.current = 0;

    try {
      let signedFile: File | null = null;
      if (prepared && selectedIpaFile && prepared.sourceKey === buildPreparedSourceKey(selectedIpaFile, targetUdid)) {
        signedFile = prepared.file;
      } else {
        if (!loginContext) {
          setBusy((prev) => ({ ...prev, install: false }));
          setLoginModalOpen(true);
          return;
        }
        const ipaFile = await ensureIpaFile();
        signedFile = await performSign(ipaFile, targetUdid);
      }

      setTaskModal({ open: true, phase: 'installing', percent: 5, status: '正在连接设备并准备安装…' });
      const client = await ensureClientSelected({
        log: addLog,
        clientRef: directClientRef,
        onStateChange: () => {},
        onTrustPending: () => setTrustState('pending'),
      });
      let currentDeviceUdid = pairedDeviceInfo?.udid ?? null;
      if (!client.isSessionStarted) {
        const pairResult = await runPairFlow({
          showSuccess: false,
          startLogMessage: 'install: device trust required, continue on your device',
        });
        if (pairResult.kind === 'pending') {
          addLog('install paused: finish trusting the device, then install again');
          setTaskModal({ open: false, phase: 'idle', percent: 0, status: '等待设备信任' });
          return;
        }
        if (pairResult.kind === 'failed') {
          setTaskModal({ open: true, phase: 'failed', percent: 0, status: '设备配对失败，请重试。' });
          return;
        }
        currentDeviceUdid = pairResult.info.udid;
      }
      if (currentDeviceUdid !== targetUdid) {
        throw new Error('当前连接的设备 UDID 与已签名目标设备不一致，请重新签名。');
      }

      await installFlow({ client, signedFile, log: addLog });
      setTaskModal({
        open: true,
        phase: 'done',
        percent: 100,
        status: '安装完成！请前往手机「设置 → 通用 → VPN 与设备管理」信任证书。',
      });
    } catch (error) {
      const msg = formatError(error);
      addLog(`install failed: ${msg}`);
      setTaskModal({ open: true, phase: 'failed', percent: 0, status: msg });
    } finally {
      setBusy((prev) => ({ ...prev, install: false }));
    }
  }, [
    addLog,
    ensureIpaFile,
    loginContext,
    pairedDeviceInfo,
    performSign,
    prepared,
    runPairFlow,
    selectedIpaFile,
    selectedTargetUdid,
  ]);

  // ---- switch account ----
  const handleSwitchAccount = useCallback(
    (summary: StoredAccountSummary) => {
      const key = accountKey(summary.appleId, summary.teamId);
      const cached = accountContextMapRef.current.get(key);

      setAppleId(summary.appleId);
      saveText(APPLE_ID_STORAGE_KEY, summary.appleId);
      setStoredAccountSummary(summary);
      setSavedAccounts(loadStoredAccountList());
      clearPrepared();

      if (cached) {
        setLoginContext(cached);
        addLog(`account switched: ${summary.appleId} / ${summary.teamId}`);
        return;
      }

      setLoginContext(null);
      setLoginModalOpen(true);
      addLog(`account selected: ${summary.appleId} / ${summary.teamId}, please sign in again`);
    },
    [addLog, clearPrepared],
  );

  // ---- delete account ----
  const handleDeleteAccount = useCallback(
    (summary: StoredAccountSummary) => {
      const key = accountKey(summary.appleId, summary.teamId);

      removeStoredAccountSession(summary.appleId, summary.teamId);
      accountContextMapRef.current.delete(key);
      setAccountCacheVersion((v) => v + 1);

      const list = loadStoredAccountList().filter(
        (item) => !(item.appleId === summary.appleId && item.teamId === summary.teamId),
      );
      writeJson(APPLE_ACCOUNT_LIST_STORAGE_KEY, list);

      const activeSummary = loadStoredAccountSummary();
      if (activeSummary && activeSummary.appleId === summary.appleId && activeSummary.teamId === summary.teamId) {
        if (list.length > 0) {
          setStoredAccountSummary(list[0]);
        } else {
          writeJson(APPLE_ACCOUNT_SUMMARY_STORAGE_KEY, null);
        }
      }

      if (activeAccountKey === key) {
        setLoginContext(null);
      }

      setSavedAccounts(list);
      clearPrepared();
      addLog(`account removed: ${summary.appleId} / ${summary.teamId}`);
    },
    [activeAccountKey, addLog, clearPrepared],
  );

  const handleDismissTaskModal = useCallback(() => {
    setTaskModal((prev) => ({ ...prev, open: false, phase: 'idle' }));
  }, []);

  // ---- derived disabled flags ----
  const taskBusy = busy.sign || busy.install;
  const loginCanSubmit = !busy.loginSign && !twoFactor.open && appleId.trim().length > 0 && password.length > 0;

  const currentSourceKey =
    selectedIpaFile && selectedTargetUdid ? buildPreparedSourceKey(selectedIpaFile, selectedTargetUdid) : null;
  const hasValidSignedPackage = Boolean(prepared && currentSourceKey && prepared.sourceKey === currentSourceKey);

  const pairDisabled = busy.pair || busy.sign || busy.install || !isWebUsbSupported;
  const signDisabled =
    busy.pair ||
    busy.loginSign ||
    busy.sign ||
    busy.install ||
    !loginContext ||
    selectedTargetUdid.length === 0;
  const installDisabled =
    busy.pair ||
    busy.loginSign ||
    busy.sign ||
    busy.install ||
    !isWebUsbSupported ||
    !pairedDeviceInfo ||
    pairedDeviceInfo.udid !== selectedTargetUdid ||
    !hasValidSignedPackage;

  return (
    <main className="min-h-screen bg-bg">
      <Header />

      <section className="mx-auto max-w-[680px] px-5 py-7 sm:px-6 sm:py-9">
        <InstallerPage
          ipaMeta={ipaMeta}
          ipaState={ipaState}
          ipaCached={ipaCached}
          ipaProgress={ipaProgress}
          ipaError={ipaError}
          ipaSource={ipaSource}
          ipaActualSource={ipaActualSource}
          onIpaSourceChange={handleIpaSourceChange}
          onRetryMeta={loadMetaOnly}
          isWebUsbSupported={isWebUsbSupported}
          isWindows={isWindows}
          knownUdids={knownUdids}
          connectedUdid={pairedDeviceInfo?.udid ?? null}
          connectedDeviceName={pairedDeviceInfo?.name ?? null}
          pairError={pairError}
          selectedUdid={selectedTargetUdid}
          onSelectedUdidChange={handleSelectedUdidChange}
          onPair={handlePair}
          pairBusy={busy.pair}
          pairDisabled={pairDisabled}
          loggedIn={Boolean(loginContext)}
          savedAccounts={savedAccounts}
          activeAccountKey={activeAccountKey}
          cachedAccountKeys={cachedAccountKeys}
          onSwitchAccount={handleSwitchAccount}
          onDeleteAccount={handleDeleteAccount}
          onAddAccount={() => {
            setPassword('');
            setLoginModalOpen(true);
          }}
          hasValidSignedPackage={hasValidSignedPackage}
          signedFileName={prepared?.file.name ?? null}
          onDownloadSignedIpa={handleDownloadSignedIpa}
          onSign={handleSign}
          signBusy={busy.sign}
          signDisabled={signDisabled}
          onInstall={handleInstall}
          installBusy={busy.install}
          installDisabled={installDisabled}
        />
      </section>

      <LoginModal
        open={loginModalOpen}
        onClose={() => {
          setLoginModalOpen(false);
          setLoginError(null);
        }}
        appleId={appleId}
        password={password}
        busyLoginSign={busy.loginSign}
        canSubmit={loginCanSubmit}
        error={loginError}
        onAppleIdChange={(v) => {
          setAppleId(v);
          setLoginError(null);
        }}
        onAppleIdBlur={handleAppleIdBlur}
        onPasswordChange={(v) => {
          setPassword(v);
          setLoginError(null);
        }}
        onSubmit={handleLogin}
      />

      <ProgressCard
        open={taskModal.open}
        phase={taskModal.phase}
        percent={taskModal.percent}
        status={taskModal.status}
        busy={taskBusy}
        logLines={logLines}
        onDismiss={handleDismissTaskModal}
      />

      <TrustModal state={trustState} onClose={() => setTrustState(TRUST_MODAL_CLOSED)} onRetry={handleTrustRetry} />
      <TwoFactorModal
        open={twoFactor.open}
        ctx={twoFactor.ctx}
        onCancel={handleTwoFactorCancel}
        serverError={twoFactor.error}
        onRetry={handleTwoFactorRetry}
      />
    </main>
  );
}

function usedSourceHint(isCached: boolean, source: IpaSource): string {
  if (isCached) return '正在读取本地缓存…';
  return `正在通过 ${source === 'gitee' ? 'Gitee' : 'GitHub'} 下载…`;
}
