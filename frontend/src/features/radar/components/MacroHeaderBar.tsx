import { Activity, Coins, DollarSign, Gauge } from 'lucide-react';
import type { CSSProperties, ReactNode } from 'react';
import { useTheme } from '@/app/providers/ThemeProvider';
import { normalizeUnknownError } from '@/shared/api/problemDetail';
import { ProblemDetailAlert } from '@/shared/components/ProblemDetailAlert';
import { StaleDataBadge } from '@/shared/components/StaleDataBadge';
import SpotlightCard from '@/shared/components/reactbits/SpotlightCard';
import {
  formatExactCurrency,
  formatExactDecimal,
  formatExactPercent,
} from '@/shared/utils/decimalFormat';
import type { MacroHeaderResponse, MacroIndicatorItem } from '../api/radarTypes';
import { SignedPercentValue } from './RadarBadges';

export interface MacroHeaderBarProps {
  data: MacroHeaderResponse | undefined;
  loading: boolean;
  error: unknown;
  timezone: string;
}

function getMacroIcon(key: string): ReactNode {
  switch (key) {
    case 'BTC_DAILY_SENTIMENT':
    case 'FEAR_GREED':
      return <Gauge className="h-4 w-4 text-info" strokeWidth={1.5} aria-hidden="true" />;
    case 'BTC_DOMINANCE':
      return <Activity className="h-4 w-4 text-action-strong" strokeWidth={1.5} aria-hidden="true" />;
    case 'USD_TREND':
      return <DollarSign className="h-4 w-4 text-muted" strokeWidth={1.5} aria-hidden="true" />;
    case 'GOLD_TREND':
    default:
      return <Coins className="h-4 w-4 text-warn" strokeWidth={1.5} aria-hidden="true" />;
  }
}

function formatMacroNumericValue(item: MacroIndicatorItem): string {
  if (item.status === 'UNAVAILABLE' || item.numericValue === null) {
    return '—';
  }
  switch (item.unit) {
    case 'INDEX_0_100':
      return `${formatExactDecimal(item.numericValue, { scale: 0 })} / 100`;
    case 'PERCENT':
      return formatExactPercent(item.numericValue, { scale: 2, showPlusSign: false });
    case 'USD_OZ':
      return `${formatExactCurrency(item.numericValue, 'USD', { scale: 2 })}/oz`;
    case 'INDEX_POINTS':
    default:
      return formatExactDecimal(item.numericValue, { scale: 2 });
  }
}

function MacroSkeletonGrid() {
  return (
    <div
      className="grid grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-4"
      aria-busy="true"
      aria-label="Carregando indicadores macro do cabeçalho"
    >
      {Array.from({ length: 4 }).map((_, index) => (
        <div
          key={`macro-skel-${index}`}
          className="t-skel panel-surface h-[138px] p-4"
        >
          <div className="t-skel-skeleton flex h-full flex-col justify-between p-4">
            <div className="h-4 w-36 rounded-[var(--radius-control)] bg-elevated" />
            <div className="h-7 w-28 rounded-[var(--radius-control)] bg-elevated" />
            <div className="h-5 w-40 rounded-[var(--radius-control)] bg-elevated" />
          </div>
        </div>
      ))}
    </div>
  );
}

export function MacroHeaderBar({
  data,
  loading,
  error,
  timezone,
}: MacroHeaderBarProps) {
  let theme: 'dark' | 'light' = 'dark';
  try {
    theme = useTheme().theme;
  } catch {
    theme = 'dark';
  }

  if (loading && !data) {
    return <MacroSkeletonGrid />;
  }

  if (error && !data) {
    return <ProblemDetailAlert problem={normalizeUnknownError(error)} />;
  }

  const indicators = data?.indicators ?? [];
  if (indicators.length === 0) {
    return null;
  }

  const cardSurfaceStyle: CSSProperties = {
    ['--spotlight-card-surface' as string]: 'var(--bg-surface)',
    ['--spotlight-card-border' as string]: 'var(--line)',
    ['--spotlight-card-shadow' as string]: 'var(--edge-highlight)',
  };

  return (
    <section aria-label="Cabeçalho macro persistente" className="space-y-2">
      <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-4">
        {indicators.map((item) => {
          const isUnavailable = item.status === 'UNAVAILABLE';
          return (
            <SpotlightCard
              key={item.key}
              theme={theme}
              spotlightColor="var(--action-tint)"
              intensity={0.65}
              borderGlow={0.35}
              flare={false}
              style={cardSurfaceStyle}
              className="!rounded-[var(--radius-panel)] !p-4 min-h-[138px] border border-line"
              data-testid={`macro-card-${item.key}`}
            >
              <div className="flex h-full flex-col justify-between gap-2.5">
                <div className="flex items-start justify-between gap-2">
                  <div className="flex items-center gap-2">
                    {getMacroIcon(item.key)}
                    <h2 className="m-0 text-[13px] font-medium leading-snug text-muted">
                      {item.label}
                    </h2>
                  </div>
                  {item.sourceProvider ? (
                    <span className="font-mono text-[13px] text-muted">{item.sourceProvider}</span>
                  ) : null}
                </div>

                <div className="flex flex-wrap items-baseline justify-between gap-2">
                  <span className="tabular-nums-mono text-[22px] font-semibold tracking-[-0.02em] text-ink">
                    {formatMacroNumericValue(item)}
                  </span>

                  {item.classification ? (
                    <span className="inline-flex items-center rounded-[var(--radius-control)] border border-line-strong bg-elevated px-2 py-0.5 text-[13px] font-medium text-ink">
                      {item.classification}
                    </span>
                  ) : null}
                </div>

                {isUnavailable && item.unavailableMessage ? (
                  <p className="m-0 text-[13px] leading-snug text-down-text">
                    {item.unavailableMessage}
                  </p>
                ) : null}

                <div className="flex flex-wrap items-center justify-between gap-2 pt-0.5">
                  <StaleDataBadge
                    status={item.status}
                    stale={item.stale}
                    asOf={item.sourceAsOf ?? data?.asOf ?? null}
                    timezone={timezone}
                  />
                  {item.changePct24h !== null ? (
                    <SignedPercentValue value={item.changePct24h} scale={2} />
                  ) : null}
                </div>
              </div>
            </SpotlightCard>
          );
        })}
      </div>
    </section>
  );
}
