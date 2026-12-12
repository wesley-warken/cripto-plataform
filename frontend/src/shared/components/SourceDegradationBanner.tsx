import { AlertTriangle, RefreshCw } from 'lucide-react';
import { cn } from '@/shared/utils/cn';

export interface SourceDegradationBannerProps {
  sourceName: string;
  notice: string;
  onRetry?: () => void;
  isRetrying?: boolean;
  className?: string;
}

export function SourceDegradationBanner({
  sourceName,
  notice,
  onRetry,
  isRetrying = false,
  className,
}: SourceDegradationBannerProps) {
  return (
    <div
      role="status"
      aria-live="polite"
      className={cn(
        't-banner-item flex flex-wrap items-center justify-between gap-3 rounded-[var(--radius-panel)] border border-warn/40 bg-surface px-4 py-3 text-[14px] text-ink',
        className,
      )}
    >
      <div className="flex items-start gap-3">
        <AlertTriangle
          className="mt-0.5 h-4 w-4 shrink-0 text-warn"
          strokeWidth={1.5}
          aria-hidden="true"
        />
        <div className="space-y-0.5">
          <p className="m-0 font-medium text-ink">
            Indisponibilidade parcial: {sourceName}
          </p>
          <p className="m-0 text-[13px] leading-relaxed text-muted">{notice}</p>
        </div>
      </div>

      {onRetry ? (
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
          <span>{isRetrying ? 'Verificando...' : 'Tentar novamente'}</span>
        </button>
      ) : null}
    </div>
  );
}
