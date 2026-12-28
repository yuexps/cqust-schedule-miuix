import { useEffect, useRef, useState } from 'react';

export type TaskPhase = 'idle' | 'downloading' | 'signing' | 'installing' | 'done' | 'failed';

interface ProgressCardProps {
  open: boolean;
  phase: TaskPhase;
  percent: number;
  status: string;
  busy: boolean;
  logLines: string[];
  onDismiss?: () => void;
}

const PHASE_LABEL: Record<TaskPhase, string> = {
  idle: '准备就绪',
  downloading: '正在下载安装包',
  signing: '正在签名安装包',
  installing: '正在安装到设备',
  done: '已完成',
  failed: '操作失败',
};

export function ProgressCard({ open, phase, percent, status, busy, logLines, onDismiss }: ProgressCardProps) {
  const clamped = Math.max(0, Math.min(100, percent));
  const done = !busy && phase === 'done';
  const failed = !busy && phase === 'failed';
  const [showLogs, setShowLogs] = useState(false);

  const logRef = useRef<HTMLPreElement>(null);

  useEffect(() => {
    if (failed) setShowLogs(true);
  }, [failed]);

  useEffect(() => {
    if (!open) setShowLogs(false);
  }, [open]);

  useEffect(() => {
    if (showLogs && logRef.current) {
      logRef.current.scrollTop = logRef.current.scrollHeight;
    }
  }, [logLines, showLogs]);

  if (!open) {
    return null;
  }

  return (
    <div className="modal open" role="dialog" aria-modal="true" aria-label={PHASE_LABEL[phase]}>
      <div className="modal-panel max-w-[480px]">
        <div className="flex items-start justify-between gap-3">
          <div className="flex items-center gap-3">
            {busy && (
              <div className="h-9 w-9 shrink-0 animate-spin rounded-full border-[2.5px] border-border border-t-accent" />
            )}
            {done && (
              <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-[var(--color-success-soft)]">
                <svg
                  className="h-5 w-5 text-[var(--color-success)]"
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="2.2"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                  viewBox="0 0 24 24"
                >
                  <path d="M5 13l4 4L19 7" />
                </svg>
              </div>
            )}
            {failed && (
              <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-[var(--color-danger-soft)]">
                <svg
                  className="h-5 w-5 text-[var(--color-danger)]"
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="2.2"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                  viewBox="0 0 24 24"
                >
                  <path d="M6 18L18 6M6 6l12 12" />
                </svg>
              </div>
            )}
            <div>
              <h2 className="text-[16px] font-semibold tracking-tight text-ink">{PHASE_LABEL[phase]}</h2>
              <p className="mt-0.5 text-[12.5px] text-muted">
                {busy ? `${status} · ${clamped}%` : status}
              </p>
            </div>
          </div>

          {!busy && (
            <button
              type="button"
              onClick={onDismiss}
              aria-label="关闭"
              className="flex h-7 w-7 items-center justify-center rounded-full text-muted transition-colors hover:bg-surface hover:text-ink"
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
          )}
        </div>

        <div className="mt-5 progress-track" aria-hidden="true">
          <div
            className="progress-fill"
            data-busy={busy ? 'true' : 'false'}
            style={{
              width: `${clamped}%`,
              background: failed ? 'var(--color-danger)' : done ? 'var(--color-success)' : 'var(--color-accent)',
            }}
          />
        </div>

        <div className="mt-4">
          <button
            type="button"
            onClick={() => setShowLogs((v) => !v)}
            className="text-[12px] font-medium text-muted transition-colors hover:text-ink"
          >
            {showLogs ? '收起详细日志 ▲' : '查看详细日志 ▼'}
          </button>
          {showLogs && (
            <pre ref={logRef} className="log mt-2 max-h-[220px]">
              {logLines.length > 0 ? logLines.join('\n') : '等待输出…'}
            </pre>
          )}
        </div>

        {!busy && (
          <div className="mt-5 flex justify-end">
            <button type="button" onClick={onDismiss} className="btn btn-accent min-w-[104px]">
              {done ? '完成' : '关闭'}
            </button>
          </div>
        )}
      </div>
    </div>
  );
}
