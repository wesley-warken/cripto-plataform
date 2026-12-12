import { useQuery } from '@tanstack/react-query';
import {
  ArrowUpRight,
  Info,
  LineChart,
  Minus,
  RefreshCw,
  TrendingDown,
  TrendingUp,
  X,
} from 'lucide-react';
import { useEffect, useRef } from 'react';
import { Link } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { socialApi } from '@/shared/api/client';
import { normalizeUnknownError } from '@/shared/api/problemDetail';
import type {
  ProblemDetail,
  SocialSignalSummary,
  SocialSourceStatusItem,
} from '@/shared/api/types';
import { NonAdvisoryNotice } from '@/shared/components/NonAdvisoryNotice';
import { ProblemDetailAlert } from '@/shared/components/ProblemDetailAlert';
import { StaleDataBadge } from '@/shared/components/StaleDataBadge';
import { cn } from '@/shared/utils/cn';
import {
  formatExactDecimal,
  formatExactPercent,
  formatIntegerCount,
  getDecimalDirection,
} from '@/shared/utils/decimalFormat';
import { InfluencerList } from './InfluencerList';
import { SocialSourceDegradationBanner } from './SocialSourceDegradationBanner';
import {
  DEFAULT_SOCIAL_NON_ADVISORY_NOTICE,
  formatSourceNetworkLabel,
  resolveSocialChartNavigation,
} from './socialHelpers';

export interface AssetSocialDetailDrawerProps {
  symbol: string | null;
  initialSummary?: SocialSignalSummary | null;
  fallbackSources?: SocialSourceStatusItem[];
  onClose: () => void;
  onRetrySources: () => void;
  isRetryingSources: boolean;
  refreshError?: ProblemDetail | null;
  retryAfterSeconds?: number | null;
}

