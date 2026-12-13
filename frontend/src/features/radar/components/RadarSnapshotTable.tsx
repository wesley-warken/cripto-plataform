import type { ColumnDef, OnChangeFn, SortingState } from '@tanstack/react-table';
import { AlertTriangle, RotateCcw, Star } from 'lucide-react';
import { useMemo } from 'react';
import type { CurrencyCode, ProblemDetail } from '@/shared/api/types';
import { DataTable, type DataTablePagination } from '@/shared/components/DataTable';
import ClickSpark from '@/shared/components/reactbits/ClickSpark';
import { cn } from '@/shared/utils/cn';
import { formatExactCurrency, formatExactDecimal } from '@/shared/utils/decimalFormat';
import {
  getRadarTabDefinition,
  type EmptyReason,
  type RadarAssetRow,
  type RadarViewId,
} from '../api/radarTypes';
import {
  AttentionRatioBadge,
  OscillatorStatusBadge,
  PivotLevelCopyCell,
  RelativePositionBadge,
  RsiValueBadge,
  SignedDirectionBadge,
  SignedPercentValue,
  SupertrendCell,
  TrendBadge,
} from './RadarBadges';

export interface RadarSnapshotTableProps {
  viewId: RadarViewId;
  rows: RadarAssetRow[];
  currency: CurrencyCode;
  loading: boolean;
  error: ProblemDetail | null;
  sorting: SortingState;
  onSortingChange: OnChangeFn<SortingState>;
  pagination: DataTablePagination;
  onRowClick: (row: RadarAssetRow) => void;
  onToggleFavorite: (symbol: string, nextFavorited: boolean) => void;
  togglingSymbol: string | null;
  contradictoryFiltersDetected: boolean;
  emptyReason?: EmptyReason;
  favoritesOnly: boolean;
  onClearFilters: () => void;
  onShowAllAssets: () => void;
}

