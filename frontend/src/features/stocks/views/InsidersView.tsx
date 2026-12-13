import type { ColumnDef, SortingState } from '@tanstack/react-table';
import { RotateCcw } from 'lucide-react';
import { useState } from 'react';
import { useNavigate } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { normalizeUnknownError } from '@/shared/api/problemDetail';
import { DataTable } from '@/shared/components/DataTable';
import { cn } from '@/shared/utils/cn';
import { formatExactDecimal } from '@/shared/utils/decimalFormat';
import { useInsidersQuery } from '../api/stocksQueries';
import type {
  InsiderSortField,
  InsiderSortParam,
  InsiderTradeDto,
  InsiderTransactionFilter,
} from '../api/stocksTypes';
import { FreshnessBanner } from '../components/FreshnessBanner';
import { NullableMetricCell } from '../components/NullableMetricCell';
import { SearchClearInput } from '../components/SearchClearInput';
import { SlidingTabs } from '../components/SlidingTabs';
import { buildStockDetailRoute, formatIsoDatePtBr } from '../components/stocksFormatters';

const TYPE_TABS: ReadonlyArray<{ id: InsiderTransactionFilter; label: string }> = [
  { id: 'ALL', label: 'Todas' },
  { id: 'BUY', label: 'Compras' },
  { id: 'SELL', label: 'Vendas' },
];

const SORT_ALLOWLIST: ReadonlySet<InsiderSortField> = new Set([
  'transactionDate',
  'totalValueUsd',
  'sharesQuantity',
]);

function toInsiderSortParam(sorting: SortingState): InsiderSortParam {
  const primary = sorting[0];
  if (!primary || !SORT_ALLOWLIST.has(primary.id as InsiderSortField)) {
    return 'transactionDate,desc';
  }
  return `${primary.id as InsiderSortField},${primary.desc ? 'desc' : 'asc'}`;
}

export function InsidersView() {
  const { currency } = useCurrency();
  const navigate = useNavigate();

  const [transactionType, setTransactionType] = useState<InsiderTransactionFilter>('ALL');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [sorting, setSorting] = useState<SortingState>([
    { id: 'transactionDate', desc: true },
  ]);

  const query = useInsidersQuery({
    q: search.trim() || undefined,
    transactionType,
    sort: toInsiderSortParam(sorting),
    page,
    size: 50,
  });

  const handleClear = () => {
    setTransactionType('ALL');
    setSearch('');
    setPage(0);
  };

  const columns: ColumnDef<InsiderTradeDto, unknown>[] = [
    {
      id: 'ticker',
      accessorKey: 'ticker',
      enableSorting: false,
      header: 'Ação',
      cell: ({ row }) => (
        <div className="min-w-[140px]">
          <div className="tabular-nums-mono font-semibold text-ink">{row.original.ticker}</div>
          <div className="max-w-[180px] truncate text-[13px] text-muted">
            {row.original.companyName}
          </div>
        </div>
      ),
    },
    {
      id: 'insiderName',
      accessorKey: 'insiderName',
      enableSorting: false,
      header: 'Executivo / Cargo',
      cell: ({ row }) => (
        <div className="min-w-[180px]">
          <div className="font-medium text-ink">{row.original.insiderName}</div>
          <div className="text-[13px] text-muted">{row.original.executiveRole}</div>
        </div>
      ),
    },
    {
      id: 'transactionType',
      accessorKey: 'transactionType',
      enableSorting: false,
      header: 'Operação',
      cell: ({ row }) => (
        <span
          className={cn(
            'inline-flex rounded-[var(--radius-control)] border px-2 py-0.5 text-[13px] font-medium',
            row.original.transactionType === 'BUY'
              ? 'border-up/35 bg-action-tint text-up'
              : 'border-down/35 bg-elevated text-down-text',
          )}
        >
          {row.original.transactionType === 'BUY' ? 'Compra' : 'Venda'}
        </span>
      ),
    },
    {
      id: 'sharesQuantity',
      accessorKey: 'sharesQuantity',
      header: 'Ações',
      meta: { numeric: true },
      cell: ({ row }) => (
        <span className="tabular-nums-mono text-ink">
          {formatExactDecimal(row.original.sharesQuantity, { scale: 0, locale: 'pt-BR' })}
        </span>
      ),
    },
    {
      id: 'pricePerShareUsd',
      accessorKey: 'pricePerShareUsd',
      enableSorting: false,
      header: 'Preço/ação',
      meta: { numeric: true },
      cell: ({ row }) => <NullableMetricCell value={row.original.pricePerShareUsd} kind="usd" />,
    },
    {
      id: 'totalValueUsd',
      accessorKey: 'totalValueUsd',
      header: 'Total USD',
      meta: { numeric: true },
      cell: ({ row }) => (
        <NullableMetricCell
          value={row.original.totalValueUsd}
          kind="usd"
          className="font-semibold"
        />
      ),
    },
    {
      id: 'transactionDate',
      accessorKey: 'transactionDate',
      header: 'Data / Protocolo',
      cell: ({ row }) => (
        <div className="tabular-nums-mono text-[13px]">
          <div className="text-ink">{formatIsoDatePtBr(row.original.transactionDate)}</div>
          <div className="text-muted">Form 4: {formatIsoDatePtBr(row.original.filingDate)}</div>
        </div>
      ),
    },
  ];

  return (
    <div className="space-y-4">
      <FreshnessBanner
        freshness={query.data?.freshness}
        sourceLabel="Insiders (SEC Form 4)"
        onRetry={() => void query.refetch()}
        isRetrying={query.isFetching}
      />

      <div className="panel-surface flex flex-wrap items-center justify-between gap-3 p-4">
        <SlidingTabs
          items={TYPE_TABS}
          activeId={transactionType}
          onChange={(next) => {
            setTransactionType(next);
            setPage(0);
          }}
          ariaLabel="Filtrar operações de insiders por tipo"
          compact
          className="w-auto pb-0"
        />

        <div className="flex flex-wrap items-center gap-3">
          <SearchClearInput
            value={search}
            onChange={(val) => {
              setSearch(val);
              setPage(0);
            }}
            placeholder="Buscar empresa, ticker ou executivo"
            ariaLabel="Buscar movimentações de insiders"
            className="min-w-[260px]"
          />
          {search || transactionType !== 'ALL' ? (
            <button type="button" onClick={handleClear} className="btn btn--secondary">
              <RotateCcw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
              <span>Limpar filtros</span>
            </button>
          ) : null}
        </div>
      </div>

      <DataTable
        data={query.data?.items ?? []}
        columns={columns}
        loading={query.isLoading}
        error={query.isError ? normalizeUnknownError(query.error) : null}
        caption="Movimentações de insiders registradas no Formulário 4 da SEC"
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
              Nenhuma transação de insider encontrada para os filtros aplicados.
            </p>
            <button type="button" onClick={handleClear} className="btn btn--secondary">
              <RotateCcw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
              <span>Limpar filtros</span>
            </button>
          </div>
        }
      />
    </div>
  );
}
