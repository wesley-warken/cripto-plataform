import { SourceDegradationBanner } from '@/shared/components/SourceDegradationBanner';
import { StaleDataBadge } from '@/shared/components/StaleDataBadge';
import { cn } from '@/shared/utils/cn';
import type { SubviewFreshnessDto } from '../api/stocksTypes';
import { mapSubviewFreshnessStatus } from './stocksFormatters';

export interface FreshnessBannerProps {
  freshness?: SubviewFreshnessDto | null;
  sourceLabel?: string;
  onRetry?: () => void;
  isRetrying?: boolean;
  className?: string;
}

export function FreshnessBanner({
  freshness,
  sourceLabel,
  onRetry,
  isRetrying = false,
  className,
}: FreshnessBannerProps) {
  if (!freshness) {
    return null;
  }

  const mappedStatus = mapSubviewFreshnessStatus(freshness);
  const isDegradedOrStale = freshness.stale || freshness.status !== 'FRESH';
  const effectiveSource =
    sourceLabel ?? freshness.activeProvider ?? `Subvisão ${freshness.subviewKey}`;
  const effectiveNotice =
    freshness.userNoticePtBr ??
    'Exibindo última leitura válida em cache enquanto a fonte externa se restabelece.';

  return (
    <div className={cn('space-y-2.5', className)}>
      <div className="flex flex-wrap items-center justify-between gap-2">
        <StaleDataBadge
          status={mappedStatus}
          asOf={freshness.lastValidAsOfUtc}
          timezone={freshness.displayTimezone ?? 'America/Sao_Paulo'}
          stale={freshness.stale}
        />
        {freshness.activeProvider ? (
          <span className="font-mono text-[13px] text-muted">
            Fonte: {freshness.activeProvider}
          </span>
        ) : null}
      </div>

      {isDegradedOrStale ? (
        <div className="t-banner-stack space-y-2">
          <SourceDegradationBanner
            sourceName={effectiveSource}
            notice={effectiveNotice}
            onRetry={onRetry}
            isRetrying={isRetrying}
          />
        </div>
      ) : null}
    </div>
  );
}