function buildViewSpecificColumns(
  viewId: RadarViewId,
  currency: CurrencyCode,
): ColumnDef<RadarAssetRow, unknown>[] {
  switch (viewId) {
    case 'btc-alt':
      return [
        {
          id: 'btcRel1h',
          header: 'vs BTC 1h',
          accessorKey: 'btcRel1h',
          meta: { numeric: true },
          cell: ({ row }) => <SignedPercentValue value={row.original.btcRel1h} />,
        },
        {
          id: 'btcRel1d',
          header: 'vs BTC 1D',
          accessorKey: 'btcRel1d',
          meta: { numeric: true },
          cell: ({ row }) => <SignedPercentValue value={row.original.btcRel1d} />,
        },
        {
          id: 'btcRel7d',
          header: 'vs BTC 7D',
          accessorKey: 'btcRel7d',
          meta: { numeric: true },
          cell: ({ row }) => <SignedPercentValue value={row.original.btcRel7d} />,
        },
        {
          id: 'btcRel30d',
          header: 'vs BTC 30D',
          accessorKey: 'btcRel30d',
          meta: { numeric: true },
          cell: ({ row }) => <SignedPercentValue value={row.original.btcRel30d} />,
        },
        {
          id: 'btcRel120d',
          header: 'vs BTC 120D',
          accessorKey: 'btcRel120d',
          meta: { numeric: true },
          cell: ({ row }) => <SignedPercentValue value={row.original.btcRel120d} />,
        },
      ];

    case 'performance':
      return [
        {
          id: 'perf1d',
          header: '1D',
          accessorKey: 'perf1d',
          meta: { numeric: true },
          cell: ({ row }) => <SignedPercentValue value={row.original.perf1d} />,
        },
        {
          id: 'perf1w',
          header: '1W',
          accessorKey: 'perf1w',
          meta: { numeric: true },
          cell: ({ row }) => <SignedPercentValue value={row.original.perf1w} />,
        },
        {
          id: 'perf1m',
          header: '1M',
          accessorKey: 'perf1m',
          meta: { numeric: true },
          cell: ({ row }) => <SignedPercentValue value={row.original.perf1m} />,
        },
        {
          id: 'perf3m',
          header: '3M',
          accessorKey: 'perf3m',
          meta: { numeric: true },
          cell: ({ row }) => <SignedPercentValue value={row.original.perf3m} />,
        },
        {
          id: 'perf6m',
          header: '6M',
          accessorKey: 'perf6m',
          meta: { numeric: true },
          cell: ({ row }) => <SignedPercentValue value={row.original.perf6m} />,
        },
        {
          id: 'perf1y',
          header: '1A',
          accessorKey: 'perf1y',
          meta: { numeric: true },
          cell: ({ row }) => <SignedPercentValue value={row.original.perf1y} />,
        },
        {
          id: 'trendShortTerm',
          header: 'Tendência Curto',
          accessorKey: 'trendShortTerm',
          cell: ({ row }) => <TrendBadge level={row.original.trendShortTerm} />,
        },
      ];

    case 'trends':
      return [
        {
          id: 'trendShortTerm',
          header: 'Curto Prazo',
          accessorKey: 'trendShortTerm',
          cell: ({ row }) => <TrendBadge level={row.original.trendShortTerm} />,
        },
        {
          id: 'trendShortTransition',
          header: 'Transição Curto',
          accessorKey: 'trendShortTransition',
          cell: ({ row }) => (
            <span className="text-[13px] text-muted">
              {row.original.trendShortTransitionLabel ?? row.original.trendShortTransition ?? '—'}
            </span>
          ),
        },
        {
          id: 'trendMediumTerm',
          header: 'Médio Prazo',
          accessorKey: 'trendMediumTerm',
          cell: ({ row }) => <TrendBadge level={row.original.trendMediumTerm} />,
        },
        {
          id: 'trendMediumTransition',
          header: 'Transição Médio',
          accessorKey: 'trendMediumTransition',
          cell: ({ row }) => (
            <span className="text-[13px] text-muted">
              {row.original.trendMediumTransitionLabel ?? row.original.trendMediumTransition ?? '—'}
            </span>
          ),
        },
        {
          id: 'trendLongTerm',
          header: 'Longo Prazo',
          accessorKey: 'trendLongTerm',
          cell: ({ row }) => <TrendBadge level={row.original.trendLongTerm} />,
        },
        {
          id: 'trendLongTransition',
          header: 'Transição Longo',
          accessorKey: 'trendLongTransition',
          cell: ({ row }) => (
            <span className="text-[13px] text-muted">
              {row.original.trendLongTransitionLabel ?? row.original.trendLongTransition ?? '—'}
            </span>
          ),
        },
      ];

    case 'rsi':
      return [
        {
          id: 'rsi1h',
          header: 'RSI 1h',
          accessorKey: 'rsi1h',
          meta: { numeric: true },
          cell: ({ row }) => <RsiValueBadge value={row.original.rsi1h} zone={row.original.rsi1hZone} />,
        },
        {
          id: 'rsiMa1h',
          header: 'MA 1h',
          accessorKey: 'rsiMa1h',
          meta: { numeric: true },
          cell: ({ row }) => (
            <span className="tabular-nums-mono text-[13px] text-muted">
              {formatExactDecimal(row.original.rsiMa1h, { scale: 2 })}
            </span>
          ),
        },
        {
          id: 'rsi4h',
          header: 'RSI 4h',
          accessorKey: 'rsi4h',
          meta: { numeric: true },
          cell: ({ row }) => <RsiValueBadge value={row.original.rsi4h} zone={row.original.rsi4hZone} />,
        },
        {
          id: 'rsiMa4h',
          header: 'MA 4h',
          accessorKey: 'rsiMa4h',
          meta: { numeric: true },
          cell: ({ row }) => (
            <span className="tabular-nums-mono text-[13px] text-muted">
              {formatExactDecimal(row.original.rsiMa4h, { scale: 2 })}
            </span>
          ),
        },
        {
          id: 'rsi1d',
          header: 'RSI 1D',
          accessorKey: 'rsi1d',
          meta: { numeric: true },
          cell: ({ row }) => <RsiValueBadge value={row.original.rsi1d} zone={row.original.rsi1dZone} />,
        },
        {
          id: 'rsiMa1d',
          header: 'MA 1D',
          accessorKey: 'rsiMa1d',
          meta: { numeric: true },
          cell: ({ row }) => (
            <span className="tabular-nums-mono text-[13px] text-muted">
              {formatExactDecimal(row.original.rsiMa1d, { scale: 2 })}
            </span>
          ),
        },
        {
          id: 'rsi1w',
          header: 'RSI 1W',
          accessorKey: 'rsi1w',
          meta: { numeric: true },
          cell: ({ row }) => <RsiValueBadge value={row.original.rsi1w} zone={row.original.rsi1wZone} />,
        },
        {
          id: 'rsiMa1w',
          header: 'MA 1W',
          accessorKey: 'rsiMa1w',
          meta: { numeric: true },
          cell: ({ row }) => (
            <span className="tabular-nums-mono text-[13px] text-muted">
              {formatExactDecimal(row.original.rsiMa1w, { scale: 2 })}
            </span>
          ),
        },
      ];

    case 'stochastic':
      return [
        {
          id: 'stochFastValue',
          header: 'Rápido %K',
          accessorKey: 'stochFastValue',
          meta: { numeric: true },
          cell: ({ row }) => (
            <span className="tabular-nums-mono text-[14px] text-ink">
              {formatExactDecimal(row.original.stochFastValue, { scale: 2 })}
            </span>
          ),
        },
        {
          id: 'stochFastStatus',
          header: 'Status Rápido',
          accessorKey: 'stochFastStatus',
          cell: ({ row }) => <OscillatorStatusBadge zone={row.original.stochFastStatus} />,
        },
        {
          id: 'stochSlowValue',
          header: 'Lento %K',
          accessorKey: 'stochSlowValue',
          meta: { numeric: true },
          cell: ({ row }) => (
            <span className="tabular-nums-mono text-[14px] text-ink">
              {formatExactDecimal(row.original.stochSlowValue, { scale: 2 })}
            </span>
          ),
        },
        {
          id: 'stochSlowStatus',
          header: 'Status Lento',
          accessorKey: 'stochSlowStatus',
          cell: ({ row }) => <OscillatorStatusBadge zone={row.original.stochSlowStatus} />,
        },
      ];

    case 'supertrend':
      return [
        {
          id: 'supertrend1hDir',
          header: 'Supertrend 1h',
          accessorKey: 'supertrend1hDir',
          meta: { numeric: true },
          cell: ({ row }) => (
            <SupertrendCell
              direction={row.original.supertrend1hDir}
              flipPrice={row.original.supertrend1hFlipPrice}
              currency={currency}
              decimalPlaces={row.original.priceDecimalPlaces}
            />
          ),
        },
        {
          id: 'supertrend4hDir',
          header: 'Supertrend 4h',
          accessorKey: 'supertrend4hDir',
          meta: { numeric: true },
          cell: ({ row }) => (
            <SupertrendCell
              direction={row.original.supertrend4hDir}
              flipPrice={row.original.supertrend4hFlipPrice}
              currency={currency}
              decimalPlaces={row.original.priceDecimalPlaces}
            />
          ),
        },
        {
          id: 'supertrend1dDir',
          header: 'Supertrend 1D',
          accessorKey: 'supertrend1dDir',
          meta: { numeric: true },
          cell: ({ row }) => (
            <SupertrendCell
              direction={row.original.supertrend1dDir}
              flipPrice={row.original.supertrend1dFlipPrice}
              currency={currency}
              decimalPlaces={row.original.priceDecimalPlaces}
            />
          ),
        },
        {
          id: 'supertrend1wDir',
          header: 'Supertrend 1W',
          accessorKey: 'supertrend1wDir',
          meta: { numeric: true },
          cell: ({ row }) => (
            <SupertrendCell
              direction={row.original.supertrend1wDir}
              flipPrice={row.original.supertrend1wFlipPrice}
              currency={currency}
              decimalPlaces={row.original.priceDecimalPlaces}
            />
          ),
        },
      ];

    case 'attention-volume':
      return [
        {
          id: 'dailySignedChangePct',
          header: 'Var. Diária',
          accessorKey: 'dailySignedChangePct',
          meta: { numeric: true },
          cell: ({ row }) => <SignedPercentValue value={row.original.dailySignedChangePct} />,
        },
        {
          id: 'avg10dAbsChangePct',
          header: 'Média 10d (|%|)',
          accessorKey: 'avg10dAbsChangePct',
          meta: { numeric: true },
          cell: ({ row }) => (
            <span className="tabular-nums-mono text-[14px] text-muted">
              {row.original.avg10dAbsChangePct
                ? `${formatExactDecimal(row.original.avg10dAbsChangePct, { scale: 2 })}%`
                : '—'}
            </span>
          ),
        },
        {
          id: 'attentionVolumeRatio',
          header: 'Razão Vol.',
          accessorKey: 'attentionVolumeRatio',
          meta: { numeric: true },
          cell: ({ row }) => (
            <AttentionRatioBadge
              ratio={row.original.attentionVolumeRatio}
              triggered={row.original.attentionVolumeTriggered}
            />
          ),
        },
        {
          id: 'attentionVolumeDirection',
          header: 'Direção',
          accessorKey: 'attentionVolumeDirection',
          cell: ({ row }) => (
            <SignedDirectionBadge direction={row.original.attentionVolumeDirection} />
          ),
        },
      ];

    case 'macd':
      return [
        {
          id: 'macdStatus',
          header: 'MACD Signal',
          accessorKey: 'macdStatus',
          cell: ({ row }) => <SignedDirectionBadge direction={row.original.macdStatus} />,
        },
        {
          id: 'macdLine',
          header: 'Linha MACD',
          accessorKey: 'macdLine',
          meta: { numeric: true },
          cell: ({ row }) => (
            <span className="tabular-nums-mono text-[14px] text-ink">
              {formatExactDecimal(row.original.macdLine, { scale: 4 })}
            </span>
          ),
        },
        {
          id: 'macdSignalLine',
          header: 'Linha Sinal',
          accessorKey: 'macdSignalLine',
          meta: { numeric: true },
          cell: ({ row }) => (
            <span className="tabular-nums-mono text-[14px] text-muted">
              {formatExactDecimal(row.original.macdSignalLine, { scale: 4 })}
            </span>
          ),
        },
        {
          id: 'macdHistogram',
          header: 'Histograma',
          accessorKey: 'macdHistogram',
          meta: { numeric: true },
          cell: ({ row }) => (
            <span className="tabular-nums-mono text-[14px] text-ink">
              {formatExactDecimal(row.original.macdHistogram, { scale: 4, showPlusSign: true })}
            </span>
          ),
        },
      ];

    case 'bollinger':
      return [
        {
          id: 'bbUpperPosition',
          header: 'Banda Superior',
          accessorKey: 'bbUpperPosition',
          cell: ({ row }) => <RelativePositionBadge position={row.original.bbUpperPosition} />,
        },
        {
          id: 'bbLowerPosition',
          header: 'Banda Inferior',
          accessorKey: 'bbLowerPosition',
          cell: ({ row }) => <RelativePositionBadge position={row.original.bbLowerPosition} />,
        },
        {
          id: 'bbUpperPrice',
          header: 'Preço Sup.',
          accessorKey: 'bbUpperPrice',
          enableSorting: false,
          meta: { numeric: true },
          cell: ({ row }) => (
            <span className="tabular-nums-mono text-[13px] text-muted">
              {formatExactCurrency(row.original.bbUpperPrice, currency, {
                scale: row.original.priceDecimalPlaces,
              })}
            </span>
          ),
        },
        {
          id: 'bbMiddlePrice',
          header: 'Média (20)',
          accessorKey: 'bbMiddlePrice',
          enableSorting: false,
          meta: { numeric: true },
          cell: ({ row }) => (
            <span className="tabular-nums-mono text-[13px] text-muted">
              {formatExactCurrency(row.original.bbMiddlePrice, currency, {
                scale: row.original.priceDecimalPlaces,
              })}
            </span>
          ),
        },
        {
          id: 'bbLowerPrice',
          header: 'Preço Inf.',
          accessorKey: 'bbLowerPrice',
          enableSorting: false,
          meta: { numeric: true },
          cell: ({ row }) => (
            <span className="tabular-nums-mono text-[13px] text-muted">
              {formatExactCurrency(row.original.bbLowerPrice, currency, {
                scale: row.original.priceDecimalPlaces,
              })}
            </span>
          ),
        },
      ];

    case 'sma':
    case 'ema': {
      const prefix = viewId === 'sma' ? 'SMA' : 'EMA';
      return [
        {
          id: 'ma9Vs12',
          header: `${prefix} 9 vs 12`,
          accessorKey: 'ma9Vs12',
          cell: ({ row }) => <RelativePositionBadge position={row.original.ma9Vs12} />,
        },
        {
          id: 'ma9Vs26',
          header: `${prefix} 9 vs 26`,
          accessorKey: 'ma9Vs26',
          cell: ({ row }) => <RelativePositionBadge position={row.original.ma9Vs26} />,
        },
        {
          id: 'ma9Vs50',
          header: `${prefix} 9 vs 50`,
          accessorKey: 'ma9Vs50',
          cell: ({ row }) => <RelativePositionBadge position={row.original.ma9Vs50} />,
        },
        {
          id: 'ma9Vs100',
          header: `${prefix} 9 vs 100`,
          accessorKey: 'ma9Vs100',
          cell: ({ row }) => <RelativePositionBadge position={row.original.ma9Vs100} />,
        },
        {
          id: 'ema12Vs50_1h',
          header: 'EMA 12x50 (1h)',
          accessorKey: 'ema12Vs50_1h',
          cell: ({ row }) => <RelativePositionBadge position={row.original.ema12Vs50_1h} />,
        },
        {
          id: 'ema12Vs50_4h',
          header: 'EMA 12x50 (4h)',
          accessorKey: 'ema12Vs50_4h',
          cell: ({ row }) => <RelativePositionBadge position={row.original.ema12Vs50_4h} />,
        },
        {
          id: 'ema12Vs50_1d',
          header: 'EMA 12x50 (1D)',
          accessorKey: 'ema12Vs50_1d',
          cell: ({ row }) => <RelativePositionBadge position={row.original.ema12Vs50_1d} />,
        },
      ];
    }

    case 'support-resistance':
      return [
        {
          id: 'support3',
          header: 'S3',
          accessorKey: 'support3',
          meta: { numeric: true },
          cell: ({ row }) => (
            <PivotLevelCopyCell
              label="S3"
              value={row.original.support3}
              currency={currency}
              decimalPlaces={row.original.priceDecimalPlaces}
              tone="support"
            />
          ),
        },
        {
          id: 'support2',
          header: 'S2',
          accessorKey: 'support2',
          meta: { numeric: true },
          cell: ({ row }) => (
            <PivotLevelCopyCell
              label="S2"
              value={row.original.support2}
              currency={currency}
              decimalPlaces={row.original.priceDecimalPlaces}
              tone="support"
            />
          ),
        },
        {
          id: 'support1',
          header: 'S1',
          accessorKey: 'support1',
          meta: { numeric: true },
          cell: ({ row }) => (
            <PivotLevelCopyCell
              label="S1"
              value={row.original.support1}
              currency={currency}
              decimalPlaces={row.original.priceDecimalPlaces}
              tone="support"
            />
          ),
        },
        {
          id: 'pivotPoint',
          header: 'Pivot (PP)',
          accessorKey: 'pivotPoint',
          meta: { numeric: true },
          cell: ({ row }) => (
            <PivotLevelCopyCell
              label="Pivot (PP)"
              value={row.original.pivotPoint}
              currency={currency}
              decimalPlaces={row.original.priceDecimalPlaces}
              tone="neutral"
            />
          ),
        },
        {
          id: 'resistance1',
          header: 'R1',
          accessorKey: 'resistance1',
          meta: { numeric: true },
          cell: ({ row }) => (
            <PivotLevelCopyCell
              label="R1"
              value={row.original.resistance1}
              currency={currency}
              decimalPlaces={row.original.priceDecimalPlaces}
              tone="resistance"
            />
          ),
        },
        {
          id: 'resistance2',
          header: 'R2',
          accessorKey: 'resistance2',
          meta: { numeric: true },
          cell: ({ row }) => (
            <PivotLevelCopyCell
              label="R2"
              value={row.original.resistance2}
              currency={currency}
              decimalPlaces={row.original.priceDecimalPlaces}
              tone="resistance"
            />
          ),
        },
        {
          id: 'resistance3',
          header: 'R3',
          accessorKey: 'resistance3',
          meta: { numeric: true },
          cell: ({ row }) => (
            <PivotLevelCopyCell
              label="R3"
              value={row.original.resistance3}
              currency={currency}
              decimalPlaces={row.original.priceDecimalPlaces}
              tone="resistance"
            />
          ),
        },
      ];
  }
}

