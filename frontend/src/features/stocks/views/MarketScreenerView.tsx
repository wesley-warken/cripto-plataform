import type { ColumnDef, SortingState } from '@tanstack/react-table';
import { AlertTriangle, RotateCcw } from 'lucide-react';
import { useState } from 'react';
import { useNavigate } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { normalizeUnknownError } from '@/shared/api/problemDetail';
import { DataTable } from '@/shared/components/DataTable';
import Counter from '@/shared/components/reactbits/Counter';
import { useMarketScreenerQuery } from '../api/stocksQueries';
import type {
  MarketSortField,
  MarketSortParam,
  MarketStockRowDto,
  SectorCode,
} from '../api/stocksTypes';
import { FreshnessBanner } from '../components/FreshnessBanner';
import { NullableMetricCell } from '../components/NullableMetricCell';
import { SearchClearInput } from '../components/SearchClearInput';
import {
  SECTOR_OPTIONS,
  buildStockDetailRoute,
} from '../components/stocksFormatters';

interface MarketTableRow extends MarketStockRowDto {
  id: string;
}

type LiquidityFilter = 'ALL' | 'HIGH' | 'LOW';

const SORT_FIELD_ALLOWLIST: ReadonlySet<MarketSortField> = new Set([
  'ticker',
  'companyName',
  'sector',
  'priceUsd',
  'dailyChangePct',
  'marketCapUsd',
  'change12mPct',
  'peRatio',
  'roePct',
  'oscillation1yPct',
  'rsi14',
  'distanceFromHighPct',
  'daysToNextEarnings',
]);

function toMarketSortParam(sorting: SortingState): MarketSortParam {
  const primary = sorting[0];
  if (!primary || !SORT_FIELD_ALLOWLIST.has(primary.id as MarketSortField)) {
    return 'marketCapUsd,desc';
  }
  return `${primary.id as MarketSortField},${primary.desc ? 'desc' : 'asc'}`;
}