export function AssetSocialDetailDrawer({
  symbol,
  initialSummary = null,
  fallbackSources = [],
  onClose,
  onRetrySources,
  isRetryingSources,
  refreshError = null,
  retryAfterSeconds = null,
}: AssetSocialDetailDrawerProps) {
  const { currency, displayTimezone } = useCurrency();
  const closeButtonRef = useRef<HTMLButtonElement>(null);
  const previousFocusRef = useRef<HTMLElement | null>(null);

  const detailQuery = useQuery({
    queryKey: ['social', 'asset-detail', symbol, currency],
    queryFn: ({ signal }) => socialApi.getAssetDetail(symbol!, { signal }),
    enabled: Boolean(symbol),
  });

  useEffect(() => {
    if (!symbol) {
      return;
    }

    previousFocusRef.current =
      document.activeElement instanceof HTMLElement ? document.activeElement : null;
    closeButtonRef.current?.focus();

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        event.preventDefault();
        onClose();
      }
    };

    document.addEventListener('keydown', handleKeyDown);
    return () => {
      document.removeEventListener('keydown', handleKeyDown);
      previousFocusRef.current?.focus({ preventScroll: true });
    };
  }, [symbol, onClose]);

  if (!symbol) {
    return null;
  }

  const activeSignal = detailQuery.data?.signal ?? initialSummary;
  const activeSources = detailQuery.data?.sourceStatuses ?? fallbackSources;
  const hasDegradedSources = activeSources.some(
    (source) =>
      source.degraded ||
      source.availabilityStatus === 'UNAVAILABLE_REGIONAL' ||
      source.availabilityStatus === 'UNAVAILABLE_PAID_ONLY' ||
      source.availabilityStatus === 'DEGRADED' ||
      source.availabilityStatus === 'RATE_LIMITED',
  );

  const resolvedChart = activeSignal
    ? resolveSocialChartNavigation(activeSignal.quoteNavigation, currency)
    : null;

  const deltaDirection = getDecimalDirection(activeSignal?.activityDeltaPct);
  const deltaColorClass =
    deltaDirection === 'up'
      ? 'text-up'
      : deltaDirection === 'down'
        ? 'text-down-text'
        : 'text-muted';

  const detailError = detailQuery.isError ? normalizeUnknownError(detailQuery.error) : null;

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="social-drawer-title"
      className="fixed inset-0 z-50 flex justify-end"
    >
      <div
        className="fixed inset-0 bg-canvas/80"
        aria-hidden="true"
        onClick={onClose}
      />

      <div
        data-open="true"
        className="t-panel-slide relative z-10 flex h-full w-full max-w-xl flex-col border-l border-line bg-elevated text-ink shadow-xl"
      >
        <div className="flex items-start justify-between gap-3 border-b border-line bg-surface px-5 py-4">
          <div className="min-w-0 space-y-1">
            <div className="flex flex-wrap items-center gap-2">
              <h2
                id="social-drawer-title"
                className="m-0 font-mono text-[18px] font-semibold tracking-[-0.015em] text-ink"
              >
                {activeSignal?.assetSymbol ?? symbol}
              </h2>
              {activeSignal ? (
                <span className="rounded-[var(--radius-control)] border border-line bg-elevated px-2 py-0.5 font-mono text-[13px] font-medium text-muted">
                  #{activeSignal.rankPosition}
                </span>
              ) : null}
              {activeSignal?.trendingRank != null ? (
                <span className="rounded-[var(--radius-control)] border border-info/35 bg-info-tint px-2 py-0.5 font-mono text-[13px] font-medium text-info-text">
                  Trending #{activeSignal.trendingRank}
                </span>
              ) : null}
            </div>
            <p className="m-0 truncate text-[14px] text-muted">
              {activeSignal?.assetName ?? 'Detalhes de atenção comunitária'}
            </p>
          </div>

          <button
            ref={closeButtonRef}
            type="button"
            onClick={onClose}
            aria-label="Fechar detalhes sociais"
            className="inline-flex h-11 w-11 shrink-0 items-center justify-center rounded-[var(--radius-control)] border border-line-strong bg-elevated text-ink transition-colors hover:border-action hover:bg-surface active:scale-95"
          >
            <X className="h-5 w-5" strokeWidth={1.5} aria-hidden="true" />
          </button>
        </div>

        <div className="flex-1 space-y-5 overflow-y-auto px-5 py-5">
          {resolvedChart ? (
            <div className="space-y-2.5">
              <Link
                to={resolvedChart.to}
                onClick={onClose}
                className="btn btn--primary w-full justify-between"
              >
                <span className="inline-flex items-center gap-2">
                  <LineChart className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
                  <span>Abrir gráfico em {resolvedChart.pairLabel}</span>
                </span>
                <ArrowUpRight className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
              </Link>

              {resolvedChart.fallbackToUsdApplied && resolvedChart.pairNoticePtBr ? (
                <div
                  role="note"
                  className="flex items-start gap-2.5 rounded-[var(--radius-control)] border border-info/35 bg-info-tint px-3 py-2.5 text-[13px] leading-relaxed text-info-text"
                >
                  <Info className="mt-0.5 h-4 w-4 shrink-0" strokeWidth={1.5} aria-hidden="true" />
                  <span>{resolvedChart.pairNoticePtBr}</span>
                </div>
              ) : null}
            </div>
          ) : null}

          {activeSignal ? (
            <section aria-label="Métricas sociais do ativo" className="space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h3 className="m-0 text-[15px] font-semibold text-ink">Resumo de engajamento</h3>
                <StaleDataBadge
                  status={activeSignal.stale ? 'STALE' : 'FRESH'}
                  stale={activeSignal.stale}
                  asOf={activeSignal.snapshotAt}
                  timezone={displayTimezone}
                />
              </div>

              <dl className="m-0 grid grid-cols-2 gap-3 rounded-[var(--radius-panel)] border border-line bg-surface p-4 text-[13px]">
                <div>
                  <dt className="text-muted">Menções</dt>
                  <dd className="tabular-nums-mono m-0 mt-1 text-right text-[16px] font-semibold text-ink">
                    {formatIntegerCount(activeSignal.mentionCount)}
                  </dd>
                </div>
                <div>
                  <dt className="text-muted">Interações</dt>
                  <dd className="tabular-nums-mono m-0 mt-1 text-right text-[16px] font-semibold text-ink">
                    {formatIntegerCount(activeSignal.interactionCount)}
                  </dd>
                </div>
                <div>
                  <dt className="text-muted">Pontuação social</dt>
                  <dd className="tabular-nums-mono m-0 mt-1 text-right text-[16px] font-semibold text-ink">
                    {formatExactDecimal(activeSignal.engagementScore, { scale: 2 })}
                  </dd>
                </div>
                <div>
                  <dt className="text-muted">Variação 30m</dt>
                  <dd
                    className={cn(
                      'tabular-nums-mono m-0 mt-1 flex items-center justify-end gap-1 text-[16px] font-semibold',
                      deltaColorClass,
                    )}
                  >
                    {deltaDirection === 'up' ? (
                      <TrendingUp className="h-4 w-4 shrink-0" strokeWidth={1.5} aria-hidden="true" />
                    ) : deltaDirection === 'down' ? (
                      <TrendingDown className="h-4 w-4 shrink-0" strokeWidth={1.5} aria-hidden="true" />
                    ) : (
                      <Minus className="h-4 w-4 shrink-0" strokeWidth={1.5} aria-hidden="true" />
                    )}
                    <span>{formatExactPercent(activeSignal.activityDeltaPct)}</span>
                  </dd>
                </div>
              </dl>

              {activeSignal.contributingSources.length > 0 ? (
                <div className="flex flex-wrap items-center gap-1.5 text-[13px]">
                  <span className="text-muted">Fontes no cálculo:</span>
                  {activeSignal.contributingSources.map((source) => (
                    <span
                      key={source}
                      className="rounded-[var(--radius-control)] border border-line bg-surface px-2 py-0.5 font-medium text-ink"
                    >
                      {formatSourceNetworkLabel(source)}
                    </span>
                  ))}
                </div>
              ) : null}
            </section>
          ) : null}

          <SocialSourceDegradationBanner
            sources={activeSources}
            onRetry={onRetrySources}
            isRetrying={isRetryingSources}
            refreshError={refreshError}
            retryAfterSeconds={retryAfterSeconds}
            compact
          />

          <section aria-label="Principais influenciadores públicos" className="space-y-3">
            <h3 className="m-0 text-[15px] font-semibold text-ink">
              Principais influenciadores públicos
            </h3>

            {detailError ? (
              <div className="space-y-3">
                <ProblemDetailAlert problem={detailError} />
                <button
                  type="button"
                  onClick={() => void detailQuery.refetch()}
                  className="btn btn--secondary"
                >
                  <RefreshCw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
                  <span>Recarregar detalhes</span>
                </button>
              </div>
            ) : (
              <InfluencerList
                influencers={detailQuery.data?.influencers ?? []}
                loading={detailQuery.isLoading}
                hasDegradedSources={hasDegradedSources}
              />
            )}
          </section>

          <NonAdvisoryNotice
            variant="inline"
            message={detailQuery.data?.nonAdvisoryNotice ?? DEFAULT_SOCIAL_NON_ADVISORY_NOTICE}
            className="w-full"
          />
        </div>
      </div>
    </div>
  );
}
