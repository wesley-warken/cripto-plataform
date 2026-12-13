import {
  AlertCircle,
  AlertTriangle,
  ArrowLeft,
  CheckCircle2,
  GitCompareArrows,
  ShieldAlert,
  Sparkles,
} from 'lucide-react';
import { useState } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { isApiProblemError, normalizeUnknownError } from '@/shared/api/problemDetail';
import { KpiStatRow, type KpiStatItem } from '@/shared/components/KpiStatRow';
import { MarketSessionBadge } from '@/shared/components/MarketSessionBadge';
import { NonAdvisoryNotice } from '@/shared/components/NonAdvisoryNotice';
import { ProblemDetailAlert } from '@/shared/components/ProblemDetailAlert';
import { QuotaRetryBanner } from '@/shared/components/QuotaRetryBanner';
import { SafeExternalLink } from '@/shared/components/SafeExternalLink';
import { TradingViewChart, type OhlcCandlePoint } from '@/shared/components/TradingViewChart';
import { cn } from '@/shared/utils/cn';
import { formatExactCurrency, formatExactDecimal } from '@/shared/utils/decimalFormat';
import { normalizeCurrencyCode } from '@/shared/utils/quoteLink';
import {
  useDividendsQuery,
  useTickerDetailQuery,
  useTickerSearchQuery,
} from './api/stocksQueries';
import type { ChartRange } from './api/stocksTypes';
import { CompareStocksDrawer } from './components/CompareStocksDrawer';
import { FreshnessBanner } from './components/FreshnessBanner';
import { NullableMetricCell } from './components/NullableMetricCell';
import { SearchClearInput } from './components/SearchClearInput';
import { SlidingTabs } from './components/SlidingTabs';
import {
  buildStockDetailRoute,
  formatCompactUsd,
  formatIsoDatePtBr,
  formatIsoTimeBrt,
  getGenerationSourceMeta,
  mapSessionStateLabelPt,
  mapUsSessionToBadgeKind,
} from './components/stocksFormatters';

type DetailTabId = 'earnings' | 'insiders' | 'dividends' | 'news';

const CHART_RANGE_TABS: ReadonlyArray<{ id: ChartRange; label: string }> = [
  { id: 'ONE_MONTH', label: '1M' },
  { id: 'SIX_MONTHS', label: '6M' },
  { id: 'ONE_YEAR', label: '1A' },
  { id: 'FIVE_YEARS', label: '5A' },
];

const DETAIL_TABS: ReadonlyArray<{ id: DetailTabId; label: string }> = [
  { id: 'earnings', label: 'Balanços' },
  { id: 'insiders', label: 'Insiders' },
  { id: 'dividends', label: 'Dividendos' },
  { id: 'news', label: 'Notícias' },
];

