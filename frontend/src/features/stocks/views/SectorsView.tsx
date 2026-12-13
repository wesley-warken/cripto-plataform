import { AlertTriangle, Layers } from 'lucide-react';
import { useState } from 'react';
import { Link, useNavigate } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { normalizeUnknownError } from '@/shared/api/problemDetail';
import { ProblemDetailAlert } from '@/shared/components/ProblemDetailAlert';
import { cn } from '@/shared/utils/cn';
import { formatExactCurrency, getDecimalDirection } from '@/shared/utils/decimalFormat';
import { useSectorConstituentsQuery, useStocksOverviewQuery } from '../api/stocksQueries';
import type { SectorCode, SectorPeriod } from '../api/stocksTypes';
import { FreshnessBanner } from '../components/FreshnessBanner';
import { NullableMetricCell } from '../components/NullableMetricCell';
import { SlideOverDrawer } from '../components/SlideOverDrawer';
import { SlidingTabs } from '../components/SlidingTabs';
import { buildStockDetailRoute } from '../components/stocksFormatters';

const PERIOD_TABS: ReadonlyArray<{ id: SectorPeriod; label: string }> = [
  { id: 'DAY', label: 'Dia' },
  { id: 'WEEK', label: 'Semana' },
  { id: 'MONTH', label: 'Mês' },
  { id: 'YEAR', label: 'Ano' },
];