export function RadarSnapshotTable({
  viewId,
  rows,
  currency,
  loading,
  error,
  sorting,
  onSortingChange,
  pagination,
  onRowClick,
  onToggleFavorite,
  togglingSymbol,
  contradictoryFiltersDetected,
  emptyReason,
  favoritesOnly,
  onClearFilters,
  onShowAllAssets,
}: RadarSnapshotTableProps) {
  const tabDef = getRadarTabDefinition(viewId);

  const columns = useMemo<ColumnDef<RadarAssetRow, unknown>[]>(() => {
    const baseColumns: ColumnDef<RadarAssetRow, unknown>[] = [
      {
        id: 'symbol',
        header: 'Ativo',
        accessorKey: 'symbol',
        cell: ({ row }) => {
          const item = row.original;
          const isBusy = togglingSymbol === item.symbol;
          return (
            <div className="flex items-center gap-2.5">
              <ClickSpark
                sparkColor="#f59e0b"
                sparkCount={6}
                sparkRadius={16}
                sparkSize={8}
                duration={320}
                className="!h-auto !w-auto shrink-0"
              >
                <button
                  type="button"
                  disabled={isBusy}
                  aria-pressed={item.isFavorite}
                  aria-label={
                    item.isFavorite
                      ? `Remover ${item.symbol} dos favoritos`
                      : `Adicionar ${item.symbol} aos favoritos`
                  }
                  onClick={(event) => {
                    event.stopPropagation();
                    onToggleFavorite(item.symbol, !item.isFavorite);
                  }}
                  className={cn(
                    'inline-flex h-8 w-8 items-center justify-center rounded-[var(--radius-control)] border border-transparent transition-colors hover:border-line-strong hover:bg-surface',
                    item.isFavorite ? 'text-warn' : 'text-muted hover:text-ink',
                  )}
                >
                  <Star
                    className={cn('h-4 w-4', item.isFavorite && 'fill-warn text-warn')}
                    strokeWidth={1.5}
                    aria-hidden="true"
                  />
                </button>
              </ClickSpark>

              <span className="tabular-nums-mono w-8 shrink-0 text-right text-[13px] text-muted">
                #{item.rank}
              </span>

              <div className="min-w-0">
                <div className="flex items-center gap-1.5">
                  <span className="font-mono text-[14px] font-semibold text-ink">
                    {item.symbol}
                  </span>
                  {item.isStablecoin ? (
                    <span className="rounded-[var(--radius-control)] border border-info/35 bg-info-tint px-1.5 py-0.5 text-[13px] font-medium leading-none text-info-text">
                      Stablecoin
                    </span>
                  ) : null}
                </div>
                <div className="truncate text-[13px] text-muted">{item.name}</div>
              </div>
            </div>
          );
        },
      },
      {
        id: 'rank',
        header: 'Rank',
        accessorKey: 'rank',
        meta: { numeric: true },
        cell: ({ row }) => (
          <span className="tabular-nums-mono text-[13px] text-muted">#{row.original.rank}</span>
        ),
      },
      {
        id: 'currentPrice',
        header: `Preço (${currency})`,
        accessorKey: 'currentPrice',
        meta: { numeric: true },
        cell: ({ row }) => (
          <span className="tabular-nums-mono text-[14px] font-medium text-ink">
            {formatExactCurrency(row.original.currentPrice, currency, {
              scale: row.original.priceDecimalPlaces,
            })}
          </span>
        ),
      },
    ];

    return [...baseColumns, ...buildViewSpecificColumns(viewId, currency)];
  }, [currency, onToggleFavorite, togglingSymbol, viewId]);

  const emptyStateNode = (
    <div className="mx-auto flex max-w-lg flex-col items-center gap-3 py-4 text-center">
      {contradictoryFiltersDetected ? (
        <>
          <AlertTriangle className="h-6 w-6 text-warn" strokeWidth={1.5} aria-hidden="true" />
          <p className="m-0 text-[15px] font-semibold text-ink">
            Combinação de filtros contraditória detectada
          </p>
          <p className="m-0 text-[14px] text-muted">
            As condições empilhadas em lógica E (AND) possuem intervalos mutuamente excludentes e
            não podem retornar ativos simultaneamente.
          </p>
          <button type="button" onClick={onClearFilters} className="btn btn--secondary mt-1">
            <RotateCcw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            <span>Limpar filtros</span>
          </button>
        </>
      ) : emptyReason === 'NO_FAVORITES_SELECTED' || favoritesOnly ? (
        <>
          <Star className="h-6 w-6 text-warn" strokeWidth={1.5} aria-hidden="true" />
          <p className="m-0 text-[15px] font-semibold text-ink">
            Nenhum criptoativo favoritado encontrado nesta seleção
          </p>
          <p className="m-0 text-[14px] text-muted">
            Marque estrelas na tabela ou desative o filtro Apenas Favoritos para visualizar todo o
            universo Top 250.
          </p>
          <button type="button" onClick={onShowAllAssets} className="btn btn--secondary mt-1">
            Mostrar todos os ativos
          </button>
        </>
      ) : (
        <>
          <p className="m-0 text-[15px] font-semibold text-ink">
            Nenhum criptoativo corresponde aos critérios aplicados em {tabDef.label}
          </p>
          <p className="m-0 text-[14px] text-muted">
            Ajuste os parâmetros do filtro composto ou limpe a busca para ampliar a triagem.
          </p>
          <button type="button" onClick={onClearFilters} className="btn btn--secondary mt-1">
            <RotateCcw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            <span>Limpar filtros</span>
          </button>
        </>
      )}
    </div>
  );

  return (
    <div id="radar-tabpanel" role="tabpanel" aria-labelledby={`radar-tab-${viewId}`} className="space-y-2.5">
      {viewId === 'macd' ? (
        <p className="m-0 rounded-[var(--radius-control)] border border-line bg-surface px-3.5 py-2 text-[13px] text-muted">
          Stablecoins (como USDT, USDC e PYUSD) são preservadas por padrão no MACD Signal como
          referência heurística de rotação defensiva (risk-off).
        </p>
      ) : null}

      <DataTable<RadarAssetRow>
        data={rows}
        columns={columns}
        loading={loading}
        error={error}
        emptyState={emptyStateNode}
        caption={`Tabela técnica do Radar Cripto — ${tabDef.label}`}
        sorting={sorting}
        onSortingChange={onSortingChange}
        manualSorting
        pagination={pagination}
        onRowClick={onRowClick}
        stickyFirstColumn
        skeletonRows={8}
      />
    </div>
  );
}
