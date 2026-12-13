import {
  AlertTriangle,
  ArrowDownRight,
  ArrowUpRight,
  ChevronRight,
  Expand,
  FileText,
  Sparkles,
} from 'lucide-react';
import { useState } from 'react';
import { Link, useNavigate } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { normalizeUnknownError } from '@/shared/api/problemDetail';
import { MarketSessionBadge } from '@/shared/components/MarketSessionBadge';
import { NonAdvisoryNotice } from '@/shared/components/NonAdvisoryNotice';
import { ProblemDetailAlert } from '@/shared/components/ProblemDetailAlert';
import { SafeExternalLink } from '@/shared/components/SafeExternalLink';
import SpotlightCard from '@/shared/components/reactbits/SpotlightCard';
import { cn } from '@/shared/utils/cn';
import {
  formatExactCurrency,
  formatExactPercent,
  getDecimalDirection,
} from '@/shared/utils/decimalFormat';
import {
  useDailyReportsQuery,
  useExpandedHighlightsQuery,
  useSectorConstituentsQuery,
  useStocksOverviewQuery,
} from '../api/stocksQueries';
import type {
  HighlightCategory,
  HighlightStockItemDto,
  SectorCode,
  SectorPeriod,
  StocksSubviewId,
} from '../api/stocksTypes';
import { FreshnessBanner } from '../components/FreshnessBanner';
import { NullableMetricCell } from '../components/NullableMetricCell';
import { SlideOverDrawer } from '../components/SlideOverDrawer';
import { SlidingTabs } from '../components/SlidingTabs';
import {
  buildStockDetailRoute,
  formatCompactDecimal,
  formatCompactUsd,
  formatIsoDatePtBr,
  formatMacroValue,
  getGenerationSourceMeta,
  mapUsSessionToBadgeKind,
} from '../components/stocksFormatters';

const PERIOD_TABS: ReadonlyArray<{ id: SectorPeriod; label: string }> = [
  { id: 'DAY', label: 'Dia' },
  { id: 'WEEK', label: 'Semana' },
  { id: 'MONTH', label: 'Mês' },
  { id: 'YEAR', label: 'Ano' },
];

const HIGHLIGHT_TITLES: Record<HighlightCategory, string> = {
  GAINERS: 'Maiores altas',
  LOSERS: 'Maiores baixas',
  MOST_ACTIVE: 'Maior volume',
};

export interface OverviewViewProps {
  onSelectSubview: (subview: StocksSubviewId) => void;
}

