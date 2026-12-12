import type { ProblemDetail, SocialSourceStatusItem } from '@/shared/api/types';
import { ProblemDetailAlert } from '@/shared/components/ProblemDetailAlert';
import { QuotaRetryBanner } from '@/shared/components/QuotaRetryBanner';
import { SourceDegradationBanner } from '@/shared/components/SourceDegradationBanner';
import StatusMark from '@/shared/components/reactbits/StatusMark';
import { cn } from '@/shared/utils/cn';
import { formatAvailabilityLabel, formatSourceNetworkLabel } from './socialHelpers';

export interface SocialSourceDegradationBannerProps {
  sources: SocialSourceStatusItem[];
  onRetry: () => void;
  isRetrying: boolean;
  refreshError?: ProblemDetail | null;
  retryAfterSeconds?: number | null;
  onDismissRefreshError?: () => void;
  compact?: boolean;
  className?: string;
}

/**
 * Isolated degradation area for external social networks (e.g. X/Twitter regional or paid restriction).
 * Keeps operational metrics, search, and other modules completely unaffected.
 */
export function SocialSourceDegradationBanner({
  sources,
  onRetry,
  isRetrying,
  refreshError = null,
  retryAfterSeconds = null,
  onDismissRefreshError,
  compact = false,
  className,
}: SocialSourceDegradationBannerProps) {
  const degradedSources = sources.filter(
    (source) =>
      source.degraded ||
      source.availabilityStatus === 'UNAVAILABLE_REGIONAL' ||
      source.availabilityStatus === 'UNAVAILABLE_PAID_ONLY' ||
      source.availabilityStatus === 'DEGRADED' ||
      source.availabilityStatus === 'RATE_LIMITED',
  );

  const isRateLimitedError = refreshError?.status === 429 || refreshError?.code === 'RATE_LIMIT_EXCEEDED';

  return (
    <section
      aria-label="Disponibilidade das fontes sociais"
      className={cn('space-y-2.5', className)}
    >
      {isRateLimitedError && refreshError ? (
        <QuotaRetryBanner
          title={refreshError.title}
          detail={refreshError.detail}
          retryAfterSeconds={retryAfterSeconds ?? refreshError.retryAfterSeconds ?? null}
          onRetry={onRetry}
          isRetrying={isRetrying}
        />
      ) : refreshError ? (
        <ProblemDetailAlert problem={refreshError} onDismiss={onDismissRefreshError} />
      ) : null}

      {degradedSources.length > 0 ? (
        <div
          className="t-stack space-y-2"
          data-testid="social-degradation-stack"
        >
          {degradedSources.map((source) => (
            <SourceDegradationBanner
              key={source.sourceCode}
              sourceName={source.displayName || formatSourceNetworkLabel(source.sourceCode)}
              notice={
                source.userNoticePtBr ||
                'Fonte social externa temporariamente indisponível ou restrita nesta região. As demais fontes públicas gratuitas seguem operacionais.'
              }
              onRetry={onRetry}
              isRetrying={isRetrying}
            />
          ))}
        </div>
      ) : null}

      {!compact && sources.length > 0 ? (
        <div
          className="flex flex-wrap items-center gap-2 text-[13px]"
          aria-label="Resumo operacional das fontes públicas"
        >
          <span className="text-muted">Fontes consultadas:</span>
          {sources.map((source) => {
            const isOperational = source.availabilityStatus === 'OPERATIONAL';
            const isDisabled = source.availabilityStatus === 'DISABLED';
            const markStatus = isOperational
              ? 'done'
              : isDisabled
                ? 'pending'
                : 'failed';
            const badgeTone = isOperational
              ? 'border-up/35 text-ink'
              : isDisabled
                ? 'border-line text-muted'
                : 'border-warn/40 text-warn';

            return (
              <span
                key={source.sourceCode}
                className={cn(
                  'inline-flex items-center gap-1.5 rounded-[var(--radius-control)] border bg-surface px-2.5 py-1 text-[13px] font-medium',
                  badgeTone,
                )}
              >
                <StatusMark
                  status={markStatus}
                  size={12}
                  strokeWidth={2}
                  color="currentColor"
                  doneColor="var(--sem-up)"
                  errorColor="var(--sem-warn)"
                />
                <span>{source.displayName || formatSourceNetworkLabel(source.sourceCode)}</span>
                <span className="text-muted">· {formatAvailabilityLabel(source.availabilityStatus)}</span>
              </span>
            );
          })}
        </div>
      ) : null}
    </section>
  );
}
