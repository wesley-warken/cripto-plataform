import type { ColumnDef, SortingState } from '@tanstack/react-table';
import { RotateCcw } from 'lucide-react';
import { useState } from 'react';
import { useNavigate } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { normalizeUnknownError } from '@/shared/api/problemDetail';
import { DataTable } from '@/shared/components/DataTable';
import { useDividendsQuery } from '../api/stocksQueries';
import type {
  DividendFrequency,
  DividendItemDto,
  DividendSortField,
  DividendSortParam,
} from '../api/stocksTypes';
import { FreshnessBanner } from '../components/FreshnessBanner';
import { NullableMetricCell } from '../components/NullableMetricCell';
import { SearchClearInput } from '../components/SearchClearInput';
import { buildStockDetailRoute, formatIsoDatePtBr } from '../components/stocksFormatters';

const FREQUENCY_LABEL: Record<DividendFrequency, string> = {
  MONTHLY: 'Mensal',
  QUARTERLY: 'Trimestral',
  SEMI_ANNUAL: 'Semestral',
  ANNUAL: 'Anual',
  SPECIAL: 'Especial',
};

const SORT_ALLOWLIST: ReadonlySet<DividendSortField> = new Set([
  'annualizedYieldPct',
  'amountPerShareUsd',
  'exDividendDate',
  'paymentDate',
]);

function toDividendSortParam(sorting: SortingState): DividendSortParam {
  const primary = sorting[0];
  if (!primary || !SORT_ALLOWLIST.has(primary.id as DividendSortField)) {
    return 'annualizedYieldPct,desc';
  }
  return `${primary.id as DividendSortField},${primary.desc ? 'desc' : 'asc'}`;
}

export function DividendsView() {
  const { currency } = useCurrency();
  const navigate = useNavigate();

  const [search, setSearch] = useState('');
  const [minYield, setMinYield] = useState('');
  const [page, setPage] = useState(0);
  const [sorting, setSorting] = useState<SortingState>([
    { id: 'annualizedYieldPct', desc: true },
  ]);

  const query = useDividendsQuery({
    q: search.trim() || undefined,
    minYield: minYield.trim() || undefined,
    sort: toDividendSortParam(sorting),
    page,
    size: 50,
  });

  const handleClear = () => {
    setSearch('');
    setMinYield('');
    setPage(0);
  };

  const columns: ColumnDef<DividendItemDto, unknown>[] = [
    {
      id: 'ticker',
      accessorKey: 'ticker',
      enableSorting: false,
      header: 'Ação',
      cell: ({ row }) => (
        <div className="min-w-[150px]">
          <div className="tabular-nums-mono font-semibold text-ink">{row.original.ticker}</div>
          <div className="max-w-[200px] truncate text-[13px] text-muted">
            {row.original.companyName}
          </div>
        </div>
      ),
    },
    {
      id: 'exDividendDate',
      accessorKey: 'exDividendDate',
      header: 'Data ex-dividendo',
      cell: ({ row }) => (
        <span className="tabular-nums-mono text-[13px] text-ink">
          {formatIsoDatePtBr(row.original.exDividendDate)}
        </span>
      ),
    },
    {
      id: 'paymentDate',
      accessorKey: 'paymentDate',
      header: 'Pagamento',
      cell: ({ row }) => (
        <span className="tabular-nums-mono text-[13px] text-muted">
          {formatIsoDatePtBr(row.original.paymentDate)}
        </span>
      ),
    },
    {
      id: 'amountPerShareUsd',
      accessorKey: 'amountPerShareUsd',
      header: 'Valor/ação (USD)',
      meta: { numeric: true },
      cell: ({ row }) => (
        <NullableMetricCell
          value={row.original.amountPerShareUsd}
          kind="usd"
          className="font-semibold"
        />
      ),
    },
    {
      id: 'annualizedYieldPct',
      accessorKey: 'annualizedYieldPct',
      header: 'Yield anual',
      meta: { numeric: true },
      cell: ({ row }) => (
        <NullableMetricCell
          value={row.original.annualizedYieldPct}
          kind="percentUnsigned"
          className="font-semibold text-up"
        />
      ),
    },
    {
      id: 'frequency',
      accessorKey: 'frequency',
      enableSorting: false,
      header: 'Frequência',
      cell: ({ row }) => (
        <span className="rounded-[var(--radius-control)] border border-line bg-elevated px-2 py-0.5 text-[13px] text-muted">
          {FREQUENCY_LABEL[row.original.frequency]}
        </span>
      ),
    },
  ];

  return (
    <div className="space-y-4">
      <FreshnessBanner
        freshness={query.data?.freshness}
        sourceLabel="Dividendos EUA (USD)"
        onRetry={() => void query.refetch()}
        isRetrying={query.isFetching}
      />

      <div className="panel-surface flex flex-wrap items-end gap-3 p-4">
        <div className="min-w-[240px] flex-1">
          <label htmlFor="div-search" className="mb-1 block text-[13px] font-medium text-muted">
            Buscar ticker ou empresa
          </label>
          <SearchClearInput
            id="div-search"
            value={search}
            onChange={(val) => {
              setSearch(val);
              setPage(0);
            }}
            placeholder="Ex.: JNJ, KO, MSFT"
            ariaLabel="Buscar dividendos de ações americanas"
          />
        </div>

        <div className="w-[160px]">
          <label htmlFor="div-min-yield" className="mb-1 block text-[13px] font-medium text-muted">
            Yield mínimo (%)
          </label>
          <input
            id="div-min-yield"
            type="text"
            inputMode="decimal"
            value={minYield}
            onChange={(event) => {
              setMinYield(event.target.value);
              setPage(0);
            }}
            placeholder="Ex.: 2.5"
            className="tabular-nums-mono min-h-[44px] w-full rounded-[var(--radius-control)] border border-line-strong bg-elevated px-3 text-[14px] text-ink md:min-h-[40px]"
          />
        </div>

        {search || minYield ? (
          <button type="button" onClick={handleClear} className="btn btn--secondary">
            <RotateCcw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            <span>Limpar filtros</span>
          </button>
        ) : null}
      </div>

      <DataTable
        data={query.data?.items ?? []}
        columns={columns}
        loading={query.isLoading}
        error={query.isError ? normalizeUnknownError(query.error) : null}
        caption="Distribuições e rendimentos de dividendos em USD"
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
              Nenhum dividendo encontrado para os critérios selecionados.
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
