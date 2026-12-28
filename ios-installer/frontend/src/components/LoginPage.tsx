import { Button } from './ui/Button';
import { SavedAccountsList } from './SavedAccountsList';
import type { StoredAccountSummary } from '../lib/account-session';

interface LoginPageProps {
  loggedIn: boolean;
  savedAccounts: StoredAccountSummary[];
  activeAccountKey: string | null;
  cachedAccountKeys: Set<string>;
  onSwitchAccount: (summary: StoredAccountSummary) => void;
  onDeleteAccount: (summary: StoredAccountSummary) => void;
  onAddAccount: () => void;
  onGoToSignPage: () => void;
}

export function LoginPage({
  loggedIn,
  savedAccounts,
  activeAccountKey,
  cachedAccountKeys,
  onSwitchAccount,
  onDeleteAccount,
  onAddAccount,
  onGoToSignPage,
}: LoginPageProps) {
  return (
    <section className="space-y-6 anim-in">
      <div className="flex items-start justify-between gap-4">
        <div>
          <h1 className="text-[clamp(1.75rem,3.5vw,2.1rem)] font-semibold tracking-tight text-ink">Apple ID 账号</h1>
          <p className="mt-1 text-[14px] text-muted">添加免费 Apple ID 用于签名安装重科课表纯净自签版。</p>
        </div>
        <Button variant="primary" onClick={onAddAccount} className="shrink-0">
          添加账号
        </Button>
      </div>

      <SavedAccountsList
        accounts={savedAccounts}
        activeKey={activeAccountKey}
        cachedKeys={cachedAccountKeys}
        onSwitch={onSwitchAccount}
        onDelete={onDeleteAccount}
      />

      {loggedIn && (
        <div className="flex justify-end">
          <Button variant="ghost" onClick={onGoToSignPage}>
            前往签名安装 →
          </Button>
        </div>
      )}
    </section>
  );
}
