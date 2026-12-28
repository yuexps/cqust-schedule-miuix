import { Button } from './ui/Button';
import { Modal } from './ui/Modal';

export type TrustModalState = 'closed' | 'pairing' | 'pending' | 'paired';

interface TrustModalProps {
  state: TrustModalState;
  onClose: () => void;
  onRetry: () => void;
}

export function TrustModal({ state, onClose, onRetry }: TrustModalProps) {
  if (state === 'closed') return null;

  return (
    <Modal
      open
      onClose={onClose}
      labelledBy="trust-title"
      closeOnBackdrop={false}
      closeOnEscape={state !== 'pairing'}
    >
      <div className="flex flex-col items-center text-center">
        <div className="mb-4 flex h-14 w-14 items-center justify-center rounded-full bg-surface" aria-hidden="true">
          <svg
            className="h-7 w-7 text-ink"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            strokeWidth="1.5"
            strokeLinecap="round"
            strokeLinejoin="round"
          >
            <rect x="6" y="2.5" width="12" height="19" rx="2.5" />
            <path d="M11 18.5h2" />
            <path d="M9 7.5l2.2 2.2L15 5.9" />
          </svg>
        </div>

        {state === 'pairing' ? (
          <>
            <h2 id="trust-title" className="text-[16px] font-semibold tracking-tight text-ink">
              请在手机上继续操作
            </h2>
            <p className="mt-2 text-[13px] leading-[1.6] text-muted">
              若弹出提示，请解锁你的 iPhone 并点击 <strong className="font-semibold text-ink">信任</strong>，按提示输入锁屏密码。
            </p>
            <p className="mt-1.5 text-[12px] leading-[1.5] text-subtle">
              iOS 16 及以上需开启「开发者模式」：设置 → 隐私与安全性 → 开发者模式。
            </p>
            <div className="mt-5 flex items-center gap-2 text-[12.5px] text-muted">
              <span className="spinner" aria-hidden="true" />
              <span>等待设备响应…</span>
            </div>
          </>
        ) : state === 'pending' ? (
          <>
            <h2 id="trust-title" className="text-[16px] font-semibold tracking-tight text-ink">
              请先信任此电脑
            </h2>
            <p className="mt-2 text-[13px] leading-[1.6] text-muted">
              在 iPhone 弹窗中点击 <strong className="font-semibold text-ink">信任</strong> 并输入密码，然后回到这里继续配对。
            </p>
            <div className="mt-5 grid w-full gap-2 sm:grid-cols-2">
              <Button variant="ghost" onClick={onClose} className="w-full">
                关闭
              </Button>
              <Button variant="accent" onClick={onRetry} className="w-full">
                我已信任此电脑
              </Button>
            </div>
          </>
        ) : (
          <>
            <h2 id="trust-title" className="text-[16px] font-semibold tracking-tight text-ink">
              设备已连接
            </h2>
            <p className="mt-2 text-[13px] leading-[1.6] text-muted">已完成配对，可以继续登录并签名安装。</p>
            <Button variant="accent" onClick={onClose} className="mt-5 w-full">
              继续
            </Button>
          </>
        )}
      </div>
    </Modal>
  );
}
