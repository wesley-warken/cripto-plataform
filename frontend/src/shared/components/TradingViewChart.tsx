import {
  CandlestickSeries,
  ColorType,
  HistogramSeries,
  createChart,
  type CandlestickData,
  type HistogramData,
  type IChartApi,
  type Time,
} from 'lightweight-charts';
import { Maximize2, Minimize2, RotateCcw, Table2, ZoomIn, ZoomOut } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import type { CurrencyCode, DecimalString } from '@/shared/api/types';
import { cn } from '@/shared/utils/cn';
import { formatExactCurrency, formatExactDecimal } from '@/shared/utils/decimalFormat';

export interface OhlcCandlePoint {
  time: string;
  open: DecimalString;
  high: DecimalString;
  low: DecimalString;
  close: DecimalString;
  volume?: DecimalString;
}

export interface TradingViewChartProps {
  title: string;
  symbol: string;
  currency?: CurrencyCode;
  candles: OhlcCandlePoint[];
  loading?: boolean;
  height?: number;
  className?: string;
}

const MAX_VISIBLE_CANDLES = 500;

export function TradingViewChart({
  title,
  symbol,
  currency = 'USD',
  candles,
  loading = false,
  height = 380,
  className,
}: TradingViewChartProps) {
  const containerRef = useRef<HTMLDivElement>(null);
  const chartRef = useRef<IChartApi | null>(null);
  const [isFullscreen, setIsFullscreen] = useState(false);
  const [showAccessibleTable, setShowAccessibleTable] = useState(false);

  const visibleCandles = candles.slice(-MAX_VISIBLE_CANDLES);
  const latestCandle = visibleCandles[visibleCandles.length - 1];

  useEffect(() => {
    if (!isFullscreen) {
      return;
    }
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        setIsFullscreen(false);
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isFullscreen]);

  useEffect(() => {
    const container = containerRef.current;
    if (!container || loading || visibleCandles.length === 0) {
      return;
    }

    const styles = getComputedStyle(document.documentElement);
    const bgSurface = styles.getPropertyValue('--bg-surface').trim() || '#10151f';
    const textMuted = styles.getPropertyValue('--muted').trim() || '#94a3b8';
    const lineColor = styles.getPropertyValue('--line').trim() || 'rgba(255, 255, 255, 0.08)';
    const upColor = styles.getPropertyValue('--sem-up').trim() || '#10b981';
    const downColor = styles.getPropertyValue('--sem-down').trim() || '#f43f5e';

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
      width: container.clientWidth || 640,
      height: isFullscreen ? Math.max(480, window.innerHeight - 160) : height,
      rightPriceScale: {
        borderColor: lineColor,
      },
      timeScale: {
        borderColor: lineColor,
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

    const candleData: CandlestickData<Time>[] = visibleCandles.map((point) => ({
      time: point.time as Time,
      open: Number.parseFloat(point.open),
      high: Number.parseFloat(point.high),
      low: Number.parseFloat(point.low),
      close: Number.parseFloat(point.close),
    }));
    candleSeries.setData(candleData);

    const hasVolume = visibleCandles.some((point) => point.volume !== undefined);
    if (hasVolume) {
      const volumeSeries = chart.addSeries(HistogramSeries, {
        priceFormat: { type: 'volume' },
        priceScaleId: 'volume',
      });
      chart.priceScale('volume').applyOptions({
        scaleMargins: { top: 0.78, bottom: 0 },
      });

      const volumeData: HistogramData<Time>[] = visibleCandles.map((point) => {
        const isUp = Number.parseFloat(point.close) >= Number.parseFloat(point.open);
        return {
          time: point.time as Time,
          value: point.volume ? Number.parseFloat(point.volume) : 0,
          color: isUp ? 'rgba(16, 185, 129, 0.4)' : 'rgba(244, 63, 94, 0.4)',
        };
      });
      volumeSeries.setData(volumeData);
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
  }, [height, isFullscreen, loading, visibleCandles]);

  const handleZoom = (direction: 'in' | 'out') => {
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
  };

  const handleReset = () => {
    chartRef.current?.timeScale().fitContent();
  };

  return (
    <section
      aria-label={`Gráfico OHLC de ${symbol}`}
      className={cn(
        'panel-surface flex flex-col overflow-hidden',
        isFullscreen && 'fixed inset-4 z-50 bg-surface',
        className,
      )}
    >
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-line px-4 py-3">
        <div className="flex flex-wrap items-baseline gap-3">
          <h2 className="m-0 text-[18px] font-semibold tracking-[-0.015em] text-ink">
            {title}
          </h2>
          <span className="tabular-nums-mono text-[13px] text-muted">
            {symbol}/{currency}
          </span>
          {latestCandle ? (
            <span className="tabular-nums-mono text-[13px] text-ink">
              Fechamento: {formatExactCurrency(latestCandle.close, currency)}
            </span>
          ) : null}
        </div>

        <div className="flex flex-wrap items-center gap-1.5">
          <button
            type="button"
            onClick={() => handleZoom('in')}
            className="btn btn--secondary min-h-[36px] px-2.5"
            aria-label="Aproximar gráfico"
          >
            <ZoomIn className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
          </button>
          <button
            type="button"
            onClick={() => handleZoom('out')}
            className="btn btn--secondary min-h-[36px] px-2.5"
            aria-label="Afastar gráfico"
          >
            <ZoomOut className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
          </button>
          <button
            type="button"
            onClick={handleReset}
            className="btn btn--secondary min-h-[36px] px-2.5"
            aria-label="Redefinir zoom"
          >
            <RotateCcw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
          </button>
          <button
            type="button"
            onClick={() => setShowAccessibleTable((prev) => !prev)}
            className="btn btn--secondary min-h-[36px] px-3"
            aria-pressed={showAccessibleTable}
          >
            <Table2 className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            <span>{showAccessibleTable ? 'Ocultar tabela' : 'Dados OHLC'}</span>
          </button>
          <button
            type="button"
            onClick={() => setIsFullscreen((prev) => !prev)}
            className="btn btn--secondary min-h-[36px] px-3"
            aria-label={isFullscreen ? 'Sair da tela cheia' : 'Expandir gráfico em tela cheia'}
          >
            {isFullscreen ? (
              <Minimize2 className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            ) : (
              <Maximize2 className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            )}
            <span>{isFullscreen ? 'Sair' : 'Tela cheia'}</span>
          </button>
        </div>
      </div>

      {loading ? (
        <div
          className="t-skel flex items-center justify-center p-4"
          style={{ height }}
          aria-busy="true"
        >
          <div className="t-skel-skeleton h-full w-full rounded-[var(--radius-control)] bg-elevated" />
        </div>
      ) : visibleCandles.length === 0 ? (
        <div
          className="flex items-center justify-center px-6 text-center text-[14px] text-muted"
          style={{ height }}
        >
          Sem candles OHLC disponíveis para {symbol}/{currency} nesta janela.
        </div>
      ) : (
        <div ref={containerRef} className="w-full" style={{ minHeight: height }} />
      )}

      {showAccessibleTable && visibleCandles.length > 0 ? (
        <div className="max-h-60 overflow-auto border-t border-line">
          <table className="w-full border-collapse text-[13px]">
            <thead className="sticky top-0 bg-surface text-muted">
              <tr className="border-b border-line">
                <th scope="col" className="px-4 py-2 text-left font-medium">
                  Período
                </th>
                <th scope="col" className="px-4 py-2 text-right font-medium">
                  Abertura
                </th>
                <th scope="col" className="px-4 py-2 text-right font-medium">
                  Máxima
                </th>
                <th scope="col" className="px-4 py-2 text-right font-medium">
                  Mínima
                </th>
                <th scope="col" className="px-4 py-2 text-right font-medium">
                  Fechamento
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-line tabular-nums-mono">
              {visibleCandles.slice(-20).reverse().map((row) => (
                <tr key={row.time} className="hover:bg-elevated">
                  <td className="px-4 py-2 text-left text-muted">{row.time}</td>
                  <td className="px-4 py-2 text-right text-ink">{formatExactDecimal(row.open)}</td>
                  <td className="px-4 py-2 text-right text-ink">{formatExactDecimal(row.high)}</td>
                  <td className="px-4 py-2 text-right text-ink">{formatExactDecimal(row.low)}</td>
                  <td className="px-4 py-2 text-right text-ink">{formatExactDecimal(row.close)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : null}
    </section>
  );
}