export function MarketScreenerView() {
  const { currency } = useCurrency();
  const navigate = useNavigate();

  const [search, setSearch] = useState('');
  const [sector, setSector] = useState<SectorCode | ''>('');
  const [liquidityFilter, setLiquidityFilter] = useState<LiquidityFilter>('ALL');
  const [rsiMax, setRsiMax] = useState('');
  const [peMax, setPeMax] = useState('');
  const [page, setPage] = useState(0);
  const [sorting, setSorting] = useState<SortingState>([
    { id: 'marketCapUsd', desc: true },
  ]);

  const sortParam = toMarketSortParam(sorting);

  const query = useMarketScreenerQuery({
    search: search.trim() || undefined,
    sector,
    rsiMax: rsiMax.trim() || undefined,
    peMax: peMax.trim() || undefined,
    sort: sortParam,
    page,
    size: 50,
  });

  const rawRows: MarketTableRow[] = (query.data?.items ?? []).map((item) => ({
    ...item,
    id: item.ticker,
  }));

  const rows =
    liquidityFilter === 'ALL'
      ? rawRows
      : rawRows.filter((item) => {
          const isLow = Boolean(item.lowLiquidityWarning || item.liquidityTier === 'SMALL');
          return liquidityFilter === 'LOW' ? isLow : !isLow;
        });

  const hasActiveFilters = Boolean(
    search.trim() || sector || liquidityFilter !== 'ALL' || rsiMax.trim() || peMax.trim(),
  );

  const handleClearFilters = () => {
    setSearch('');
    setSector('');
    setLiquidityFilter('ALL');
    setRsiMax('');
    setPeMax('');
    setPage(0);
  };

  const columns: ColumnDef<MarketTableRow, unknown>[] = [
    {
      id: 'ticker',
      accessorKey: 'ticker',
      header: 'Ação',
      cell: ({ row }) => {
        const item = row.original;
        const isLowLiquidity = Boolean(item.lowLiquidityWarning || item.liquidityTier === 'SMALL');
        return (
          <div className="min-w-[150px] space-y-0.5">
            <div className="flex items-center gap-1.5">
              <span className="tabular-nums-mono font-semibold text-ink">{item.ticker}</span>
              {isLowLiquidity ? (
                <span
                  className="inline-flex items-center gap-1 rounded-[var(--radius-control)] border border-warn/40 bg-elevated px-1.5 py-0.5 text-[13px] font-medium text-warn"
                  title="Menor liquidez financeira ou porte small cap"
                >
                  <AlertTriangle className="h-3 w-3" strokeWidth={1.5} aria-hidden="true" />
                  <span>Baixa liquidez</span>
                </span>
              ) : null}
            </div>
            <div className="max-w-[200px] truncate text-[13px] text-muted">{item.companyName}</div>
          </div>
        );
      },
    },
    {
      id: 'sector',
      accessorKey: 'sectorNamePt',
      header: 'Setor',
      cell: ({ row }) => <span className="text-[13px] text-muted">{row.original.sectorNamePt}</span>,
    },
    {
      id: 'priceUsd',
      accessorKey: 'priceUsd',
      header: 'Preço',
      meta: { numeric: true },
      cell: ({ row }) => <NullableMetricCell value={row.original.priceUsd} kind="usd" />,
    },
    {
      id: 'dailyChangePct',
      accessorKey: 'dailyChangePct',
      header: 'Var. dia',
      meta: { numeric: true },
      cell: ({ row }) => (
        <NullableMetricCell
          value={row.original.dailyChangePct}
          kind="percent"
          colorBySign
          showDirectionIcon
        />
      ),
    },
    {
      id: 'marketCapUsd',
      accessorKey: 'marketCapUsd',
      header: 'Valor mercado',
      meta: { numeric: true },
      cell: ({ row }) => <NullableMetricCell value={row.original.marketCapUsd} kind="compactUsd" />,
    },
    {
      id: 'change12mPct',
      accessorKey: 'change12mPct',
      header: 'Var. 12M',
      meta: { numeric: true },
      cell: ({ row }) => (
        <NullableMetricCell value={row.original.change12mPct} kind="percent" colorBySign />
      ),
    },
    {
      id: 'peRatio',
      accessorKey: 'peRatio',
      header: 'P/L',
      meta: { numeric: true },
      cell: ({ row }) => (
        <NullableMetricCell
          value={row.original.peRatio}
          kind="decimal"
          emptyTooltip="P/L não aplicável (EPS negativo ou indisponível)"
        />
      ),
    },
    {
      id: 'roePct',
      accessorKey: 'roePct',
      header: 'ROE',
      meta: { numeric: true },
      cell: ({ row }) => (
        <NullableMetricCell
          value={row.original.roePct}
          kind="percentUnsigned"
          emptyTooltip="ROE não aplicável (patrimônio líquido negativo ou indisponível)"
        />
      ),
    },
    {
      id: 'oscillation1yPct',
      accessorKey: 'oscillation1yPct',
      header: 'Oscilação 1A',
      meta: { numeric: true },
      cell: ({ row }) => (
        <NullableMetricCell value={row.original.oscillation1yPct} kind="percentUnsigned" />
      ),
    },
    {
      id: 'rsi14',
      accessorKey: 'rsi14',
      header: 'RSI 14',
      meta: { numeric: true },
      cell: ({ row }) => <NullableMetricCell value={row.original.rsi14} kind="decimal" />,
    },
    {
      id: 'distanceFromHighPct',
      accessorKey: 'distanceFromHighPct',
      header: 'Dist. máx 52s',
      meta: { numeric: true },
      cell: ({ row }) => (
        <NullableMetricCell value={row.original.distanceFromHighPct} kind="percent" colorBySign />
      ),
    },
    {
      id: 'daysToNextEarnings',
      accessorKey: 'daysToNextEarnings',
      header: 'Próx. balanço',
      meta: { numeric: true },
      cell: ({ row }) => (
        <NullableMetricCell
          value={row.original.daysToNextEarnings}
          kind="days"
          emptyTooltip="Data de próximo balanço não divulgada"
        />
      ),
    },
  ];

  return (
    <div className="space-y-4">
      <FreshnessBanner
        freshness={query.data?.freshness}
        sourceLabel="Triagem de Mercado EUA"
        onRetry={() => void query.refetch()}
        isRetrying={query.isFetching}
      />

      {/* Filter Toolbar */}
      <div className="panel-surface flex flex-wrap items-end gap-3 p-4">
        <div className="min-w-[220px] flex-1">
          <label htmlFor="market-search" className="mb-1 block text-[13px] font-medium text-muted">
            Buscar ticker ou empresa
          </label>
          <SearchClearInput
            id="market-search"
            value={search}
            onChange={(val) => {
              setSearch(val);
              setPage(0);
            }}
            placeholder="Ex.: NVDA, Apple, Microsoft"
            ariaLabel="Filtrar ações no screener de mercado"
          />
        </div>

        <div className="min-w-[180px]">
          <label htmlFor="market-sector" className="mb-1 block text-[13px] font-medium text-muted">
            Setor GICS
          </label>
          <select
            id="market-sector"
            value={sector}
            onChange={(event) => {
              setSector(event.target.value as SectorCode | '');
              setPage(0);
            }}
            className="min-h-[44px] w-full rounded-[var(--radius-control)] border border-line-strong bg-elevated px-3 text-[14px] text-ink md:min-h-[40px]"
          >
            <option value="">Todos os setores</option>
            {SECTOR_OPTIONS.map((opt) => (
              <option key={opt.code} value={opt.code}>
                {opt.label}
              </option>
            ))}
          </select>
        </div>

        <div className="min-w-[160px]">
          <label
            htmlFor="market-liquidity"
            className="mb-1 block text-[13px] font-medium text-muted"
          >
            Liquidez
          </label>
          <select
            id="market-liquidity"
            value={liquidityFilter}
            onChange={(event) => setLiquidityFilter(event.target.value as LiquidityFilter)}
            className="min-h-[44px] w-full rounded-[var(--radius-control)] border border-line-strong bg-elevated px-3 text-[14px] text-ink md:min-h-[40px]"
          >
            <option value="ALL">Todas</option>
            <option value="HIGH">Alta liquidez</option>
            <option value="LOW">Baixa liquidez</option>
          </select>
        </div>

        <div className="w-[120px]">
          <label htmlFor="market-rsi-max" className="mb-1 block text-[13px] font-medium text-muted">
            RSI máx.
          </label>
          <input
            id="market-rsi-max"
            type="text"
            inputMode="decimal"
            value={rsiMax}
            onChange={(event) => {
              setRsiMax(event.target.value);
              setPage(0);
            }}
            placeholder="40"
            className="tabular-nums-mono min-h-[44px] w-full rounded-[var(--radius-control)] border border-line-strong bg-elevated px-3 text-[14px] text-ink md:min-h-[40px]"
          />
        </div>

        <div className="w-[120px]">
          <label htmlFor="market-pe-max" className="mb-1 block text-[13px] font-medium text-muted">
            P/L máx.
          </label>
          <input
            id="market-pe-max"
            type="text"
            inputMode="decimal"
            value={peMax}
            onChange={(event) => {
              setPeMax(event.target.value);
              setPage(0);
            }}
            placeholder="25"
            className="tabular-nums-mono min-h-[44px] w-full rounded-[var(--radius-control)] border border-line-strong bg-elevated px-3 text-[14px] text-ink md:min-h-[40px]"
          />
        </div>

        <div className="ml-auto flex items-center gap-3">
          <div className="inline-flex items-center gap-1.5 rounded-[var(--radius-control)] border border-line bg-elevated px-3 py-2 text-[13px] text-muted">
            <Counter
              value={liquidityFilter === 'ALL' ? (query.data?.totalElements ?? rows.length) : rows.length}
              fontSize={14}
              fontWeight={600}
              textColor="var(--ink)"
              intro={false}
            />
            <span>ações</span>
          </div>

          {hasActiveFilters ? (
            <button
              type="button"
              onClick={handleClearFilters}
              className="btn btn--secondary"
            >
              <RotateCcw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
              <span>Limpar filtros</span>
            </button>
          ) : null}
        </div>
      </div>

      <DataTable
        data={rows}
        columns={columns}
        loading={query.isLoading}
        error={query.isError ? normalizeUnknownError(query.error) : null}
        caption="Triagem completa das Top 200 ações americanas"
        sorting={sorting}
        onSortingChange={(updater) => {
          setSorting(updater);
          setPage(0);
        }}
        manualSorting
        onRowClick={(row) => navigate(buildStockDetailRoute(row.ticker, currency))}
        pagination={
          query.data
            ? {
                page: query.data.page,
                size: query.data.size,
                totalElements: query.data.totalElements,
                totalPages: query.data.totalPages,
                onPageChange: setPage,
              }
            : undefined
        }
        emptyState={
          <div className="space-y-3 py-4">
            <p className="m-0 text-[14px] text-muted">
              Nenhuma ação americana corresponde aos filtros selecionados.
            </p>
            <button type="button" onClick={handleClearFilters} className="btn btn--secondary">
              <RotateCcw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
              <span>Limpar filtros</span>
            </button>
          </div>
        }
      />
    </div>
  );
}
