import { formatBytes, type IpaSource, type LatestPureIpaMeta } from '../lib/cqust-ipa';

export type IpaLoadState = 'idle' | 'meta-loading' | 'downloading' | 'ready' | 'error';

interface CqustIpaCardProps {
  meta: LatestPureIpaMeta | null;
  state: IpaLoadState;
  isCached: boolean;
  progress: number;
  error: string | null;
  source: IpaSource;
  actualSource: IpaSource | 'cache' | null;
  onSourceChange: (source: IpaSource) => void;
  onRetryMeta: () => void;
}

export function CqustIpaCard({
  meta,
  state,
  isCached,
  progress,
  error,
  source,
  actualSource,
  onSourceChange,
  onRetryMeta,
}: CqustIpaCardProps) {
  const sizeText = meta ? formatBytes(meta.size) : '';
  const shortSha = meta?.sha256 ? meta.sha256.slice(0, 8) : '';

  const sourceLabel =
    actualSource === 'cache'
      ? '本地缓存'
      : actualSource === 'github'
        ? 'GitHub'
        : actualSource === 'gitee'
          ? 'Gitee'
          : null;

  const summaryText =
    state === 'meta-loading'
      ? '正在检查最新版本…'
      : meta
        ? [
            sizeText || '未知大小',
            shortSha ? `SHA-256 ${shortSha}` : '',
            sourceLabel ? `已就绪 · ${sourceLabel}` : '签名时下载',
          ]
            .filter(Boolean)
            .join(' · ')
        : '未能获取最新版本信息';

  return (
    <div className="card card-pad">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div className="flex min-w-0 items-center gap-3.5">
          <img
            src="/favicon.svg"
            alt="重科课表图标"
            width={52}
            height={52}
            className="h-[52px] w-[52px] shrink-0 rounded-[14px] shadow-[0_4px_14px_-4px_rgba(0,125,255,0.28)]"
          />
          <div className="min-w-0">
            <div className="flex flex-wrap items-center gap-2">
              <h1 className="text-[19px] font-semibold tracking-tight text-ink">重科课表</h1>
              {meta?.tagName && (
                <span className="chip font-mono" data-tone="accent">
                  {meta.tagName}
                </span>
              )}
              <span className="chip">纯净自签版</span>
              {(isCached || actualSource === 'cache') && (
                <span className="chip" data-tone="success">
                  已缓存
                </span>
              )}
            </div>
            <p className="mt-1 truncate text-[13px] text-muted">{summaryText}</p>
          </div>
        </div>

        <div className="seg shrink-0" role="group" aria-label="下载源">
          <button
            type="button"
            className="seg-btn"
            data-active={source === 'gitee'}
            disabled={state === 'downloading'}
            onClick={() => onSourceChange('gitee')}
          >
            Gitee
          </button>
          <button
            type="button"
            className="seg-btn"
            data-active={source === 'github'}
            disabled={state === 'downloading'}
            onClick={() => onSourceChange('github')}
          >
            GitHub
          </button>
        </div>
      </div>

      {state === 'downloading' && (
        <div className="mt-4 space-y-2">
          <div className="flex items-center justify-between text-[12.5px] text-muted">
            <span>正在获取安装包…</span>
            <span className="font-mono text-ink">{progress}%</span>
          </div>
          <div className="progress-track" aria-hidden="true">
            <div className="progress-fill" data-busy="true" style={{ width: `${Math.max(5, progress)}%` }} />
          </div>
        </div>
      )}

      {state === 'error' && (
        <div className="mt-4 flex flex-wrap items-center justify-between gap-2 rounded-2xl bg-danger-soft px-4 py-2.5 text-[12.5px] text-danger">
          <span>{error || '操作失败，请切换下载源或重试。'}</span>
          <button
            type="button"
            onClick={onRetryMeta}
            className="shrink-0 font-semibold underline underline-offset-2"
          >
            重试
          </button>
        </div>
      )}
    </div>
  );
}
