import { useEffect, useRef, useState } from 'react';
import { Modal } from './ui/Modal';
import { Button } from './ui/Button';
import type { TrustedPhoneNumber, TwoFactorContext } from '../apple-signing';

type Mode = 'device' | 'sms';

interface TwoFactorModalProps {
  open: boolean;
  ctx: TwoFactorContext | null;
  onCancel: () => void;
  /** Server-side error passed back from the login flow after a failed verify. */
  serverError?: string | null;
  /** Called when the user wants to retry the entire login after a server error. */
  onRetry?: () => void;
}

export function TwoFactorModal({ open, ctx, onCancel, serverError, onRetry }: TwoFactorModalProps) {
  const [mode, setMode] = useState<Mode>('device');
  const [selectedPhone, setSelectedPhone] = useState<TrustedPhoneNumber | null>(null);
  const [code, setCode] = useState('');
  const [localError, setLocalError] = useState<string | null>(null);
  const [smsSent, setSmsSent] = useState(false);
  const [smsBusy, setSmsBusy] = useState(false);
  const [verifyBusy, setVerifyBusy] = useState(false);
  const inputRef = useRef<HTMLInputElement>(null);

  const displayError = serverError || localError;
  const phones = ctx?.trustedPhoneNumbers ?? [];

  useEffect(() => {
    if (open) {
      setMode('device');
      setCode('');
      setLocalError(null);
      setSmsSent(false);
      setSmsBusy(false);
      setVerifyBusy(false);
      setSelectedPhone(phones.length > 0 ? phones[0] : null);
      const timer = window.setTimeout(() => {
        inputRef.current?.focus();
        inputRef.current?.select();
      }, 0);
      return () => window.clearTimeout(timer);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open]);

  useEffect(() => {
    if (open && (mode === 'device' || smsSent)) {
      const timer = window.setTimeout(() => inputRef.current?.focus(), 50);
      return () => window.clearTimeout(timer);
    }
  }, [mode, smsSent, open]);

  const switchToSms = () => {
    setMode('sms');
    setCode('');
    setLocalError(null);
    setSmsSent(false);
  };

  const switchToDevice = () => {
    setMode('device');
    setCode('');
    setLocalError(null);
  };

  const handleRequestSms = async () => {
    if (!ctx || !selectedPhone) return;
    setSmsBusy(true);
    setLocalError(null);
    try {
      await ctx.requestSms(selectedPhone.id);
      setSmsSent(true);
    } catch (err) {
      setLocalError(err instanceof Error ? err.message : '短信发送失败');
    } finally {
      setSmsBusy(false);
    }
  };

  const handleSubmit = async () => {
    const trimmed = code.trim();
    if (trimmed.length === 0) {
      setLocalError('请输入 6 位验证码。');
      return;
    }
    if (!ctx) return;

    setVerifyBusy(true);
    setLocalError(null);
    try {
      if (mode === 'device') {
        ctx.submitDeviceCode(trimmed);
      } else {
        if (!selectedPhone) return;
        await ctx.submitSmsCode(selectedPhone.id, trimmed);
      }
    } catch (err) {
      setLocalError(err instanceof Error ? err.message : '验证失败');
      setVerifyBusy(false);
    }
  };

  const handleKeyDown = (e: React.KeyboardEvent) => {
    if (e.key === 'Enter') {
      e.preventDefault();
      if (mode === 'sms' && !smsSent) {
        void handleRequestSms();
      } else {
        void handleSubmit();
      }
    }
  };

  return (
    <Modal open={open} onClose={onCancel} labelledBy="two-factor-title" closeOnBackdrop={false}>
      <h2 id="two-factor-title" className="text-[16px] font-semibold tracking-tight text-ink">
        双重认证
      </h2>

      {mode === 'device' ? (
        <>
          <p className="mt-1.5 text-[13px] leading-[1.55] text-muted">
            请输入受信任的 Apple 设备上收到的 6 位验证码。
          </p>

          <label htmlFor="two-factor-code" className="mt-5 mb-1.5 block text-[12.5px] font-medium text-muted">
            验证码
          </label>
          <input
            ref={inputRef}
            id="two-factor-code"
            type="text"
            inputMode="numeric"
            autoComplete="one-time-code"
            maxLength={8}
            placeholder="123456"
            className="field-input font-mono text-center text-[18px] tracking-[0.3em]"
            value={code}
            onChange={(e) => {
              setCode(e.target.value);
              setLocalError(null);
            }}
            onKeyDown={handleKeyDown}
          />
          <p className="mt-2 min-h-[18px] text-[12px] text-[var(--color-danger)]">{displayError ?? ''}</p>

          <div className="mt-4 grid grid-cols-2 gap-2">
            <Button variant="ghost" onClick={onCancel}>
              取消
            </Button>
            {serverError ? (
              <Button variant="accent" onClick={onRetry}>
                重新登录
              </Button>
            ) : (
              <Button
                variant="accent"
                busy={verifyBusy}
                busyLabel="验证中…"
                onClick={() => void handleSubmit()}
                disabled={verifyBusy}
              >
                验证
              </Button>
            )}
          </div>

          {phones.length > 0 && (
            <button
              type="button"
              onClick={switchToSms}
              className="mt-3 w-full text-center text-[12px] text-muted underline underline-offset-2 transition-colors hover:text-ink"
            >
              没有收到弹窗？改用短信验证码 →
            </button>
          )}
        </>
      ) : (
        <>
          <p className="mt-1.5 text-[13px] leading-[1.55] text-muted">
            {smsSent ? '请输入短信收到的验证码。' : '选择用于接收验证码的手机号。'}
          </p>

          {!smsSent && phones.length > 1 && (
            <div className="mt-4 space-y-1.5">
              {phones.map((phone) => (
                <button
                  key={phone.id}
                  type="button"
                  onClick={() => setSelectedPhone(phone)}
                  className={`w-full rounded-[14px] px-3.5 py-2.5 text-left text-[13px] transition-colors ${
                    selectedPhone?.id === phone.id
                      ? 'bg-[var(--color-accent-soft)] font-medium text-[var(--color-accent)]'
                      : 'bg-surface text-muted hover:text-ink'
                  }`}
                >
                  {phone.numberWithDialCode || phone.obfuscatedNumber}
                </button>
              ))}
            </div>
          )}

          {!smsSent && phones.length === 1 && (
            <p className="mt-3 rounded-[14px] bg-surface px-3.5 py-2.5 text-[13px] text-muted">
              {phones[0].numberWithDialCode || phones[0].obfuscatedNumber}
            </p>
          )}

          <p className="mt-2 min-h-[18px] text-[12px] text-[var(--color-danger)]">{localError ?? ''}</p>

          {!smsSent ? (
            <div className="mt-2 grid grid-cols-2 gap-2">
              <Button variant="ghost" onClick={switchToDevice}>
                返回
              </Button>
              <Button
                variant="accent"
                busy={smsBusy}
                busyLabel="发送中…"
                disabled={!selectedPhone || smsBusy}
                onClick={() => void handleRequestSms()}
              >
                发送短信
              </Button>
            </div>
          ) : (
            <>
              <label htmlFor="sms-code" className="mt-5 mb-1.5 block text-[12.5px] font-medium text-muted">
                短信验证码
              </label>
              <input
                ref={inputRef}
                id="sms-code"
                type="text"
                inputMode="numeric"
                autoComplete="one-time-code"
                maxLength={8}
                placeholder="123456"
                className="field-input font-mono text-center text-[18px] tracking-[0.3em]"
                value={code}
                onChange={(e) => {
                  setCode(e.target.value);
                  setLocalError(null);
                }}
                onKeyDown={handleKeyDown}
              />
              <p className="mt-2 min-h-[18px] text-[12px] text-[var(--color-danger)]">{displayError ?? ''}</p>
              <div className="mt-4 grid grid-cols-2 gap-2">
                <Button
                  variant="ghost"
                  onClick={() => {
                    setSmsSent(false);
                    setCode('');
                  }}
                >
                  重新发送
                </Button>
                {serverError ? (
                  <Button variant="accent" onClick={onRetry}>
                    重新登录
                  </Button>
                ) : (
                  <Button
                    variant="accent"
                    busy={verifyBusy}
                    busyLabel="验证中…"
                    onClick={() => void handleSubmit()}
                    disabled={verifyBusy}
                  >
                    验证
                  </Button>
                )}
              </div>
            </>
          )}
        </>
      )}
    </Modal>
  );
}