export function StockDetailPage() {
  const { symbol } = useParams<{ symbol: string }>();
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const { currency } = useCurrency();

  const cleanSymbol = (symbol ?? 'NVDA').trim().toUpperCase();
  const rawQuote = searchParams.get('quote');
  const quote = normalizeCurrencyCode(rawQuote ?? currency);

  const [chartRange, setChartRange] = useState<ChartRange>('FIVE_YEARS');
  const [activeTab, setActiveTab] = useState<DetailTabId>('earnings');
  const [quickQuery, setQuickQuery] = useState('');
  const [dropdownOpen, setDropdownOpen] = useState(false);
  const [compareOpen, setCompareOpen] = useState(false);

  const detailQuery = useTickerDetailQuery(cleanSymbol, chartRange);
  const searchQuery = useTickerSearchQuery(
    { q: quickQuery, includeOnDemand: false, limit: 8 },
    dropdownOpen && quickQuery.trim().length > 0,
  );
  const dividendsQuery = useDividendsQuery(
    { q: cleanSymbol, size: 25 },
    activeTab === 'dividends',
  );

  const handleJumpToTicker = (targetSymbol: string) => {
    const normalized = targetSymbol.trim().toUpperCase();
    if (!normalized) {
      return;
    }
    setQuickQuery('');
    setDropdownOpen(false);
    navigate(buildStockDetailRoute(normalized, quote));
  };

  const detail = detailQuery.data;
  const isRateLimited =
    detailQuery.isError &&
    isApiProblemError(detailQuery.error) &&
    detailQuery.error.status === 429;

  const candles: OhlcCandlePoint[] = (detail?.chartSeries ?? []).map((pt) => ({
    time: pt.tradeDate,
    open: pt.open,
    high: pt.high,
    low: pt.low,
    close: pt.close,
    volume: pt.volume,
  }));

  const kpiItems: KpiStatItem[] = detail
    ? [
        {
          id: 'price',
          label: 'Preço spot (USD)',
          value: detail.metrics.priceUsd,
          valueKind: 'currency',
          currency: 'USD',
          deltaPct: detail.metrics.dailyChangePct,
        },
        {
          id: 'market-cap',
          label: 'Valor de mercado',
          value: detail.metrics.marketCapUsd
            ? formatCompactUsd(detail.metrics.marketCapUsd)
            : '—',
          valueKind: 'raw',
          helperText: detail.instrument.sectorNamePt,
        },
        {
          id: 'pe',
          label: 'P/L (P/E)',
          value: detail.metrics.peRatio ?? '—',
          valueKind: detail.metrics.peRatio ? 'decimal' : 'raw',
          helperText: detail.metrics.roePct
            ? `ROE ${formatExactDecimal(detail.metrics.roePct)}%`
            : 'ROE —',
        },
        {
          id: 'rsi14',
          label: 'RSI 14',
          value: detail.metrics.rsi14 ?? '—',
          valueKind: detail.metrics.rsi14 ? 'decimal' : 'raw',
          helperText: detail.metrics.shortInterestPct
            ? `Short ${formatExactDecimal(detail.metrics.shortInterestPct)}%`
            : 'Short interest —',
        },
      ]
    : [];

  const tickerDividends = (dividendsQuery.data?.items ?? []).filter(
    (item) => item.ticker.toUpperCase() === cleanSymbol,
  );

  const qualitativeMeta = detail
    ? getGenerationSourceMeta(detail.qualitativeContext.generationSource)
    : null;

  return (
    <div className="space-y-6">
      {/* Persistent Detail Header & Quick Ticker Jump */}
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div className="space-y-1.5">
          <div className="flex flex-wrap items-center gap-2">
            <Link
              to="/stocks"
              className="inline-flex min-h-[36px] items-center gap-1.5 rounded-[var(--radius-control)] border border-line-strong bg-elevated px-2.5 text-[13px] font-medium text-ink no-underline transition-colors hover:border-action"
            >
              <ArrowLeft className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
              <span>Stocks</span>
            </Link>

            {detail ? (
              <span
                className={cn(
                  'rounded-[var(--radius-control)] border px-2 py-0.5 text-[13px] font-medium',
                  detail.instrument.top200
                    ? 'border-action/40 bg-action-tint text-action-strong'
                    : 'border-info/40 bg-info-tint text-info-text',
                )}
              >
                {detail.instrument.top200 ? 'Top 200 EUA' : 'Consulta sob demanda'}
              </span>
            ) : null}

            <span className="tabular-nums-mono rounded-[var(--radius-control)] border border-line bg-surface px-2 py-0.5 text-[13px] text-muted">
              Moeda: {quote}
            </span>
          </div>

          <h1 className="m-0 text-[22px] font-semibold tracking-[-0.025em] text-ink">
            {detail ? `${detail.instrument.ticker} · ${detail.instrument.companyName}` : cleanSymbol}
          </h1>

          <p className="m-0 text-[14px] text-muted">
            {detail
              ? `${detail.instrument.exchange} · ${detail.instrument.sectorNamePt}${
                  detail.instrument.industryName ? ` · ${detail.instrument.industryName}` : ''
                } · ${mapSessionStateLabelPt(detail.metrics.marketStatus)}`
              : `Carregando dossiê analítico de ${cleanSymbol} em ${quote}.`}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <MarketSessionBadge
            session={mapUsSessionToBadgeKind(detail?.metrics.marketStatus)}
          />

          <button
            type="button"
            onClick={() => setCompareOpen(true)}
            className="btn btn--secondary"
          >
            <GitCompareArrows className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            <span>Comparar</span>
          </button>

          <div className="relative min-w-[240px]">
            <SearchClearInput
              value={quickQuery}
              onChange={(val) => {
                setQuickQuery(val);
                setDropdownOpen(true);
              }}
              onFocus={() => setDropdownOpen(true)}
              onBlur={() => window.setTimeout(() => setDropdownOpen(false), 180)}
              onSubmit={() => handleJumpToTicker(quickQuery)}
              placeholder="Trocar ticker (ex.: AAPL, PLTR)"
              ariaLabel="Buscar outra ação americana"
            />
            {dropdownOpen && quickQuery.trim().length > 0 ? (
              <div
                role="listbox"
                aria-label="Resultados de tickers"
                className="t-dropdown is-open absolute right-0 top-[calc(100%+6px)] z-40 w-full min-w-[260px] overflow-hidden rounded-[var(--radius-overlay)] border border-line-strong bg-elevated shadow-lg"
              >
                {(searchQuery.data?.items ?? []).map((item) => (
                  <button
                    key={item.ticker}
                    type="button"
                    onMouseDown={(event) => {
                      event.preventDefault();
                      handleJumpToTicker(item.ticker);
                    }}
                    className="flex w-full items-center justify-between gap-2 px-3 py-2.5 text-left text-[13px] text-ink transition-colors hover:bg-surface"
                  >
                    <div className="min-w-0">
                      <span className="tabular-nums-mono font-semibold">{item.ticker}</span>
                      <span className="ml-2 truncate text-muted">{item.companyName}</span>
                    </div>
                    <span className="tabular-nums-mono shrink-0 text-muted">
                      {item.priceUsd ? formatExactCurrency(item.priceUsd, 'USD') : item.exchange}
                    </span>
                  </button>
                ))}
                <button
                  type="button"
                  onMouseDown={(event) => {
                    event.preventDefault();
                    handleJumpToTicker(quickQuery);
                  }}
                  className="flex w-full items-center justify-between border-t border-line bg-surface px-3 py-2.5 text-left text-[13px] font-medium text-action-strong hover:bg-elevated"
                >
                  <span>Consultar {quickQuery.trim().toUpperCase()} sob demanda</span>
                </button>
              </div>
            ) : null}
          </div>
        </div>
      </div>

      {/* Freshness / Error / Rate Limit */}
      {isRateLimited && isApiProblemError(detailQuery.error) ? (
        <QuotaRetryBanner
          title="Limite de consultas sob demanda atingido"
          detail={detailQuery.error.problem.detail}
          retryAfterSeconds={detailQuery.error.retryAfterSeconds}
          onRetry={() => void detailQuery.refetch()}
          isRetrying={detailQuery.isFetching}
        />
      ) : detailQuery.isError ? (
        <ProblemDetailAlert problem={normalizeUnknownError(detailQuery.error)} />
      ) : null}

      {detail ? (
        <>
          <FreshnessBanner
            freshness={detail.freshness}
            sourceLabel={`Dossiê ${detail.instrument.ticker}`}
            onRetry={() => void detailQuery.refetch()}
            isRetrying={detailQuery.isFetching}
          />

          <KpiStatRow items={kpiItems} loading={detailQuery.isLoading} />

          {/* Price Chart Section */}
          <div className="space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <h2 className="m-0 text-[18px] font-semibold text-ink">
                Histórico de preço OHLCV
              </h2>
              <SlidingTabs
                items={CHART_RANGE_TABS}
                activeId={chartRange}
                onChange={setChartRange}
                ariaLabel="Janela temporal do gráfico"
                compact
                className="w-auto pb-0"
              />
            </div>

            <TradingViewChart
              title={`${detail.instrument.ticker} · Série histórica`}
              symbol={detail.instrument.ticker}
              currency="USD"
              candles={candles}
              loading={detailQuery.isLoading}
              height={360}
            />

            {!detail.fiveYearOverview.hasFullFiveYears &&
            detail.fiveYearOverview.partialHistoryNoticePtBr ? (
              <div className="flex items-center gap-2 rounded-[var(--radius-control)] border border-warn/40 bg-surface px-3.5 py-2.5 text-[13px] text-warn">
                <AlertTriangle className="h-4 w-4 shrink-0" strokeWidth={1.5} aria-hidden="true" />
                <span>{detail.fiveYearOverview.partialHistoryNoticePtBr}</span>
              </div>
            ) : null}
          </div>

          {/* Complete Fundamentals & Technicals Panel */}
          <section aria-label="Indicadores fundamentalistas e técnicos" className="panel-surface p-5">
            <h2 className="m-0 mb-4 text-[18px] font-semibold text-ink">
              Indicadores fundamentalistas e técnicos
            </h2>
            <dl className="m-0 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
              <div className="rounded-[var(--radius-control)] border border-line bg-elevated p-3">
                <dt className="text-[13px] text-muted">P/L (P/E)</dt>
                <dd className="m-0 mt-1 text-[16px] font-semibold">
                  <NullableMetricCell
                    value={detail.metrics.peRatio}
                    kind="decimal"
                    emptyTooltip="P/L indisponível (prejuízo ou sem dado)"
                  />
                </dd>
              </div>
              <div className="rounded-[var(--radius-control)] border border-line bg-elevated p-3">
                <dt className="text-[13px] text-muted">ROE</dt>
                <dd className="m-0 mt-1 text-[16px] font-semibold">
                  <NullableMetricCell
                    value={detail.metrics.roePct}
                    kind="percentUnsigned"
                    emptyTooltip="ROE indisponível (PL negativo ou sem dado)"
                  />
                </dd>
              </div>
              <div className="rounded-[var(--radius-control)] border border-line bg-elevated p-3">
                <dt className="text-[13px] text-muted">Máxima / Mínima 52 sem</dt>
                <dd className="tabular-nums-mono m-0 mt-1 text-[15px] font-semibold text-ink">
                  {detail.metrics.high52wUsd
                    ? formatExactCurrency(detail.metrics.high52wUsd, 'USD')
                    : '—'}{' '}
                  /{' '}
                  {detail.metrics.low52wUsd
                    ? formatExactCurrency(detail.metrics.low52wUsd, 'USD')
                    : '—'}
                </dd>
              </div>
              <div className="rounded-[var(--radius-control)] border border-line bg-elevated p-3">
                <dt className="text-[13px] text-muted">RSI 14</dt>
                <dd className="m-0 mt-1 text-[16px] font-semibold">
                  <NullableMetricCell value={detail.metrics.rsi14} kind="decimal" />
                </dd>
              </div>
              <div className="rounded-[var(--radius-control)] border border-line bg-elevated p-3">
                <dt className="text-[13px] text-muted">Short interest</dt>
                <dd className="m-0 mt-1 text-[16px] font-semibold">
                  <NullableMetricCell
                    value={detail.metrics.shortInterestPct}
                    kind="percentUnsigned"
                  />
                  {detail.metrics.shortRatioDays ? (
                    <span className="tabular-nums-mono ml-2 text-[13px] font-normal text-muted">
                      ({formatExactDecimal(detail.metrics.shortRatioDays)} dias)
                    </span>
                  ) : null}
                </dd>
              </div>
              <div className="rounded-[var(--radius-control)] border border-line bg-elevated p-3">
                <dt className="text-[13px] text-muted">Dividend yield</dt>
                <dd className="m-0 mt-1 text-[16px] font-semibold">
                  <NullableMetricCell
                    value={detail.metrics.dividendYieldPct}
                    kind="percentUnsigned"
                    className="text-up"
                  />
                </dd>
              </div>
              <div className="rounded-[var(--radius-control)] border border-line bg-elevated p-3">
                <dt className="text-[13px] text-muted">Valor de mercado</dt>
                <dd className="m-0 mt-1 text-[16px] font-semibold">
                  <NullableMetricCell value={detail.metrics.marketCapUsd} kind="compactUsd" />
                </dd>
              </div>
              <div className="rounded-[var(--radius-control)] border border-line bg-elevated p-3">
                <dt className="text-[13px] text-muted">Retorno 5 anos</dt>
                <dd className="m-0 mt-1 text-[16px] font-semibold">
                  <NullableMetricCell
                    value={detail.fiveYearOverview.totalReturnPct}
                    kind="percent"
                    colorBySign
                    showDirectionIcon
                  />
                </dd>
              </div>
            </dl>
          </section>

          {/* Qualitative Context Panel (Neutral Elevated Surface + Krypton Ice Cyan Badge) */}
          <section
            aria-label="Contexto qualitativo informativo"
            className="panel-elevated space-y-4 p-5"
          >
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="flex flex-wrap items-center gap-2.5">
                <h2 className="m-0 text-[18px] font-semibold text-ink">
                  Leitura contextual da ação
                </h2>
                {qualitativeMeta ? (
                  <span className="inline-flex items-center gap-1.5 rounded-[var(--radius-control)] border border-info/35 bg-info-tint px-2.5 py-1 text-[13px] font-medium text-info-text">
                    <Sparkles className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
                    <span>{qualitativeMeta.label}</span>
                  </span>
                ) : null}
              </div>
              <span className="tabular-nums-mono text-[13px] text-muted">
                Gerado em {formatIsoTimeBrt(detail.qualitativeContext.generatedAtUtc).dateTime}
              </span>
            </div>

            <div className="grid gap-4 lg:grid-cols-3">
              <div className="rounded-[var(--radius-control)] border border-line bg-surface p-4 space-y-2">
                <div className="flex items-center gap-2 text-[15px] font-semibold text-up">
                  <CheckCircle2 className="h-4 w-4 shrink-0" strokeWidth={1.5} aria-hidden="true" />
                  <span>Informações a favor</span>
                </div>
                <ul className="m-0 space-y-1.5 pl-4 text-[14px] leading-relaxed text-ink list-disc">
                  {detail.qualitativeContext.favorPoints.map((point) => (
                    <li key={point}>{point}</li>
                  ))}
                </ul>
              </div>

              <div className="rounded-[var(--radius-control)] border border-line bg-surface p-4 space-y-2">
                <div className="flex items-center gap-2 text-[15px] font-semibold text-warn">
                  <AlertCircle className="h-4 w-4 shrink-0" strokeWidth={1.5} aria-hidden="true" />
                  <span>Pontos de atenção</span>
                </div>
                <ul className="m-0 space-y-1.5 pl-4 text-[14px] leading-relaxed text-ink list-disc">
                  {detail.qualitativeContext.attentionPoints.map((point) => (
                    <li key={point}>{point}</li>
                  ))}
                </ul>
              </div>

              <div className="rounded-[var(--radius-control)] border border-line bg-surface p-4 space-y-2">
                <div className="flex items-center gap-2 text-[15px] font-semibold text-down-text">
                  <ShieldAlert className="h-4 w-4 shrink-0" strokeWidth={1.5} aria-hidden="true" />
                  <span>Informações de risco</span>
                </div>
                <ul className="m-0 space-y-1.5 pl-4 text-[14px] leading-relaxed text-ink list-disc">
                  {detail.qualitativeContext.riskPoints.map((point) => (
                    <li key={point}>{point}</li>
                  ))}
                </ul>
              </div>
            </div>

            <NonAdvisoryNotice
              variant="banner"
              message={
                detail.qualitativeContext.nonAdvisoryDisclaimer || detail.nonAdvisoryDisclaimer
              }
            />
          </section>

          {/* Detail Sub-Tabs: Earnings, Insiders, Dividends, Corporate News */}
          <section aria-label="Eventos e histórico da ação" className="space-y-4">
            <SlidingTabs
              items={DETAIL_TABS}
              activeId={activeTab}
              onChange={setActiveTab}
              ariaLabel="Abas de detalhamento da ação"
            />

            {activeTab === 'earnings' ? (
              <div className="panel-surface space-y-4 p-5">
                {detail.nextEarnings ? (
                  <div className="flex flex-wrap items-center justify-between gap-3 rounded-[var(--radius-control)] border border-info/35 bg-info-tint px-4 py-3 text-[14px]">
                    <div>
                      <span className="font-semibold text-info-text">Próximo balanço: </span>
                      <span className="tabular-nums-mono text-ink">
                        {formatIsoDatePtBr(detail.nextEarnings.reportDate)} (
                        {detail.nextEarnings.fiscalQuarter} · {detail.nextEarnings.releaseSession})
                      </span>
                    </div>
                    <div className="tabular-nums-mono text-[13px] text-ink">
                      EPS est.:{' '}
                      {detail.nextEarnings.epsEstimate
                        ? formatExactCurrency(detail.nextEarnings.epsEstimate, 'USD')
                        : '—'}
                    </div>
                  </div>
                ) : null}

                {detail.earningsHistory.length === 0 ? (
                  <p className="m-0 text-[14px] text-muted">
                    Nenhum balanço histórico registrado para {detail.instrument.ticker}.
                  </p>
                ) : (
                  <div className="overflow-x-auto">
                    <table className="w-full border-collapse text-left text-[13px]">
                      <thead className="border-b border-line text-muted">
                        <tr>
                          <th scope="col" className="px-3 py-2.5 font-medium">
                            Trimestre
                          </th>
                          <th scope="col" className="px-3 py-2.5 font-medium">
                            Data
                          </th>
                          <th scope="col" className="px-3 py-2.5 text-right font-medium">
                            EPS est.
                          </th>
                          <th scope="col" className="px-3 py-2.5 text-right font-medium">
                            EPS real
                          </th>
                          <th scope="col" className="px-3 py-2.5 text-right font-medium">
                            Surpresa EPS
                          </th>
                          <th scope="col" className="px-3 py-2.5 text-right font-medium">
                            Reação preço
                          </th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-line">
                        {detail.earningsHistory.map((ev) => (
                          <tr key={ev.id} className="hover:bg-elevated">
                            <td className="tabular-nums-mono px-3 py-2.5 font-semibold text-ink">
                              {ev.fiscalQuarter}
                            </td>
                            <td className="tabular-nums-mono px-3 py-2.5 text-muted">
                              {formatIsoDatePtBr(ev.reportDate)}
                            </td>
                            <td className="px-3 py-2.5 text-right">
                              <NullableMetricCell value={ev.epsEstimate} kind="usd" />
                            </td>
                            <td className="px-3 py-2.5 text-right">
                              <NullableMetricCell value={ev.epsActual} kind="usd" />
                            </td>
                            <td className="px-3 py-2.5 text-right">
                              <NullableMetricCell
                                value={ev.epsSurprisePct}
                                kind="percent"
                                colorBySign
                                showDirectionIcon
                              />
                            </td>
                            <td className="px-3 py-2.5 text-right">
                              <NullableMetricCell
                                value={ev.priceReactionPct}
                                kind="percent"
                                colorBySign
                                showDirectionIcon
                              />
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            ) : null}

            {activeTab === 'insiders' ? (
              <div className="panel-surface p-5">
                {detail.recentInsiders.length === 0 ? (
                  <p className="m-0 text-[14px] text-muted">
                    Sem movimentações recentes de insiders para {detail.instrument.ticker}.
                  </p>
                ) : (
                  <div className="overflow-x-auto">
                    <table className="w-full border-collapse text-left text-[13px]">
                      <thead className="border-b border-line text-muted">
                        <tr>
                          <th scope="col" className="px-3 py-2.5 font-medium">
                            Executivo
                          </th>
                          <th scope="col" className="px-3 py-2.5 font-medium">
                            Operação
                          </th>
                          <th scope="col" className="px-3 py-2.5 text-right font-medium">
                            Ações
                          </th>
                          <th scope="col" className="px-3 py-2.5 text-right font-medium">
                            Total USD
                          </th>
                          <th scope="col" className="px-3 py-2.5 text-right font-medium">
                            Data
                          </th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-line">
                        {detail.recentInsiders.map((trade) => (
                          <tr key={trade.id} className="hover:bg-elevated">
                            <td className="px-3 py-2.5">
                              <div className="font-medium text-ink">{trade.insiderName}</div>
                              <div className="text-muted">{trade.executiveRole}</div>
                            </td>
                            <td className="px-3 py-2.5">
                              <span
                                className={cn(
                                  'rounded-[var(--radius-control)] border px-2 py-0.5 font-medium',
                                  trade.transactionType === 'BUY'
                                    ? 'border-up/35 bg-action-tint text-up'
                                    : 'border-down/35 bg-elevated text-down-text',
                                )}
                              >
                                {trade.transactionType === 'BUY' ? 'Compra' : 'Venda'}
                              </span>
                            </td>
                            <td className="tabular-nums-mono px-3 py-2.5 text-right text-ink">
                              {formatExactDecimal(trade.sharesQuantity, { scale: 0 })}
                            </td>
                            <td className="px-3 py-2.5 text-right">
                              <NullableMetricCell
                                value={trade.totalValueUsd}
                                kind="usd"
                                className="font-semibold"
                              />
                            </td>
                            <td className="tabular-nums-mono px-3 py-2.5 text-right text-muted">
                              {formatIsoDatePtBr(trade.transactionDate)}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            ) : null}

            {activeTab === 'dividends' ? (
              <div className="panel-surface p-5">
                {dividendsQuery.isLoading ? (
                  <div className="t-skel space-y-2" aria-busy="true">
                    <div className="t-skel-skeleton h-12 rounded-[var(--radius-control)] bg-elevated" />
                  </div>
                ) : tickerDividends.length === 0 ? (
                  <p className="m-0 text-[14px] text-muted">
                    Nenhum dividendo recente registrado para {detail.instrument.ticker}.
                  </p>
                ) : (
                  <div className="overflow-x-auto">
                    <table className="w-full border-collapse text-left text-[13px]">
                      <thead className="border-b border-line text-muted">
                        <tr>
                          <th scope="col" className="px-3 py-2.5 font-medium">
                            Data ex-dividendo
                          </th>
                          <th scope="col" className="px-3 py-2.5 font-medium">
                            Pagamento
                          </th>
                          <th scope="col" className="px-3 py-2.5 text-right font-medium">
                            Valor/ação (USD)
                          </th>
                          <th scope="col" className="px-3 py-2.5 text-right font-medium">
                            Yield anual
                          </th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-line">
                        {tickerDividends.map((div) => (
                          <tr key={div.id} className="hover:bg-elevated">
                            <td className="tabular-nums-mono px-3 py-2.5 text-ink">
                              {formatIsoDatePtBr(div.exDividendDate)}
                            </td>
                            <td className="tabular-nums-mono px-3 py-2.5 text-muted">
                              {formatIsoDatePtBr(div.paymentDate)}
                            </td>
                            <td className="px-3 py-2.5 text-right">
                              <NullableMetricCell value={div.amountPerShareUsd} kind="usd" />
                            </td>
                            <td className="px-3 py-2.5 text-right">
                              <NullableMetricCell
                                value={div.annualizedYieldPct}
                                kind="percentUnsigned"
                                className="text-up"
                              />
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            ) : null}

            {activeTab === 'news' ? (
              <div className="panel-surface space-y-3 p-5">
                {detail.companyNews.length === 0 ? (
                  <p className="m-0 text-[14px] text-muted">
                    Nenhuma notícia corporativa recente para {detail.instrument.ticker}.
                  </p>
                ) : (
                  detail.companyNews.map((item) => (
                    <article
                      key={item.id}
                      className="space-y-1.5 border-b border-line pb-3 last:border-b-0 last:pb-0"
                    >
                      <div className="flex flex-wrap items-center justify-between gap-2 text-[13px] text-muted">
                        <span className="font-medium text-ink">{item.sourceName}</span>
                        <span className="tabular-nums-mono">
                          {formatIsoTimeBrt(item.publishedAtUtc).dateTime}
                        </span>
                      </div>
                      <SafeExternalLink href={item.externalUrl} showExternalHint>
                        {item.title}
                      </SafeExternalLink>
                      {item.summary ? (
                        <p className="m-0 text-[13px] text-muted">{item.summary}</p>
                      ) : null}
                    </article>
                  ))
                )}
              </div>
            ) : null}
          </section>
        </>
      ) : detailQuery.isLoading ? (
        <div className="t-skel space-y-4" aria-busy="true">
          <div className="t-skel-skeleton h-28 rounded-[var(--radius-panel)] bg-elevated" />
          <div className="t-skel-skeleton h-80 rounded-[var(--radius-panel)] bg-elevated" />
          <div className="t-skel-skeleton h-48 rounded-[var(--radius-panel)] bg-elevated" />
        </div>
      ) : null}

      <CompareStocksDrawer
        open={compareOpen}
        onClose={() => setCompareOpen(false)}
        initialTickers={[cleanSymbol]}
      />
    </div>
  );
}

export default StockDetailPage;
