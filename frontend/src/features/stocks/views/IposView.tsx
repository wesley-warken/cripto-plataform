import type { ColumnDef } from '@tanstack/react-table';
import { RotateCcw } from 'lucide-react';
import { useState } from 'react';
import { useNavigate } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { normalizeUnknownError } from '@/shared/api/problemDetail';
import { DataTable } from '@/shared/components/DataTable';
import { cn } from '@/shared/utils/cn';
import { useStocksOverviewQuery } from '../api/stocksQueries';
import type { UsIpoItemDto, UsIpoStatus } from '../api/stocksTypes';
import { FreshnessBanner } from '../components/FreshnessBanner';
import { SearchClearInput } from '../components/SearchClearInput';
import { SlidingTabs } from '../components/SlidingTabs';
import { buildStockDetailRoute, formatIsoDatePtBr } from '../components/stocksFormatters';

type IpoStatusFilter = 'ALL' | UsIpoStatus;

interface IpoRow extends UsIpoItemDto {
  id: string;
}

const STATUS_TABS: ReadonlyArray<{ id: IpoStatusFilter; label: string }> = [
  { id: 'ALL', label: 'Todos' },
  { id: 'UPCOMING', label: 'Previstos' },
  { id: 'PRICED', label: 'Precificados' },
  { id: 'WITHDRAWN', label: 'Retirados' },
];

const STATUS_BADGE: Record<UsIpoStatus, { label: string; className: string }> = {
  UPCOMING: {
    label: 'Previsto',
    className: 'border-info/35 bg-info-tint text-info-text',
  },
  PRICED: {
    label: 'Precificado',
    className: 'border-up/35 bg-action-tint text-action-strong',
  },
  WITHDRAWN: {
    label: 'Retirado',
    className: 'border-down/35 bg-elevated text-down-text',
  },
};

export function IposView() {
  const { currency } = useCurrency();
  const navigate = useNavigate();

  const [statusFilter, setStatusFilter] = useState<IpoStatusFilter>('ALL');
  const [search, setSearch] = useState('');

  const overviewQuery = useStocksOverviewQuery('DAY');
  const iposFreshness =
    overviewQuery.data?.blockFreshness?.['IPOS'] ?? overviewQuery.data?.freshness;

  const allIpos: IpoRow[] = (
    overviewQuery.data?.summaryBlocks.usEventsAndIpos.upcomingIpos ?? []
  ).map((item) => ({
    ...item,
    id: `${item.ticker}-${item.expectedDate}`,
  }));

  const q = search.trim().toUpperCase();
  const filteredRows = allIpos.filter((item) => {
    if (statusFilter !== 'ALL' && item.status !== statusFilter) {
      return false;
    }
    if (q) {
      return (
        item.ticker.toUpperCase().includes(q) ||
        item.companyName.toUpperCase().includes(q) ||
        item.exchange.toUpperCase().includes(q)
      );
    }
    return true;
  });

  const handleClear = () => {
    setStatusFilter('ALL');
    setSearch('');
  };

  const columns: ColumnDef<IpoRow, unknown>[] = [
    {
      id: 'ticker',
      accessorKey: 'ticker',
      header: 'Ticker / Empresa',
      cell: ({ row }) => (
        <div className="min-w-[160px]">
          <div className="tabular-nums-mono font-semibold text-ink">{row.original.ticker}</div>
          <div className="max-w-[240px] truncate text-[13px] text-muted">
            {row.original.companyName}
          </div>
        </div>
      ),
    },
    {
      id: 'exchange',
      accessorKey: 'exchange',
      header: 'Bolsa',
      cell: ({ row }) => (
        <span className="tabular-nums-mono text-[13px] text-ink">{row.original.exchange}</span>
      ),
    },
    {
      id: 'expectedDate',
      accessorKey: 'expectedDate',
      header: 'Data prevista',
      cell: ({ row }) => (
        <span className="tabular-nums-mono text-[13px] text-ink">
          {formatIsoDatePtBr(row.original.expectedDate)}
        </span>
      ),
    },
    {
      id: 'priceRangeDisplay',
      accessorKey: 'priceRangeDisplay',
      header: 'Faixa de preço',
      meta: { numeric: true },
      cell: ({ row }) => (
        <span className="tabular-nums-mono text-ink">
          {row.original.priceRangeDisplay ?? '—'}
        </span>
      ),
    },
    {
      id: 'status',
      accessorKey: 'status',
      header: 'Status',
      cell: ({ row }) => {
        const badge = STATUS_BADGE[row.original.status];
        return (
          <span
            className={cn(
              'inline-flex rounded-[var(--radius-control)] border px-2 py-0.5 text-[13px] font-medium',
              badge.className,
            )}
          >
            {badge.label}
          </span>
        );
      },
    },
  ];

  return (
    <div className="space-y-4">
      <FreshnessBanner
        freshness={iposFreshness}
        sourceLabel="Calendário de IPOs EUA"
        onRetry={() => void overviewQuery.refetch()}
        isRetrying={overviewQuery.isFetching}
      />

      <div className="panel-surface flex flex-wrap items-center justify-between gap-3 p-4">
        <SlidingTabs
          items={STATUS_TABS}
          activeId={statusFilter}
          onChange={setStatusFilter}
          ariaLabel="Filtrar IPOs por status"
          compact
          className="w-auto pb-0"
        />

        <SearchClearInput
          value={search}
          onChange={setSearch}
          placeholder="Buscar ticker, empresa ou bolsa"
          ariaLabel="Filtrar calendário de IPOs"
          className="min-w-[240px]"
        />
      </div>

      <DataTable
        data={filteredRows}
        columns={columns}
        loading={overviewQuery.isLoading}
        error={overviewQuery.isError ? normalizeUnknownError(overviewQuery.error) : null}
        caption="Calendário de ofertas públicas iniciais nos Estados Unidos"
        onRowClick={(row) => navigate(buildStockDetailRoute(row.ticker, currency))}
        emptyState={
          <div className="space-y-3 py-4">
            <p className="m-0 text-[14px] text-muted">
              Nenhum IPO americano encontrado para os critérios selecionados.
            </p>
            {search || statusFilter !== 'ALL' ? (
              <button type="button" onClick={handleClear} className="btn btn--secondary">
                <RotateCcw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
                <span>Limpar filtros</span>
              </button>
            ) : null}
          </div>
        }
      />
    </div>
  );
}
