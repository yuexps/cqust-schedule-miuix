import { useState } from 'react';
import { Button } from './ui/Button';
import { CqustIpaCard, type IpaLoadState } from './CqustIpaCard';
import { SavedAccountsList } from './SavedAccountsList';
import type { StoredAccountSummary } from '../lib/account-session';
import type { IpaSource, LatestPureIpaMeta } from '../lib/cqust-ipa';

interface InstallerPageProps {
  ipaMeta: LatestPureIpaMeta | null;
  ipaState: IpaLoadState;
  ipaCached: boolean;
  ipaProgress: number;
  ipaError: string | null;
  ipaSource: IpaSource;
  ipaActualSource: IpaSource | 'cache' | null;
  onIpaSourceChange: (source: IpaSource) => void;
  onRetryMeta: () => void;

  isWebUsbSupported: boolean;
  isWindows: boolean;

  knownUdids: string[];
  connectedUdid: string | null;
  connectedDeviceName: string | null;
  pairError: string | null;
  selectedUdid: string;
  onSelectedUdidChange: (value: string) => void;
  onPair: () => void;
  pairBusy: boolean;
  pairDisabled: boolean;

  loggedIn: boolean;
  savedAccounts: StoredAccountSummary[];
  activeAccountKey: string | null;
  cachedAccountKeys: Set<string>;
  onSwitchAccount: (summary: StoredAccountSummary) => void;
  onDeleteAccount: (summary: StoredAccountSummary) => void;
  onAddAccount: () => void;

  hasValidSignedPackage: boolean;
  signedFileName: string | null;
  onDownloadSignedIpa: () => void;

  onSign: () => void;
  signBusy: boolean;
  signDisabled: boolean;

  onInstall: () => void;
  installBusy: boolean;
  installDisabled: boolean;
}

function StepBadge({ index, done, active }: { index: number; done: boolean; active?: boolean }) {
  if (done) {
    return (
      <span className="inline-flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-[var(--color-success-soft)] text-[var(--color-success)]">
        <svg
          className="h-3.5 w-3.5"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="2.8"
          strokeLinecap="round"
          strokeLinejoin="round"
        >
          <path d="M5 13l4 4L19 7" />
        </svg>
      </span>
    );
  }
  return (
    <span
      className={
        active
          ? 'inline-flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-accent text-[13px] font-semibold text-white'
          : 'inline-flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-surface text-[13px] font-semibold text-muted'
      }
    >
      {index}
    </span>
  );
}

