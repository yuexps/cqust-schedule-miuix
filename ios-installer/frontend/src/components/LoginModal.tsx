import type { ChangeEvent } from 'react';
import { Button } from './ui/Button';
import { Field } from './ui/Field';

interface LoginModalProps {
  open: boolean;
  onClose: () => void;
  appleId: string;
  password: string;
  busyLoginSign: boolean;
  canSubmit: boolean;
  error?: string | null;
  onAppleIdChange: (value: string) => void;
  onAppleIdBlur: () => void;
  onPasswordChange: (value: string) => void;
  onSubmit: () => void;
}

export function LoginModal({
  open,
  onClose,
  appleId,
  password,
  busyLoginSign,
  canSubmit,
  error,
  onAppleIdChange,
  onAppleIdBlur,
  onPasswordChange,
  onSubmit,
}: LoginModalProps) {
  if (!open) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-start justify-center overflow-y-auto bg-black/34 backdrop-blur-[10px] p-4 pt-[10vh]">
      <div className="w-full max-w-[440px] rounded-[24px] bg-elevated p-6 shadow-[0_24px_64px_-20px_rgba(0,0,0,0.28),0_4px_16px_rgba(0,0,0,0.08)] anim-in">
        <div className="mb-5 flex items-center justify-between">
          <h2 className="text-[18px] font-semibold tracking-tight text-ink">添加 Apple ID</h2>
          <button
            type="button"
            onClick={onClose}
            disabled={busyLoginSign}
            className="flex h-7 w-7 items-center justify-center rounded-full text-muted transition-colors hover:bg-surface hover:text-ink disabled:opacity-40"
          >
            <svg
              className="h-4 w-4"
              viewBox="0 0 16 16"
              fill="none"
              stroke="currentColor"
              strokeWidth="1.5"
              strokeLinecap="round"
            >
              <path d="M4 4l8 8M12 4l-8 8" />
            </svg>
          </button>
        </div>

        <div className="space-y-4">
          <Field
            label="Apple ID"
            type="email"
            autoComplete="username"
            placeholder="you@icloud.com"
            value={appleId}
            onChange={(e: ChangeEvent<HTMLInputElement>) => onAppleIdChange(e.target.value)}
            onBlur={onAppleIdBlur}
          />
          <Field
            label="密码"
            type="password"
            autoComplete="current-password"
            placeholder="Apple ID 密码"
            value={password}
            onChange={(e: ChangeEvent<HTMLInputElement>) => onPasswordChange(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Enter' && canSubmit && !busyLoginSign) {
                e.preventDefault();
                onSubmit();
              }
            }}
          />
        </div>

        <div className="mt-4 space-y-1">
          <p className="text-[11.5px] text-muted">
            凭证仅保存在当前浏览器本地，并通过加密隧道直接发送给 Apple 服务器进行签名。
          </p>
          <p className="text-[11.5px] text-danger underline underline-offset-2 decoration-danger/40">
            请确认地址栏为 sign.cqust.msfxp.top，切勿在非官方页面输入密码。
          </p>
        </div>

        <div className="mt-5 flex flex-col gap-3">
          {error && (
            <p className="break-words rounded-[14px] bg-danger-soft px-3.5 py-2.5 text-[12.5px] leading-relaxed text-danger [overflow-wrap:anywhere]">
              {error}
            </p>
          )}
          <div className="flex justify-end">
            <Button
              variant="accent"
              busy={busyLoginSign}
              busyLabel="登录中…"
              disabled={!canSubmit}
              onClick={onSubmit}
              className="min-w-[120px]"
            >
              登录
            </Button>
          </div>
        </div>
      </div>
    </div>
  );
}