export function OverviewView({ onSelectSubview }: OverviewViewProps) {
  const { currency } = useCurrency();
  const navigate = useNavigate();
  const [sectorPeriod, setSectorPeriod] = useState<SectorPeriod>('DAY');
  const [expandedCategory, setExpandedCategory] = useState<HighlightCategory | null>(null);
  const [selectedSector, setSelectedSector] = useState<SectorCode | null>(null);

  const overviewQuery = useStocksOverviewQuery(sectorPeriod);
  const expandedQuery = useExpandedHighlightsQuery(expandedCategory, 0, 50);
  const sectorDetailQuery = useSectorConstituentsQuery(selectedSector, sectorPeriod);
  const latestReportQuery = useDailyReportsQuery({ size: 1 });

  if (overviewQuery.isError) {
    return (
      <ProblemDetailAlert
        problem={normalizeUnknownError(overviewQuery.error)}
      />
    );
  }

  const overview = overviewQuery.data;
  const latestReport = latestReportQuery.data?.latestReport ?? null;

  return (
    <div className="space-y-6">
      <FreshnessBanner
        freshness={overview?.freshness}
        sourceLabel="Panorama Stocks EUA"
        onRetry={() => void overviewQuery.refetch()}
        isRetrying={overviewQuery.isFetching}
      />

      {/* Macro Indices Strip (SpotlightCard) */}
      <section aria-label="Índices macroeconômicos">
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          {overviewQuery.isLoading || !overview
            ? Array.from({ length: 4 }).map((_, idx) => (
                <div
                  key={`macro-skel-${idx}`}
                  className="t-skel panel-surface h-[116px] p-4"
                  aria-busy="true"
                >
                  <div className="t-skel-skeleton h-full w-full rounded-[var(--radius-control)] bg-elevated" />
                </div>
              ))
            : overview.macroIndices.map((idx) => {
                const dir = getDecimalDirection(idx.dailyChangePct);
                const sessionKind =
                  idx.indexCode === 'IBOVESPA'
                    ? idx.marketStatus === 'OPEN'
                      ? 'B3_OPEN'
                      : 'B3_CLOSED'
                    : mapUsSessionToBadgeKind(idx.marketStatus);

                return (
                  <SpotlightCard
                    key={idx.indexCode}
                    spotlightColor="var(--action-tint)"
                    intensity={0.25}
                    borderGlow={0.35}
                    className="!rounded-[var(--radius-panel)] !p-4"
                    style={
                      {
                        '--spotlight-card-surface': 'var(--bg-surface)',
                        '--spotlight-card-border': 'var(--line)',
                        '--spotlight-card-shadow': 'var(--edge-highlight)',
                      } as React.CSSProperties
                    }
                  >
                    <div className="flex h-full flex-col justify-between gap-3">
                      <div className="flex items-center justify-between gap-2">
                        <span className="text-[14px] font-semibold text-ink">
                          {idx.displayName}
                        </span>
                        <MarketSessionBadge session={sessionKind} />
                      </div>
                      <div className="flex items-baseline justify-between gap-2">
                        <span className="tabular-nums-mono text-[20px] font-semibold tracking-[-0.02em] text-ink">
                          {formatMacroValue(idx.currentValue, idx.unitCurrency)}
                        </span>
                        <span
                          className={cn(
                            'tabular-nums-mono inline-flex items-center gap-0.5 text-[13px] font-medium',
                            dir === 'up' && 'text-up',
                            dir === 'down' && 'text-down-text',
                            dir === 'flat' && 'text-muted',
                          )}
                        >
                          {dir === 'up' ? (
                            <ArrowUpRight className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
                          ) : dir === 'down' ? (
                            <ArrowDownRight className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
                          ) : null}
                          <span>{formatExactPercent(idx.dailyChangePct)}</span>
                        </span>
                      </div>
                    </div>
                  </SpotlightCard>
                );
              })}
        </div>
      </section>

      {/* Top Movers: Maiores Altas, Maiores Baixas, Maior Volume */}
      <section aria-label="Destaques do pregão" className="grid gap-4 lg:grid-cols-3">
        {(['GAINERS', 'LOSERS', 'MOST_ACTIVE'] as const).map((category) => {
          const items: HighlightStockItemDto[] =
            category === 'GAINERS'
              ? (overview?.highlights.gainers ?? [])
              : category === 'LOSERS'
                ? (overview?.highlights.losers ?? [])
                : (overview?.highlights.mostActive ?? []);

          return (
            <div key={category} className="panel-surface flex flex-col overflow-hidden">
              <div className="flex items-center justify-between gap-2 border-b border-line px-4 py-3">
                <h2 className="m-0 text-[16px] font-semibold text-ink">
                  {HIGHLIGHT_TITLES[category]}
                </h2>
                <button
                  type="button"
                  onClick={() => setExpandedCategory(category)}
                  className="inline-flex min-h-[32px] items-center gap-1 rounded-[var(--radius-control)] border border-line-strong bg-elevated px-2.5 text-[13px] font-medium text-ink transition-colors hover:border-action"
                >
                  <Expand className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
                  <span>Expandir</span>
                </button>
              </div>

              {overviewQuery.isLoading ? (
                <div className="t-skel space-y-2 p-4" aria-busy="true">
                  {Array.from({ length: 4 }).map((_, rowIdx) => (
                    <div
                      key={`${category}-skel-${rowIdx}`}
                      className="t-skel-skeleton h-10 rounded-[var(--radius-control)] bg-elevated"
                    />
                  ))}
                </div>
              ) : items.length === 0 ? (
                <p className="m-0 px-4 py-6 text-[13px] text-muted">
                  Sem registros disponíveis para {HIGHLIGHT_TITLES[category].toLowerCase()}.
                </p>
              ) : (
                <ul className="m-0 divide-y divide-line p-0 list-none">
                  {items.slice(0, 5).map((item) => (
                    <li key={`${category}-${item.ticker}`}>
                      <Link
                        to={buildStockDetailRoute(item.ticker, currency)}
                        className="flex min-h-[52px] items-center justify-between gap-3 px-4 py-2.5 text-ink no-underline transition-colors hover:bg-elevated"
                      >
                        <div className="min-w-0 space-y-0.5">
                          <div className="flex flex-wrap items-center gap-1.5">
                            <span className="tabular-nums-mono text-[14px] font-semibold text-ink">
                              {item.ticker}
                            </span>
                            {item.lowLiquidityWarning ? (
                              <span
                                className="inline-flex items-center gap-1 rounded-[var(--radius-control)] border border-warn/40 bg-elevated px-1.5 py-0.5 text-[13px] font-medium text-warn"
                                title="Ação com menor liquidez financeira ou porte small cap"
                              >
                                <AlertTriangle className="h-3 w-3" strokeWidth={1.5} aria-hidden="true" />
                                <span>Baixa liquidez</span>
                              </span>
                            ) : null}
                          </div>
                          <p className="m-0 truncate text-[13px] text-muted">{item.companyName}</p>
                        </div>

                        <div className="shrink-0 text-right">
                          <div className="tabular-nums-mono text-[14px] font-medium text-ink">
                            {formatExactCurrency(item.priceUsd, 'USD')}
                          </div>
                          <div className="flex items-center justify-end gap-2">
                            {category === 'MOST_ACTIVE' ? (
                              <span className="tabular-nums-mono text-[13px] text-muted">
                                Vol {formatCompactDecimal(item.dailyVolume)}
                              </span>
                            ) : null}
                            <NullableMetricCell
                              value={item.dailyChangePct}
                              kind="percent"
                              colorBySign
                              showDirectionIcon
                              className="text-[13px] font-medium"
                            />
                          </div>
                        </div>
                      </Link>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          );
        })}
      </section>

      {/* GICS Sector Performance Grid */}
      <section aria-label="Panorama setorial GICS" className="panel-surface space-y-4 p-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="space-y-0.5">
            <h2 className="m-0 text-[18px] font-semibold tracking-[-0.015em] text-ink">
              Panorama setorial GICS
            </h2>
            <p className="m-0 text-[13px] text-muted">
              Clique em um setor para inspecionar constituintes ou abra a visão completa de setores.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-3">
            <SlidingTabs
              items={PERIOD_TABS}
              activeId={sectorPeriod}
              onChange={setSectorPeriod}
              ariaLabel="Horizonte do panorama setorial"
              compact
              className="w-auto pb-0"
            />
            <button
              type="button"
              onClick={() => onSelectSubview('sectors')}
              className="btn btn--secondary"
            >
              <span>Ver setores</span>
              <ChevronRight className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            </button>
          </div>
        </div>

        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          {overviewQuery.isLoading || !overview
            ? Array.from({ length: 8 }).map((_, idx) => (
                <div
                  key={`sector-skel-${idx}`}
                  className="t-skel h-[88px] rounded-[var(--radius-control)] border border-line bg-elevated p-3"
                  aria-busy="true"
                >
                  <div className="t-skel-skeleton h-full w-full rounded-[var(--radius-control)] bg-surface" />
                </div>
              ))
            : overview.sectorHeatmap.map((tile) => {
                const dir = getDecimalDirection(tile.returnPct);
                return (
                  <button
                    key={tile.sectorCode}
                    type="button"
                    onClick={() => setSelectedSector(tile.sectorCode)}
                    className={cn(
                      'flex flex-col justify-between gap-2 rounded-[var(--radius-control)] border p-3.5 text-left transition-colors hover:border-action hover:bg-elevated',
                      dir === 'up' && 'border-up/30 bg-surface',
                      dir === 'down' && 'border-down/30 bg-surface',
                      dir === 'flat' && 'border-line bg-surface',
                    )}
                  >
                    <div className="flex items-start justify-between gap-2">
                      <span className="text-[14px] font-medium text-ink">
                        {tile.sectorNamePt}
                      </span>
                      <NullableMetricCell
                        value={tile.returnPct}
                        kind="percent"
                        colorBySign
                        showDirectionIcon
                        className="text-[14px] font-semibold"
                      />
                    </div>
                    <div className="flex flex-wrap items-center justify-between gap-2 text-[13px] text-muted">
                      <span className="tabular-nums-mono">
                        {tile.monitoredStockCount} ações
                      </span>
                      {tile.smallSampleWarning ? (
                        <span className="rounded-[var(--radius-control)] border border-warn/40 px-1.5 py-0.5 text-[13px] text-warn">
                          Amostra reduzida
                        </span>
                      ) : tile.leaderTicker ? (
                        <span className="tabular-nums-mono text-muted">
                          Líder: {tile.leaderTicker}
                        </span>
                      ) : null}
                    </div>
                  </button>
                );
              })}
        </div>
      </section>

      {/* Latest Daily Report Preview */}
      {latestReport ? (
        <section
          aria-label="Prévia do relatório diário mais recente"
          className="panel-surface space-y-3 p-5"
        >
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex flex-wrap items-center gap-2">
              <FileText className="h-4 w-4 text-info" strokeWidth={1.5} aria-hidden="true" />
              <h2 className="m-0 text-[18px] font-semibold text-ink">
                {latestReport.summary.titlePtBr}
              </h2>
              <span className="inline-flex items-center gap-1 rounded-[var(--radius-control)] border border-info/35 bg-info-tint px-2 py-0.5 text-[13px] font-medium text-info-text">
                <Sparkles className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
                <span>{getGenerationSourceMeta(latestReport.summary.generationSource).label}</span>
              </span>
            </div>
            <button
              type="button"
              onClick={() => onSelectSubview('reports')}
              className="btn btn--secondary"
            >
              <span>Abrir relatórios</span>
              <ChevronRight className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            </button>
          </div>
          <p className="m-0 max-w-[75ch] text-[14px] leading-relaxed text-muted">
            {latestReport.executiveSummaryPtBr}
          </p>
          <NonAdvisoryNotice variant="inline" message={latestReport.nonAdvisoryDisclaimer} />
        </section>
      ) : null}

      {/* Summary Blocks Preview Grid */}
      {overview ? (
        <section aria-label="Blocos resumo de inteligência" className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
          {/* Short Interest */}
          <div className="panel-surface space-y-3 p-4">
            <div className="flex items-center justify-between gap-2">
              <h3 className="m-0 text-[15px] font-semibold text-ink">Short interest</h3>
              <button
                type="button"
                onClick={() => onSelectSubview('market')}
                className="text-[13px] font-medium text-action-strong hover:text-action-hover"
              >
                Ver mercado
              </button>
            </div>
            <ul className="m-0 space-y-2 p-0 list-none">
              {overview.summaryBlocks.shortInterest.slice(0, 4).map((row) => (
                <li key={row.ticker} className="flex items-center justify-between gap-2 text-[13px]">
                  <Link
                    to={buildStockDetailRoute(row.ticker, currency)}
                    className="tabular-nums-mono font-semibold text-ink hover:text-action-strong"
                  >
                    {row.ticker}
                  </Link>
                  <span className="truncate text-muted">{row.companyName}</span>
                  <NullableMetricCell
                    value={row.shortInterestPct}
                    kind="percentUnsigned"
                    className="font-medium text-warn"
                  />
                </li>
              ))}
            </ul>
          </div>

          {/* Insiders Preview */}
          <div className="panel-surface space-y-3 p-4">
            <div className="flex items-center justify-between gap-2">
              <h3 className="m-0 text-[15px] font-semibold text-ink">Insiders recentes</h3>
              <button
                type="button"
                onClick={() => onSelectSubview('insiders')}
                className="text-[13px] font-medium text-action-strong hover:text-action-hover"
              >
                Ver insiders
              </button>
            </div>
            <ul className="m-0 space-y-2 p-0 list-none">
              {overview.summaryBlocks.insiders.slice(0, 4).map((trade) => (
                <li key={trade.id} className="flex items-center justify-between gap-2 text-[13px]">
                  <Link
                    to={buildStockDetailRoute(trade.ticker, currency)}
                    className="tabular-nums-mono font-semibold text-ink hover:text-action-strong"
                  >
                    {trade.ticker}
                  </Link>
                  <span
                    className={cn(
                      'rounded-[var(--radius-control)] border px-1.5 py-0.5 text-[13px] font-medium',
                      trade.transactionType === 'BUY'
                        ? 'border-up/35 text-up'
                        : 'border-down/35 text-down-text',
                    )}
                  >
                    {trade.transactionType === 'BUY' ? 'Compra' : 'Venda'}
                  </span>
                  <span className="tabular-nums-mono text-ink">
                    {formatCompactUsd(trade.totalValueUsd)}
                  </span>
                </li>
              ))}
            </ul>
          </div>

          {/* 13F Funds Preview */}
          <div className="panel-surface space-y-3 p-4">
            <div className="flex items-center justify-between gap-2">
              <h3 className="m-0 text-[15px] font-semibold text-ink">Fundos 13F</h3>
              <button
                type="button"
                onClick={() => onSelectSubview('funds')}
                className="text-[13px] font-medium text-action-strong hover:text-action-hover"
              >
                Ver fundos
              </button>
            </div>
            <ul className="m-0 space-y-2 p-0 list-none">
              {overview.summaryBlocks.institutionalFunds.slice(0, 4).map((fund) => (
                <li key={fund.id} className="flex items-center justify-between gap-2 text-[13px]">
                  <span className="truncate font-medium text-ink">{fund.fundName}</span>
                  <span className="tabular-nums-mono shrink-0 text-muted">{fund.reportQuarter}</span>
                  <NullableMetricCell
                    value={fund.quarterlyReturnPct}
                    kind="percent"
                    colorBySign
                  />
                </li>
              ))}
            </ul>
          </div>

          {/* RSI Extremes */}
          <div className="panel-surface space-y-3 p-4">
            <div className="flex items-center justify-between gap-2">
              <h3 className="m-0 text-[15px] font-semibold text-ink">Extremos RSI 14</h3>
              <button
                type="button"
                onClick={() => onSelectSubview('market')}
                className="text-[13px] font-medium text-action-strong hover:text-action-hover"
              >
                Filtrar RSI
              </button>
            </div>
            <div className="grid grid-cols-2 gap-3 text-[13px]">
              <div className="space-y-1.5">
                <span className="font-medium text-up">Sobrevenda</span>
                {overview.summaryBlocks.rsiExtremes.oversold.slice(0, 3).map((item) => (
                  <div key={item.ticker} className="flex items-center justify-between gap-1">
                    <Link
                      to={buildStockDetailRoute(item.ticker, currency)}
                      className="tabular-nums-mono font-medium text-ink hover:text-action-strong"
                    >
                      {item.ticker}
                    </Link>
                    <NullableMetricCell value={item.rsi14} kind="decimal" />
                  </div>
                ))}
              </div>
              <div className="space-y-1.5">
                <span className="font-medium text-warn">Sobrecompra</span>
                {overview.summaryBlocks.rsiExtremes.overbought.slice(0, 3).map((item) => (
                  <div key={item.ticker} className="flex items-center justify-between gap-1">
                    <Link
                      to={buildStockDetailRoute(item.ticker, currency)}
                      className="tabular-nums-mono font-medium text-ink hover:text-action-strong"
                    >
                      {item.ticker}
                    </Link>
                    <NullableMetricCell value={item.rsi14} kind="decimal" />
                  </div>
                ))}
              </div>
            </div>
          </div>

          {/* Corporate News Preview */}
          <div className="panel-surface space-y-3 p-4">
            <div className="flex items-center justify-between gap-2">
              <h3 className="m-0 text-[15px] font-semibold text-ink">Notícias corporativas</h3>
              <button
                type="button"
                onClick={() => onSelectSubview('news')}
                className="text-[13px] font-medium text-action-strong hover:text-action-hover"
              >
                Ver notícias
              </button>
            </div>
            <ul className="m-0 space-y-2 p-0 list-none">
              {overview.summaryBlocks.latestNews.slice(0, 3).map((news) => (
                <li key={news.id} className="space-y-0.5">
                  <SafeExternalLink href={news.externalUrl} className="text-[13px] leading-snug">
                    {news.title}
                  </SafeExternalLink>
                  <div className="text-[13px] text-muted">{news.sourceName}</div>
                </li>
              ))}
            </ul>
          </div>

          {/* Dividends & IPOs Preview */}
          <div className="panel-surface space-y-3 p-4">
            <div className="flex items-center justify-between gap-2">
              <h3 className="m-0 text-[15px] font-semibold text-ink">Dividendos e IPOs EUA</h3>
              <button
                type="button"
                onClick={() => onSelectSubview('dividends')}
                className="text-[13px] font-medium text-action-strong hover:text-action-hover"
              >
                Ver dividendos
              </button>
            </div>
            <ul className="m-0 space-y-2 p-0 list-none">
              {overview.summaryBlocks.topDividendPayers.slice(0, 3).map((div) => (
                <li key={div.id} className="flex items-center justify-between gap-2 text-[13px]">
                  <Link
                    to={buildStockDetailRoute(div.ticker, currency)}
                    className="tabular-nums-mono font-semibold text-ink hover:text-action-strong"
                  >
                    {div.ticker}
                  </Link>
                  <span className="tabular-nums-mono text-muted">
                    Ex {formatIsoDatePtBr(div.exDividendDate)}
                  </span>
                  <NullableMetricCell
                    value={div.annualizedYieldPct}
                    kind="percentUnsigned"
                    className="font-medium text-up"
                  />
                </li>
              ))}
            </ul>
          </div>
        </section>
      ) : null}

      {/* Expanded Highlights Drawer */}
      <SlideOverDrawer
        open={expandedCategory !== null}
        title={expandedCategory ? HIGHLIGHT_TITLES[expandedCategory] : 'Destaques'}
        subtitle={
          expandedQuery.data?.volumeDirectionHintPt ??
          'Lista expandida das ações americanas monitoradas.'
        }
        onClose={() => setExpandedCategory(null)}
      >
        {expandedQuery.isError ? (
          <ProblemDetailAlert problem={normalizeUnknownError(expandedQuery.error)} />
        ) : expandedQuery.isLoading ? (
          <div className="t-skel space-y-2" aria-busy="true">
            {Array.from({ length: 6 }).map((_, idx) => (
              <div
                key={`exp-skel-${idx}`}
                className="t-skel-skeleton h-12 rounded-[var(--radius-control)] bg-elevated"
              />
            ))}
          </div>
        ) : (
          <div className="divide-y divide-line rounded-[var(--radius-panel)] border border-line bg-elevated">
            {(expandedQuery.data?.items ?? []).map((item) => (
              <button
                key={item.ticker}
                type="button"
                onClick={() => {
                  setExpandedCategory(null);
                  navigate(buildStockDetailRoute(item.ticker, currency));
                }}
                className="flex w-full items-center justify-between gap-3 px-4 py-3 text-left transition-colors hover:bg-surface"
              >
                <div className="min-w-0">
                  <div className="flex items-center gap-2">
                    <span className="tabular-nums-mono font-semibold text-ink">{item.ticker}</span>
                    {item.lowLiquidityWarning ? (
                      <span className="rounded-[var(--radius-control)] border border-warn/40 px-1.5 py-0.5 text-[13px] text-warn">
                        Baixa liquidez
                      </span>
                    ) : null}
                  </div>
                  <div className="truncate text-[13px] text-muted">{item.companyName}</div>
                </div>
                <div className="shrink-0 text-right">
                  <div className="tabular-nums-mono text-[14px] text-ink">
                    {formatExactCurrency(item.priceUsd, 'USD')}
                  </div>
                  <NullableMetricCell
                    value={item.dailyChangePct}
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

      {/* Sector Constituents Drawer */}
      <SlideOverDrawer
        open={selectedSector !== null}
        title={
          sectorDetailQuery.data?.sector.sectorNamePt ?? 'Constituintes do setor'
        }
        subtitle={
          sectorDetailQuery.data
            ? `${sectorDetailQuery.data.sector.monitoredStockCount} ações monitoradas no período`
            : undefined
        }
        onClose={() => setSelectedSector(null)}
      >
        {sectorDetailQuery.isError ? (
          <ProblemDetailAlert problem={normalizeUnknownError(sectorDetailQuery.error)} />
        ) : sectorDetailQuery.isLoading ? (
          <div className="t-skel space-y-2" aria-busy="true">
            {Array.from({ length: 5 }).map((_, idx) => (
              <div
                key={`sec-det-skel-${idx}`}
                className="t-skel-skeleton h-12 rounded-[var(--radius-control)] bg-elevated"
              />
            ))}
          </div>
        ) : (
          <div className="space-y-3">
            {sectorDetailQuery.data?.sector.smallSampleWarning ? (
              <div className="flex items-center gap-2 rounded-[var(--radius-control)] border border-warn/40 bg-elevated px-3 py-2 text-[13px] text-warn">
                <AlertTriangle className="h-4 w-4 shrink-0" strokeWidth={1.5} aria-hidden="true" />
                <span>
                  Amostra reduzida ({sectorDetailQuery.data.sector.monitoredStockCount} ações monitoradas neste setor).
                </span>
              </div>
            ) : null}
            <div className="divide-y divide-line rounded-[var(--radius-panel)] border border-line bg-elevated">
              {(sectorDetailQuery.data?.constituents ?? []).map((item) => (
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
          </div>
        )}
      </SlideOverDrawer>
    </div>
  );
}
