import {
  CandlestickSeries,
  ColorType,
  HistogramSeries,
  LineSeries,
  createChart,
  type CandlestickData,
  type HistogramData,
  type IChartApi,
  type LineData,
  type Time,
  type UTCTimestamp,
} from 'lightweight-charts';
import { RotateCcw, Table2, X, ZoomIn, ZoomOut } from 'lucide-react';
import { useEffect, useId, useMemo, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { normalizeUnknownError } from '@/shared/api/problemDetail';
import type { CurrencyCode } from '@/shared/api/types';
import { NonAdvisoryNotice } from '@/shared/components/NonAdvisoryNotice';
import { ProblemDetailAlert } from '@/shared/components/ProblemDetailAlert';
import { StaleDataBadge } from '@/shared/components/StaleDataBadge';
import { cn } from '@/shared/utils/cn';
import { formatExactCurrency, formatExactDecimal } from '@/shared/utils/decimalFormat';
import { useRadarInlineChartQuery } from '../api/radarQueries';
import type {
  ChartOverlay,
  ChartTimeframe,
  RadarAssetRow,
} from '../api/radarTypes';

export interface QuickChartModalProps {
  symbol: string | null;
  assetContext?: RadarAssetRow | null;
  defaultOverlays?: ChartOverlay[];
  currency: CurrencyCode;
  timezone: string;
  onClose: () => void;
}

const TIMEFRAMES: ReadonlyArray<{ id: ChartTimeframe; label: string }> = [
  { id: '30m', label: '30m' },
  { id: '1h', label: '1h' },
  { id: '4h', label: '4h' },
  { id: '1d', label: 'Diário' },
  { id: '1w', label: 'Semanal' },
];

const TOGGLEABLE_OVERLAYS: ReadonlyArray<{ id: ChartOverlay; label: string }> = [
  { id: 'BOLLINGER', label: 'Bollinger' },
  { id: 'PIVOTS', label: 'Pivot Points' },
  { id: 'SUPERTREND', label: 'Supertrend' },
];

/**
 * Lightweight Charts v5 requires numeric UTCTimestamp (Unix epoch seconds) for intraday bars
 * (30m / 1h / 4h); epoch seconds also work uniformly for 1d and 1w bars without parse errors.
 */
function toUtcTimestamp(isoDateTime: string): UTCTimestamp {
  const millis = Date.parse(isoDateTime);
  if (Number.isFinite(millis)) {
    return Math.floor(millis / 1000) as UTCTimestamp;
  }
  return 0 as UTCTimestamp;
}

export function QuickChartModal({
  symbol,
  assetContext,
  defaultOverlays = [],
  currency,
  timezone,
  onClose,
}: QuickChartModalProps) {
  const titleId = useId();
  const dialogRef = useRef<HTMLDivElement>(null);
  const chartContainerRef = useRef<HTMLDivElement>(null);
  const chartRef = useRef<IChartApi | null>(null);

  const [timeframe, setTimeframe] = useState<ChartTimeframe>('4h');
  const [overlays, setOverlays] = useState<ChartOverlay[]>(defaultOverlays);
  const [showAccessibleTable, setShowAccessibleTable] = useState(false);

  const defaultOverlaysKey = defaultOverlays.join(',');

  useEffect(() => {
    if (symbol) {
      setTimeframe('4h');
      setOverlays(defaultOverlaysKey ? (defaultOverlaysKey.split(',') as ChartOverlay[]) : []);
      setShowAccessibleTable(false);
    }
  }, [symbol, defaultOverlaysKey]);

  const chartQuery = useRadarInlineChartQuery({
    symbol,
    timeframe,
    overlays,
    currency,
    limit: 150,
  });

  // Focus trap + ESC close
  useEffect(() => {
    if (!symbol) {
      return;
    }

    const previousActiveElement =
      document.activeElement instanceof HTMLElement ? document.activeElement : null;
    const dialog = dialogRef.current;
    const focusableSelector =
      'button:not([disabled]), [href], input:not([disabled]), select:not([disabled]), [tabindex]:not([tabindex="-1"])';

    dialog?.querySelector<HTMLElement>(focusableSelector)?.focus();

    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape') {
        event.preventDefault();
        onClose();
        return;
      }

      if (event.key === 'Tab' && dialog) {
        const focusables = Array.from(dialog.querySelectorAll<HTMLElement>(focusableSelector));
        if (focusables.length === 0) {
          return;
        }
        const first = focusables[0];
        const last = focusables[focusables.length - 1];
        if (event.shiftKey && document.activeElement === first) {
          event.preventDefault();
          last.focus();
        } else if (!event.shiftKey && document.activeElement === last) {
          event.preventDefault();
          first.focus();
        }
      }
    }

    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.removeEventListener('keydown', handleKeyDown);
      previousActiveElement?.focus();
    };
  }, [symbol, onClose]);

  const data = chartQuery.data;
  const visibleCandles = useMemo(() => (data?.candles ?? []).slice(-300), [data?.candles]);
  const latestCandle = visibleCandles[visibleCandles.length - 1];
  const latestRsi = data?.rsiSeries?.[data.rsiSeries.length - 1];
  const latestBollinger = data?.bollingerOverlay?.[data.bollingerOverlay.length - 1];

  // Lightweight Charts 5.3.0 addSeries (OHLCV + Volume 40% + Bollinger LineSeries + Pivot/Supertrend PriceLines)
  useEffect(() => {
    const container = chartContainerRef.current;
    if (!container || !data || visibleCandles.length === 0) {
      return;
    }

    const styles = getComputedStyle(document.documentElement);
    const bgSurface = styles.getPropertyValue('--bg-surface').trim() || '#10151f';
    const textMuted = styles.getPropertyValue('--muted').trim() || '#94a3b8';
    const lineColor = styles.getPropertyValue('--line').trim() || 'rgba(255, 255, 255, 0.08)';
    const upColor = styles.getPropertyValue('--sem-up').trim() || '#10b981';
    const downColor = styles.getPropertyValue('--sem-down').trim() || '#f43f5e';
    const infoColor = styles.getPropertyValue('--accent-info').trim() || '#38bdf8';
    const warnColor = styles.getPropertyValue('--sem-warn').trim() || '#f59e0b';

    const chart = createChart(container, {
      layout: {
        background: { type: ColorType.Solid, color: bgSurface },
        textColor: textMuted,
        fontFamily: 'JetBrains Mono Variable, JetBrains Mono, monospace',
      },
      grid: {
        vertLines: { color: lineColor },
        horzLines: { color: lineColor },
      },
      width: container.clientWidth || 720,
      height: 360,
      rightPriceScale: {
        borderColor: lineColor,
      },
      timeScale: {
        borderColor: lineColor,
        timeVisible: timeframe === '30m' || timeframe === '1h' || timeframe === '4h',
      },
    });
    chartRef.current = chart;

    const candleSeries = chart.addSeries(CandlestickSeries, {
      upColor,
      downColor,
      borderUpColor: upColor,
      borderDownColor: downColor,
      wickUpColor: upColor,
      wickDownColor: downColor,
    });

    const candleData: CandlestickData<Time>[] = visibleCandles.map((candle) => ({
      time: toUtcTimestamp(candle.openTime),
      open: Number.parseFloat(candle.open),
      high: Number.parseFloat(candle.high),
      low: Number.parseFloat(candle.low),
      close: Number.parseFloat(candle.close),
    }));
    candleSeries.setData(candleData);

    const volumeSeries = chart.addSeries(HistogramSeries, {
      priceFormat: { type: 'volume' },
      priceScaleId: 'volume',
    });
    chart.priceScale('volume').applyOptions({
      scaleMargins: { top: 0.78, bottom: 0 },
    });

    const volumeData: HistogramData<Time>[] = visibleCandles.map((candle) => {
      const isUp = Number.parseFloat(candle.close) >= Number.parseFloat(candle.open);
      return {
        time: toUtcTimestamp(candle.openTime),
        value: Number.parseFloat(candle.volume),
        color: isUp ? 'rgba(16, 185, 129, 0.4)' : 'rgba(244, 63, 94, 0.4)',
      };
    });
    volumeSeries.setData(volumeData);

    // Bollinger Bands overlay (3 LineSeries on Pane 0)
    if (overlays.includes('BOLLINGER') && data.bollingerOverlay && data.bollingerOverlay.length > 0) {
      const upperSeries = chart.addSeries(LineSeries, {
        color: infoColor,
        lineWidth: 1,
      });
      const middleSeries = chart.addSeries(LineSeries, {
        color: textMuted,
        lineWidth: 1,
      });
      const lowerSeries = chart.addSeries(LineSeries, {
        color: infoColor,
        lineWidth: 1,
      });

      const upperData: LineData<Time>[] = [];
      const middleData: LineData<Time>[] = [];
      const lowerData: LineData<Time>[] = [];

      for (const point of data.bollingerOverlay) {
        const ts = toUtcTimestamp(point.time);
        if (point.upper !== null) {
          upperData.push({ time: ts, value: Number.parseFloat(point.upper) });
        }
        if (point.middle !== null) {
          middleData.push({ time: ts, value: Number.parseFloat(point.middle) });
        }
        if (point.lower !== null) {
          lowerData.push({ time: ts, value: Number.parseFloat(point.lower) });
        }
      }

      upperSeries.setData(upperData);
      middleSeries.setData(middleData);
      lowerSeries.setData(lowerData);
    }

    // Pivot Points overlay price lines when context has pivot levels
    if (overlays.includes('PIVOTS') && assetContext && typeof candleSeries.createPriceLine === 'function') {
      const levels: Array<{ title: string; raw?: string | null; color: string }> = [
        { title: 'R2', raw: assetContext.resistance2, color: downColor },
        { title: 'R1', raw: assetContext.resistance1, color: downColor },
        { title: 'PP', raw: assetContext.pivotPoint, color: infoColor },
        { title: 'S1', raw: assetContext.support1, color: upColor },
        { title: 'S2', raw: assetContext.support2, color: upColor },
      ];
      for (const level of levels) {
        if (level.raw) {
          candleSeries.createPriceLine({
            price: Number.parseFloat(level.raw),
            color: level.color,
            lineWidth: 1,
            lineStyle: 2,
            axisLabelVisible: true,
            title: level.title,
          });
        }
      }
    }

    // Supertrend flip price line when context has supertrend level
    if (overlays.includes('SUPERTREND') && assetContext && typeof candleSeries.createPriceLine === 'function') {
      const flipRaw =
        timeframe === '1h'
          ? assetContext.supertrend1hFlipPrice
          : timeframe === '4h'
            ? assetContext.supertrend4hFlipPrice
            : timeframe === '1w'
              ? assetContext.supertrend1wFlipPrice
              : assetContext.supertrend1dFlipPrice;
      if (flipRaw) {
        candleSeries.createPriceLine({
          price: Number.parseFloat(flipRaw),
          color: warnColor,
          lineWidth: 2,
          lineStyle: 0,
          axisLabelVisible: true,
          title: 'Supertrend',
        });
      }
    }

    chart.timeScale().fitContent();

    const resizeObserver = new ResizeObserver((entries) => {
      for (const entry of entries) {
        if (entry.contentRect.width > 0) {
          chart.applyOptions({ width: Math.floor(entry.contentRect.width) });
        }
      }
    });
    resizeObserver.observe(container);

    return () => {
      resizeObserver.disconnect();
      chart.remove();
      chartRef.current = null;
    };
  }, [assetContext, data, overlays, timeframe, visibleCandles]);

  if (!symbol) {
    return null;
  }

  const decimalPlaces = data?.priceDecimalPlaces ?? assetContext?.priceDecimalPlaces ?? 2;

  function toggleOverlay(overlay: ChartOverlay) {
    setOverlays((prev) =>
      prev.includes(overlay) ? prev.filter((item) => item !== overlay) : [...prev, overlay],
    );
  }

  function handleZoom(direction: 'in' | 'out') {
    const chart = chartRef.current;
    if (!chart) {
      return;
    }
    const range = chart.timeScale().getVisibleLogicalRange();
    if (!range) {
      return;
    }
    const span = range.to - range.from;
    const delta = direction === 'in' ? span * 0.2 : -span * 0.25;
    chart.timeScale().setVisibleLogicalRange({
      from: range.from + delta / 2,
      to: range.to - delta / 2,
    });
  }

  const modalNode = (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-canvas/80 p-3 sm:p-5"
      onClick={(event) => {
        if (event.target === event.currentTarget) {
          onClose();
        }
      }}
    >
      <div
        ref={dialogRef}
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        className="t-modal is-open flex max-h-[92vh] w-full max-w-4xl flex-col overflow-hidden rounded-[var(--radius-overlay)] border border-line-strong bg-elevated shadow-2xl"
      >
        {/* Header */}
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-line bg-surface px-5 py-4">
          <div className="flex flex-wrap items-center gap-3">
            <h2 id={titleId} className="m-0 text-[18px] font-semibold tracking-[-0.015em] text-ink">
              {data?.name ?? assetContext?.name ?? symbol}{' '}
              <span className="font-mono text-muted">
                ({symbol}/{data?.currency ?? currency})
              </span>
            </h2>
            {data?.rank ?? assetContext?.rank ? (
              <span className="tabular-nums-mono rounded-[var(--radius-control)] border border-line-strong bg-elevated px-2 py-0.5 text-[13px] text-muted">
                Rank #{data?.rank ?? assetContext?.rank}
              </span>
            ) : null}
            {data ? (
              <StaleDataBadge
                status={data.dataStatus}
                stale={data.stale}
                asOf={data.asOf}
                timezone={timezone}
              />
            ) : null}
          </div>

          <button
            type="button"
            onClick={onClose}
            aria-label="Fechar gráfico rápido"
            className="inline-flex h-9 w-9 items-center justify-center rounded-[var(--radius-control)] border border-transparent text-muted transition-colors hover:border-line-strong hover:bg-elevated hover:text-ink"
          >
            <X className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
          </button>
        </div>

        {/* Controls Bar: Timeframes + Overlays + Zoom */}
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-line bg-surface/60 px-5 py-3">
          <div className="flex flex-wrap items-center gap-2">
            <div
              role="group"
              aria-label="Selecionar tempo gráfico"
              className="inline-flex items-center gap-1 rounded-[var(--radius-control)] border border-line bg-surface p-1"
            >
              {TIMEFRAMES.map((tf) => {
                const active = timeframe === tf.id;
                return (
                  <button
                    key={tf.id}
                    type="button"
                    aria-pressed={active}
                    onClick={() => setTimeframe(tf.id)}
                    className={cn(
                      'min-h-[32px] rounded-[var(--radius-control)] px-2.5 text-[13px] font-medium transition-colors',
                      active
                        ? 'bg-action-strong text-action-ink font-semibold'
                        : 'text-muted hover:bg-elevated hover:text-ink',
                    )}
                  >
                    {tf.label}
                  </button>
                );
              })}
            </div>

            <div className="flex flex-wrap items-center gap-1.5" role="group" aria-label="Sobreposições técnicas">
              {TOGGLEABLE_OVERLAYS.map((ov) => {
                const active = overlays.includes(ov.id);
                return (
                  <button
                    key={ov.id}
                    type="button"
                    aria-pressed={active}
                    onClick={() => toggleOverlay(ov.id)}
                    className={cn(
                      'min-h-[34px] rounded-[var(--radius-control)] border px-2.5 text-[13px] font-medium transition-colors',
                      active
                        ? 'border-info/50 bg-info-tint text-info-text'
                        : 'border-line-strong bg-elevated text-muted hover:text-ink',
                    )}
                  >
                    {ov.label}
                  </button>
                );
              })}
            </div>
          </div>

          <div className="flex items-center gap-1.5">
            <button
              type="button"
              onClick={() => handleZoom('in')}
              className="btn btn--secondary min-h-[34px] px-2.5"
              aria-label="Aproximar gráfico"
            >
              <ZoomIn className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            </button>
            <button
              type="button"
              onClick={() => handleZoom('out')}
              className="btn btn--secondary min-h-[34px] px-2.5"
              aria-label="Afastar gráfico"
            >
              <ZoomOut className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            </button>
            <button
              type="button"
              onClick={() => chartRef.current?.timeScale().fitContent()}
              className="btn btn--secondary min-h-[34px] px-2.5"
              aria-label="Redefinir zoom"
            >
              <RotateCcw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            </button>
            <button
              type="button"
              onClick={() => setShowAccessibleTable((prev) => !prev)}
              aria-pressed={showAccessibleTable}
              className="btn btn--secondary min-h-[34px] px-3 text-[13px]"
            >
              <Table2 className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
              <span>{showAccessibleTable ? 'Ocultar OHLC' : 'Dados OHLC'}</span>
            </button>
          </div>
        </div>

        {/* Chart & Overlays Content */}
        <div className="flex-1 space-y-4 overflow-y-auto p-5">
          {chartQuery.isLoading ? (
            <div className="t-skel h-[360px] w-full rounded-[var(--radius-panel)] bg-surface p-4" aria-busy="true">
              <div className="t-skel-skeleton h-full w-full rounded-[var(--radius-control)] bg-elevated" />
            </div>
          ) : chartQuery.isError ? (
            <ProblemDetailAlert problem={normalizeUnknownError(chartQuery.error)} />
          ) : visibleCandles.length === 0 ? (
            <div className="flex h-[320px] items-center justify-center rounded-[var(--radius-panel)] border border-line bg-surface p-6 text-center text-[14px] text-muted">
              Sem candles OHLCV disponíveis para {symbol}/{currency} no período {timeframe}.
            </div>
          ) : (
            <div className="space-y-3">
              {/* Technical summary strip: Close + RSI-14 / RSI-MA + Bollinger / Pivots / Supertrend */}
              <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-4">
                <div className="rounded-[var(--radius-control)] border border-line bg-surface px-3 py-2">
                  <div className="text-[13px] text-muted">Último fechamento</div>
                  <div className="tabular-nums-mono text-[15px] font-semibold text-ink">
                    {formatExactCurrency(latestCandle?.close, currency, { scale: decimalPlaces })}
                  </div>
                </div>
                <div className="rounded-[var(--radius-control)] border border-line bg-surface px-3 py-2">
                  <div className="text-[13px] text-muted">RSI (14) · Média</div>
                  <div className="tabular-nums-mono text-[15px] font-semibold text-ink">
                    {formatExactDecimal(latestRsi?.rsi, { scale: 2 })} ·{' '}
                    <span className="text-muted">
                      {formatExactDecimal(latestRsi?.rsiMa, { scale: 2 })}
                    </span>
                  </div>
                </div>
                {overlays.includes('BOLLINGER') && latestBollinger ? (
                  <div className="rounded-[var(--radius-control)] border border-info/35 bg-surface px-3 py-2 sm:col-span-2">
                    <div className="text-[13px] text-info-text">Bandas de Bollinger (20, 2σ)</div>
                    <div className="tabular-nums-mono text-[13px] text-ink">
                      Sup: {formatExactCurrency(latestBollinger.upper, currency, { scale: decimalPlaces })} · Méd:{' '}
                      {formatExactCurrency(latestBollinger.middle, currency, { scale: decimalPlaces })} · Inf:{' '}
                      {formatExactCurrency(latestBollinger.lower, currency, { scale: decimalPlaces })}
                    </div>
                  </div>
                ) : (
                  <div className="rounded-[var(--radius-control)] border border-line bg-surface px-3 py-2 sm:col-span-2">
                    <div className="text-[13px] text-muted">Sobreposições ativas</div>
                    <div className="font-mono text-[13px] text-ink">
                      {overlays.length > 0 ? overlays.join(' · ') : 'OHLCV + Volume + RSI-14'}
                    </div>
                  </div>
                )}
              </div>

              <div
                ref={chartContainerRef}
                data-testid="quick-chart-canvas"
                aria-label={`Gráfico OHLCV de ${symbol} no período ${timeframe}`}
                className="min-h-[360px] w-full overflow-hidden rounded-[var(--radius-panel)] border border-line bg-surface"
              />

              {showAccessibleTable ? (
                <div className="max-h-56 overflow-auto rounded-[var(--radius-panel)] border border-line bg-surface">
                  <table className="w-full border-collapse text-[13px]">
                    <thead className="sticky top-0 bg-surface text-muted">
                      <tr className="border-b border-line">
                        <th scope="col" className="px-3 py-2 text-left font-medium">Período (UTC)</th>
                        <th scope="col" className="px-3 py-2 text-right font-medium">Abertura</th>
                        <th scope="col" className="px-3 py-2 text-right font-medium">Máxima</th>
                        <th scope="col" className="px-3 py-2 text-right font-medium">Mínima</th>
                        <th scope="col" className="px-3 py-2 text-right font-medium">Fechamento</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-line tabular-nums-mono">
                      {visibleCandles.slice(-15).reverse().map((candle) => (
                        <tr key={candle.openTime} className="hover:bg-elevated">
                          <td className="px-3 py-1.5 text-left text-muted">{candle.openTime}</td>
                          <td className="px-3 py-1.5 text-right text-ink">
                            {formatExactDecimal(candle.open, { scale: decimalPlaces })}
                          </td>
                          <td className="px-3 py-1.5 text-right text-ink">
                            {formatExactDecimal(candle.high, { scale: decimalPlaces })}
                          </td>
                          <td className="px-3 py-1.5 text-right text-ink">
                            {formatExactDecimal(candle.low, { scale: decimalPlaces })}
                          </td>
                          <td className="px-3 py-1.5 text-right text-ink">
                            {formatExactDecimal(candle.close, { scale: decimalPlaces })}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              ) : null}
            </div>
          )}

          <NonAdvisoryNotice
            variant="inline"
            message={data?.nonAdvisoryNotice}
            className="w-full"
          />
        </div>
      </div>
    </div>
  );

  return createPortal(modalNode, document.body);
}