export function InstallerPage({
  ipaMeta,
  ipaState,
  ipaCached,
  ipaProgress,
  ipaError,
  ipaSource,
  ipaActualSource,
  onIpaSourceChange,
  onRetryMeta,
  isWebUsbSupported,
  isWindows,
  knownUdids,
  connectedUdid,
  connectedDeviceName,
  pairError,
  selectedUdid,
  onSelectedUdidChange,
  onPair,
  pairBusy,
  pairDisabled,
  loggedIn,
  savedAccounts,
  activeAccountKey,
  cachedAccountKeys,
  onSwitchAccount,
  onDeleteAccount,
  onAddAccount,
  hasValidSignedPackage,
  signedFileName,
  onDownloadSignedIpa,
  onSign,
  signBusy,
  signDisabled,
  onInstall,
  installBusy,
  installDisabled,
}: InstallerPageProps) {
  const [showAccounts, setShowAccounts] = useState(false);

  const step1Done = Boolean(selectedUdid);
  const step2Done = loggedIn;
  const step3Done = hasValidSignedPackage;
  const activeStep = !step1Done ? 1 : !step2Done ? 2 : !step3Done ? 3 : 4;
  const activeAccount = savedAccounts.find(
    (a) => `${a.appleId.trim().toLowerCase()}::${a.teamId.trim().toUpperCase()}` === activeAccountKey,
  );

  return (
    <div className="space-y-5 anim-in">
      {!isWebUsbSupported && (
        <div className="rounded-[18px] bg-danger-soft px-4 py-3.5 text-[13px] leading-relaxed text-danger">
          当前浏览器不支持连接 iPhone。请使用<strong>macOS / Linux 电脑版 Chrome 或 Edge</strong>打开，或{' '}
          <a
            href="https://cqust.msfxp.top/#/ios-guide"
            target="_blank"
            rel="noopener noreferrer"
            className="font-semibold underline underline-offset-2"
          >
            查看 Sideloadly / iloader 安装教程
          </a>
          。
        </div>
      )}

      {isWebUsbSupported && isWindows && (
        <div className="flex items-center justify-between gap-3 rounded-[18px] bg-[var(--color-accent-soft)] px-4 py-3 text-[13px] text-ink">
          <span className="min-w-0">
            <strong>Windows</strong> 暂不支持网页直连，建议改用桌面工具安装。
          </span>
          <a
            href="https://cqust.msfxp.top/#/ios-guide"
            target="_blank"
            rel="noopener noreferrer"
            className="inline-flex h-8 shrink-0 items-center rounded-full bg-accent px-3.5 text-[12.5px] font-medium text-white no-underline transition-opacity hover:opacity-90"
          >
            查看教程
          </a>
        </div>
      )}

      {/* 应用卡片 */}
      <section>
        <CqustIpaCard
          meta={ipaMeta}
          state={ipaState}
          isCached={ipaCached}
          progress={ipaProgress}
          error={ipaError}
          source={ipaSource}
          actualSource={ipaActualSource}
          onSourceChange={onIpaSourceChange}
          onRetryMeta={onRetryMeta}
        />
      </section>

      {/* 安装步骤 */}
      <section>
        <h2 className="small-title">安装步骤</h2>
        <div className="card divide-y divide-border overflow-hidden">
          {/* 步骤 1：连接设备 */}
          <div className="px-5 py-4 sm:px-6 sm:py-[18px]">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="flex min-w-0 items-center gap-3.5">
                <StepBadge index={1} done={step1Done} active={activeStep === 1} />
                <div className="min-w-0">
                  <h3 className="text-[15px] font-semibold text-ink">连接 iPhone</h3>
                  <p className="mt-0.5 truncate text-[12.5px] text-muted">
                    {connectedUdid
                      ? `已连接 · ${connectedDeviceName ? `${connectedDeviceName} (${connectedUdid.slice(0, 8)}…)` : connectedUdid}`
                      : selectedUdid
                        ? `历史设备 · ${selectedUdid}`
                        : '数据线连接电脑后，在手机上点击「信任此电脑」'}
                  </p>
                </div>
              </div>
              <Button
                variant={activeStep === 1 ? 'accent' : 'ghost'}
                size="sm"
                busy={pairBusy}
                busyLabel="连接中…"
                disabled={pairDisabled}
                onClick={onPair}
              >
                {connectedUdid ? '重新连接' : '连接设备'}
              </Button>
            </div>

            {pairError && (
              <p className="mt-3 break-words rounded-[14px] bg-danger-soft px-3.5 py-2.5 text-[12.5px] leading-relaxed text-danger [overflow-wrap:anywhere]">
                连接失败：{pairError}
              </p>
            )}

            {knownUdids.length > 1 && (
              <div className="mt-3 pl-[42px]">
                <select
                  aria-label="选择已配对设备"
                  className="field-input field-select h-10 text-[13px]"
                  value={selectedUdid}
                  onChange={(e) => onSelectedUdidChange(e.target.value)}
                >
                  <option value="">请选择已配对设备</option>
                  {knownUdids.map((udid) => (
                    <option key={udid} value={udid}>
                      {udid}
                    </option>
                  ))}
                </select>
              </div>
            )}
          </div>

          {/* 步骤 2：登录 Apple ID */}
          <div className="px-5 py-4 sm:px-6 sm:py-[18px]">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="flex min-w-0 items-center gap-3.5">
                <StepBadge index={2} done={step2Done} active={activeStep === 2} />
                <div className="min-w-0">
                  <h3 className="text-[15px] font-semibold text-ink">登录 Apple ID</h3>
                  <p className="mt-0.5 truncate text-[12.5px] text-muted">
                    {activeAccount
                      ? `已登录 · ${activeAccount.appleId}`
                      : '使用免费 Apple ID，凭证仅本地加密直连 Apple'}
                  </p>
                </div>
              </div>
              <div className="flex items-center gap-2">
                {savedAccounts.length > 0 && (
                  <Button variant="ghost" size="sm" onClick={() => setShowAccounts((v) => !v)}>
                    {showAccounts ? '收起' : '切换'}
                  </Button>
                )}
                <Button variant={activeStep === 2 ? 'accent' : 'ghost'} size="sm" onClick={onAddAccount}>
                  {step2Done ? '添加账号' : '登录账号'}
                </Button>
              </div>
            </div>

            {showAccounts && savedAccounts.length > 0 && (
              <div className="mt-3.5 rounded-[16px] bg-bg p-2">
                <SavedAccountsList
                  accounts={savedAccounts}
                  activeKey={activeAccountKey}
                  cachedKeys={cachedAccountKeys}
                  onSwitch={(summary) => {
                    onSwitchAccount(summary);
                    setShowAccounts(false);
                  }}
                  onDelete={onDeleteAccount}
                />
              </div>
            )}
          </div>

          {/* 步骤 3：签名安装包 */}
          <div className="px-5 py-4 sm:px-6 sm:py-[18px]">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="flex min-w-0 items-center gap-3.5">
                <StepBadge index={3} done={step3Done} active={activeStep === 3} />
                <div className="min-w-0">
                  <h3 className="text-[15px] font-semibold text-ink">签名安装包</h3>
                  <p className="mt-0.5 truncate text-[12.5px] text-muted">
                    {step3Done
                      ? `已签名 · ${signedFileName || '已签名 IPA'}`
                      : '点击「开始签名」时下载安装包并使用 Apple ID 签名'}
                  </p>
                </div>
              </div>
              <div className="flex items-center gap-2">
                {step3Done && (
                  <Button variant="ghost" size="sm" onClick={onDownloadSignedIpa}>
                    导出 IPA
                  </Button>
                )}
                <Button
                  variant={activeStep === 3 ? 'accent' : 'ghost'}
                  size="sm"
                  busy={signBusy}
                  busyLabel="签名中…"
                  disabled={signDisabled}
                  onClick={onSign}
                >
                  {step3Done ? '重新签名' : '开始签名'}
                </Button>
              </div>
            </div>
          </div>

          {/* 步骤 4：安装到设备 */}
          <div className="px-5 py-4 sm:px-6 sm:py-[18px]">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="flex min-w-0 items-center gap-3.5">
                <StepBadge index={4} done={false} active={activeStep === 4} />
                <div className="min-w-0">
                  <h3 className="text-[15px] font-semibold text-ink">安装到设备</h3>
                  <p className="mt-0.5 truncate text-[12.5px] text-muted">
                    {step3Done
                      ? '将已签名的重科课表安装到已连接的 iPhone'
                      : '请先完成上方第 3 步签名'}
                  </p>
                </div>
              </div>
              <Button
                variant={activeStep === 4 ? 'accent' : 'ghost'}
                size="sm"
                busy={installBusy}
                busyLabel="安装中…"
                disabled={installDisabled}
                onClick={onInstall}
              >
                安装到设备
              </Button>
            </div>
          </div>
        </div>
      </section>

      {/* 常见问题提示 */}
      <section>
        <details className="card group px-5 py-4 sm:px-6">
          <summary className="flex cursor-pointer list-none items-center justify-between text-[14px] font-medium text-ink">
            <span>安装后需要做什么？</span>
            <svg
              className="h-4 w-4 text-subtle transition-transform duration-200 group-open:rotate-180"
              viewBox="0 0 16 16"
              fill="none"
              stroke="currentColor"
              strokeWidth="1.8"
              strokeLinecap="round"
              strokeLinejoin="round"
            >
              <path d="M4 6l4 4 4-4" />
            </svg>
          </summary>
          <ul className="mt-3.5 space-y-2.5 border-t border-border pt-3.5 pl-4 text-[12.5px] leading-relaxed text-muted list-disc">
            <li>
              <strong className="text-ink">信任证书</strong>：打开手机「设置 → 通用 → VPN 与设备管理」，找到你的 Apple ID 证书并点击信任。
            </li>
            <li>
              <strong className="text-ink">开发者模式（iOS 16+）</strong>：首次安装后前往「设置 → 隐私与安全性」底部开启「开发者模式」。
            </li>
            <li>
              <strong className="text-ink">7 天续签</strong>：免费证书有效期为 7 天，到期后回到本页重新覆盖安装即可，已同步课表不会丢失。
            </li>
          </ul>
        </details>
      </section>

      <footer className="pb-6 pt-1 text-center text-[12px] text-subtle">
        基于{' '}
        <a
          href="https://github.com/lbr77/SideImpactor"
          target="_blank"
          rel="noopener noreferrer"
          className="text-muted underline-offset-2 hover:underline"
        >
          SideImpactor
        </a>{' '}
        构建 · 仅供技术学习交流
      </footer>
    </div>
  );
}
