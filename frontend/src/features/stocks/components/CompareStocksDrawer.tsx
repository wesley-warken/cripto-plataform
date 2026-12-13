import { GitCompareArrows, Plus, X } from 'lucide-react';
import { useState } from 'react';
import { Link } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { normalizeUnknownError } from '@/shared/api/problemDetail';
import type { ProblemDetail } from '@/shared/api/types';
import { ProblemDetailAlert } from '@/shared/components/ProblemDetailAlert';
import { useCompareStocksQuery } from '../api/stocksQueries';
import type { ChartRange } from '../api/stocksTypes';
import { NullableMetricCell } from './NullableMetricCell';
import { SlideOverDrawer } from './SlideOverDrawer';
import { SlidingTabs } from './SlidingTabs';
import { buildStockDetailRoute } from './stocksFormatters';

const RANGE_TABS: ReadonlyArray<{ id: ChartRange; label: string }> = [
  { id: 'ONE_MONTH', label: '1M' },
  { id: 'SIX_MONTHS', label: '6M' },
  { id: 'ONE_YEAR', label: '1A' },
  { id: 'FIVE_YEARS', label: '5A' },
];

export interface CompareStocksDrawerProps {
  open: boolean;
  onClose: () => void;
  initialTickers?: string[];
}

export function CompareStocksDrawer({
  open,
  onClose,
  initialTickers = ['NVDA', 'AAPL'],
}: CompareStocksDrawerProps) {
  const { currency } = useCurrency();
  const [tickers, setTickers] = useState<string[]>(initialTickers.slice(0, 3));
  const [inputTicker, setInputTicker] = useState('');
  const [range, setRange] = useState<ChartRange>('ONE_YEAR');
  const [validationProblem, setValidationProblem] = useState<ProblemDetail | null>(null);
  const [shakeKey, setShakeKey] = useState(0);

  const compareQuery = useCompareStocksQuery(open ? tickers : [], range);

  const handleAddTicker = () => {
    const clean = inputTicker.trim().toUpperCase();
    if (!clean) {
      return;
    }
    if (tickers.includes(clean)) {
      setValidationProblem({
        type: 'about:blank',
        title: 'Ticker duplicado',
        status: 422,
        detail: `${clean} já está selecionado na comparação atual.`,
        code: 'DUPLICATE_TICKER_IN_COMPARE',
        timestamp: new Date().toISOString(),
        traceId: 'client-compare-dup',
      });
      setShakeKey((k) => k + 1);
      return;
    }
    if (tickers.length >= 3) {
      setValidationProblem({
        type: 'about:blank',
        title: 'Limite máximo de comparação atingido',
        status: 422,
        detail: 'É permitido comparar no máximo 3 ações americanas simultaneamente.',
        code: 'COMPARE_LIMIT_EXCEEDED',
        timestamp: new Date().toISOString(),
        traceId: 'client-compare-limit',
      });
      setShakeKey((k) => k + 1);
      return;
    }
    setValidationProblem(null);
    setTickers((prev) => [...prev, clean]);
    setInputTicker('');
  };

  const handleRemoveTicker = (symbol: string) => {
    setValidationProblem(null);
    setTickers((prev) => prev.filter((item) => item !== symbol));
  };

  return (
    <SlideOverDrawer
      open={open}
      title="Comparar ações americanas"
      subtitle="Compare de 1 a no máximo 3 ações distintas lado a lado (retorno normalizado e indicadores)."
      onClose={onClose}
    >
      <div className="space-y-4">
        <div className="flex flex-wrap items-center gap-2">
          <input
            type="text"
            aria-label="Adicionar ticker para comparação"
            value={inputTicker}
            onChange={(event) => setInputTicker(event.target.value.toUpperCase())}
            onKeyDown={(event) => {
              if (event.key === 'Enter') {
                event.preventDefault();
                handleAddTicker();
              }
            }}
            placeholder="Ex.: MSFT"
            className="tabular-nums-mono min-h-[40px] w-[140px] rounded-[var(--radius-control)] border border-line-strong bg-elevated px-3 text-[14px] text-ink"
          />
          <button
            type="button"
            onClick={handleAddTicker}
            className="btn btn--primary min-h-[40px] px-3"
          >
            <Plus className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            <span>Adicionar ação</span>
          </button>

          <SlidingTabs
            items={RANGE_TABS}
            activeId={range}
            onChange={setRange}
            ariaLabel="Janela da comparação"
            compact
            className="ml-auto w-auto pb-0"
          />
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {tickers.map((symbol) => (
            <span
              key={symbol}
              className="tabular-nums-mono inline-flex items-center gap-1.5 rounded-[var(--radius-control)] border border-action/40 bg-action-tint px-2.5 py-1 text-[13px] font-semibold text-action-strong"
            >
              <span>{symbol}</span>
              <button
                type="button"
                onClick={() => handleRemoveTicker(symbol)}
                aria-label={`Remover ${symbol} da comparação`}
                className="inline-flex h-5 w-5 items-center justify-center rounded-[var(--radius-control)] hover:bg-surface"
              >
                <X className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
              </button>
            </span>
          ))}
        </div>

        {validationProblem ? (
          <ProblemDetailAlert
            problem={validationProblem}
            shakeKey={shakeKey}
            onDismiss={() => setValidationProblem(null)}
          />
        ) : null}

        {compareQuery.isError ? (
          <ProblemDetailAlert problem={normalizeUnknownError(compareQuery.error)} />
        ) : tickers.length === 0 ? (
          <div className="panel-elevated flex flex-col items-center gap-2 p-8 text-center text-[14px] text-muted">
            <GitCompareArrows className="h-6 w-6" strokeWidth={1.5} aria-hidden="true" />
            <p className="m-0">Adicione de 1 a 3 tickers americanos para iniciar a comparação.</p>
          </div>
        ) : compareQuery.isLoading ? (
          <div className="t-skel space-y-2" aria-busy="true">
            <div className="t-skel-skeleton h-40 rounded-[var(--radius-panel)] bg-elevated" />
          </div>
        ) : compareQuery.data ? (
          <div className="space-y-4">
            {/* Normalized Return Summary */}
            <div className="grid gap-3 sm:grid-cols-3">
              {compareQuery.data.normalizedSeries.map((series) => {
                const lastPoint = series.points[series.points.length - 1];
                return (
                  <div
                    key={series.ticker}
                    className="rounded-[var(--radius-control)] border border-line bg-elevated p-3"
                  >
                    <Link
                      to={buildStockDetailRoute(series.ticker, currency)}
                      onClick={onClose}
                      className="tabular-nums-mono text-[14px] font-semibold text-action-strong hover:underline"
                    >
                      {series.ticker}
                    </Link>
                    <div className="truncate text-[13px] text-muted">{series.companyName}</div>
                    <div className="mt-1.5">
                      <NullableMetricCell
                        value={lastPoint?.normalizedReturnPct ?? null}
                        kind="percent"
                        colorBySign
                        showDirectionIcon
                        className="text-[16px] font-semibold"
                      />
                    </div>
                  </div>
                );
              })}
            </div>

            {/* Side-by-Side Metrics Table */}
            <div className="overflow-x-auto rounded-[var(--radius-panel)] border border-line bg-elevated">
              <table className="w-full border-collapse text-left text-[13px]">
                <thead className="border-b border-line bg-surface text-muted">
                  <tr>
                    <th scope="col" className="px-3 py-2.5 font-medium">
                      Indicador
                    </th>
                    {compareQuery.data.sideBySideMetrics.map((m) => (
                      <th
                        key={m.ticker}
                        scope="col"
                        className="tabular-nums-mono px-3 py-2.5 text-right font-semibold text-ink"
                      >
                        {m.ticker}
                      </th>
                    ))}
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  <tr>
                    <td className="px-3 py-2 text-muted">Preço (USD)</td>
                    {compareQuery.data.sideBySideMetrics.map((m) => (
                      <td key={`${m.ticker}-price`} className="px-3 py-2 text-right">
                        <NullableMetricCell value={m.priceUsd} kind="usd" />
                      </td>
                    ))}
                  </tr>
                  <tr>
                    <td className="px-3 py-2 text-muted">Var. dia</td>
                    {compareQuery.data.sideBySideMetrics.map((m) => (
                      <td key={`${m.ticker}-chg`} className="px-3 py-2 text-right">
                        <NullableMetricCell value={m.dailyChangePct} kind="percent" colorBySign />
                      </td>
                    ))}
                  </tr>
                  <tr>
                    <td className="px-3 py-2 text-muted">P/L</td>
                    {compareQuery.data.sideBySideMetrics.map((m) => (
                      <td key={`${m.ticker}-pe`} className="px-3 py-2 text-right">
                        <NullableMetricCell value={m.peRatio} kind="decimal" />
                      </td>
                    ))}
                  </tr>
                  <tr>
                    <td className="px-3 py-2 text-muted">ROE</td>
                    {compareQuery.data.sideBySideMetrics.map((m) => (
                      <td key={`${m.ticker}-roe`} className="px-3 py-2 text-right">
                        <NullableMetricCell value={m.roePct} kind="percentUnsigned" />
                      </td>
                    ))}
                  </tr>
                  <tr>
                    <td className="px-3 py-2 text-muted">RSI 14</td>
                    {compareQuery.data.sideBySideMetrics.map((m) => (
                      <td key={`${m.ticker}-rsi`} className="px-3 py-2 text-right">
                        <NullableMetricCell value={m.rsi14} kind="decimal" />
                      </td>
                    ))}
                  </tr>
                  <tr>
                    <td className="px-3 py-2 text-muted">Valor mercado</td>
                    {compareQuery.data.sideBySideMetrics.map((m) => (
                      <td key={`${m.ticker}-mc`} className="px-3 py-2 text-right">
                        <NullableMetricCell value={m.marketCapUsd} kind="compactUsd" />
                      </td>
                    ))}
                  </tr>
                </tbody>
              </table>
            </div>
          </div>
        ) : null}
      </div>
    </SlideOverDrawer>
  );
}