export function SectorsView() {
  const { currency } = useCurrency();
  const navigate = useNavigate();
  const [period, setPeriod] = useState<SectorPeriod>('DAY');
  const [selectedSector, setSelectedSector] = useState<SectorCode | null>(null);

  const overviewQuery = useStocksOverviewQuery(period);
  const detailQuery = useSectorConstituentsQuery(selectedSector, period);

  if (overviewQuery.isError) {
    return <ProblemDetailAlert problem={normalizeUnknownError(overviewQuery.error)} />;
  }

  const sectors = overviewQuery.data?.sectorHeatmap ?? [];

  return (
    <div className="space-y-5">
      <FreshnessBanner
        freshness={overviewQuery.data?.freshness}
        sourceLabel="Ranking Setorial GICS"
        onRetry={() => void overviewQuery.refetch()}
        isRetrying={overviewQuery.isFetching}
      />

      <div className="panel-surface flex flex-wrap items-center justify-between gap-3 p-4">
        <div className="space-y-0.5">
          <h2 className="m-0 text-[18px] font-semibold text-ink">
            Desempenho por setor GICS
          </h2>
          <p className="m-0 text-[13px] text-muted">
            Ranking de retorno setorial com líder, retardatária e alerta de amostra reduzida.
          </p>
        </div>

        <SlidingTabs
          items={PERIOD_TABS}
          activeId={period}
          onChange={setPeriod}
          ariaLabel="Período de desempenho setorial"
          compact
          className="w-auto pb-0"
        />
      </div>

      {overviewQuery.isLoading ? (
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          {Array.from({ length: 6 }).map((_, idx) => (
            <div key={`sec-skel-${idx}`} className="t-skel panel-surface h-[148px] p-4" aria-busy="true">
              <div className="t-skel-skeleton h-full w-full rounded-[var(--radius-control)] bg-elevated" />
            </div>
          ))}
        </div>
      ) : sectors.length === 0 ? (
        <div className="panel-surface p-8 text-center text-[14px] text-muted">
          Nenhum dado setorial disponível para o período selecionado.
        </div>
      ) : (
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          {sectors.map((sector) => {
            const dir = getDecimalDirection(sector.returnPct);
            return (
              <article
                key={sector.sectorCode}
                className={cn(
                  'panel-surface flex flex-col justify-between gap-4 p-4 transition-colors hover:border-line-strong',
                  dir === 'up' && 'border-up/25',
                  dir === 'down' && 'border-down/25',
                )}
              >
                <div className="space-y-2">
                  <div className="flex items-start justify-between gap-2">
                    <h3 className="m-0 text-[16px] font-semibold text-ink">
                      {sector.sectorNamePt}
                    </h3>
                    <NullableMetricCell
                      value={sector.returnPct}
                      kind="percent"
                      colorBySign
                      showDirectionIcon
                      className="text-[15px] font-semibold"
                    />
                  </div>

                  <div className="flex flex-wrap items-center gap-2 text-[13px] text-muted">
                    <span className="tabular-nums-mono">
                      {sector.monitoredStockCount} ações monitoradas
                    </span>
                    {sector.smallSampleWarning ? (
                      <span className="inline-flex items-center gap-1 rounded-[var(--radius-control)] border border-warn/40 bg-elevated px-2 py-0.5 text-[13px] font-medium text-warn">
                        <AlertTriangle className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
                        <span>Amostra reduzida</span>
                      </span>
                    ) : null}
                  </div>
                </div>

                <div className="flex flex-wrap items-center justify-between gap-2 border-t border-line pt-3 text-[13px]">
                  <div className="flex flex-wrap items-center gap-3">
                    {sector.leaderTicker ? (
                      <span className="text-muted">
                        Líder:{' '}
                        <Link
                          to={buildStockDetailRoute(sector.leaderTicker, currency)}
                          className="tabular-nums-mono font-semibold text-up hover:underline"
                        >
                          {sector.leaderTicker}
                        </Link>
                      </span>
                    ) : null}
                    {sector.laggardTicker ? (
                      <span className="text-muted">
                        Menor:{' '}
                        <Link
                          to={buildStockDetailRoute(sector.laggardTicker, currency)}
                          className="tabular-nums-mono font-semibold text-down-text hover:underline"
                        >
                          {sector.laggardTicker}
                        </Link>
                      </span>
                    ) : null}
                  </div>

                  <button
                    type="button"
                    onClick={() => setSelectedSector(sector.sectorCode)}
                    className="inline-flex items-center gap-1.5 rounded-[var(--radius-control)] border border-line-strong bg-elevated px-2.5 py-1.5 text-[13px] font-medium text-ink transition-colors hover:border-action"
                  >
                    <Layers className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
                    <span>Constituintes</span>
                  </button>
                </div>
              </article>
            );
          })}
        </div>
      )}

      <SlideOverDrawer
        open={selectedSector !== null}
        title={detailQuery.data?.sector.sectorNamePt ?? 'Constituintes do setor'}
        subtitle={
          detailQuery.data
            ? `${detailQuery.data.sector.monitoredStockCount} ações monitoradas · Período ${period}`
            : undefined
        }
        onClose={() => setSelectedSector(null)}
      >
        {detailQuery.isError ? (
          <ProblemDetailAlert problem={normalizeUnknownError(detailQuery.error)} />
        ) : detailQuery.isLoading ? (
          <div className="t-skel space-y-2" aria-busy="true">
            {Array.from({ length: 5 }).map((_, idx) => (
              <div
                key={`sector-drawer-skel-${idx}`}
                className="t-skel-skeleton h-12 rounded-[var(--radius-control)] bg-elevated"
              />
            ))}
          </div>
        ) : (
          <div className="divide-y divide-line rounded-[var(--radius-panel)] border border-line bg-elevated">
            {(detailQuery.data?.constituents ?? []).map((item) => (
              <button
                key={item.ticker}
                type="button"
                onClick={() => {
                  setSelectedSector(null);
                  navigate(buildStockDetailRoute(item.ticker, currency));
                }}
                className="flex w-full items-center justify-between gap-3 px-4 py-3 text-left transition-colors hover:bg-surface"
              >
                <div className="min-w-0">
                  <div className="tabular-nums-mono font-semibold text-ink">{item.ticker}</div>
                  <div className="truncate text-[13px] text-muted">{item.companyName}</div>
                </div>
                <div className="shrink-0 text-right">
                  <div className="tabular-nums-mono text-[14px] text-ink">
                    {formatExactCurrency(item.priceUsd, 'USD')}
                  </div>
                  <NullableMetricCell
                    value={item.periodReturnPct}
                    kind="percent"
                    colorBySign
                    showDirectionIcon
                    className="text-[13px]"
                  />
                </div>
              </button>
            ))}
          </div>
        )}
      </SlideOverDrawer>
    </div>
  );
}
