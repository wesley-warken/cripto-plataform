import { Clock, RefreshCw } from 'lucide-react';
import { cn } from '@/shared/utils/cn';

export interface QuotaRetryBannerProps {
  title?: string;
  detail: string;
  retryAfterSeconds?: number | null;
  onRetry: () => void;
  isRetrying?: boolean;
  className?: string;
}

export function QuotaRetryBanner({
  title = 'Limite temporário atingido',
  detail,
  retryAfterSeconds,
  onRetry,
  isRetrying = false,
  className,
}: QuotaRetryBannerProps) {
  return (
    <div
      role="alert"
      className={cn(
        't-banner-item flex flex-wrap items-center justify-between gap-4 rounded-[var(--radius-panel)] border border-warn/40 bg-surface px-4 py-3.5 text-ink',
        className,
      )}
    >
      <div className="flex items-start gap-3">
        <Clock
          className="mt-0.5 h-5 w-5 shrink-0 text-warn"
          strokeWidth={1.5}
          aria-hidden="true"
        />
        <div className="space-y-1">
          <p className="m-0 text-[15px] font-semibold text-ink">{title}</p>
          <p className="m-0 text-[14px] leading-relaxed text-muted">{detail}</p>
          {typeof retryAfterSeconds === 'number' && retryAfterSeconds > 0 ? (
            <p className="m-0 font-mono text-[13px] text-warn">
              Nova tentativa sugerida em {retryAfterSeconds}s
            </p>
          ) : null}
        </div>
      </div>

      <button
        type="button"
        onClick={onRetry}
        disabled={isRetrying}
        className="btn btn--secondary shrink-0"
      >
        <RefreshCw
          className={cn('h-4 w-4', isRetrying && 'animate-spin')}
          strokeWidth={1.5}
          aria-hidden="true"
        />
        <span>{isRetrying ? 'Tentando novamente...' : 'Tentar novamente'}</span>
      </button>
    </div>
  );
}
