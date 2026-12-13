import type { ColumnDef } from '@tanstack/react-table';
import { RotateCcw } from 'lucide-react';
import { useState } from 'react';
import { useNavigate } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { normalizeUnknownError } from '@/shared/api/problemDetail';
import { DataTable } from '@/shared/components/DataTable';
import { cn } from '@/shared/utils/cn';
import { useEarningsCalendarQuery } from '../api/stocksQueries';
import type {
  EarningsEventDto,
  EarningsHorizon,
  EarningsReleaseSession,
  EarningsStatusFilter,
} from '../api/stocksTypes';
import { FreshnessBanner } from '../components/FreshnessBanner';
import { NullableMetricCell } from '../components/NullableMetricCell';
import { SearchClearInput } from '../components/SearchClearInput';
import { SlidingTabs } from '../components/SlidingTabs';
import { buildStockDetailRoute, formatIsoDatePtBr } from '../components/stocksFormatters';

const HORIZON_TABS: ReadonlyArray<{ id: EarningsHorizon; label: string }> = [
  { id: 'TODAY', label: 'Hoje' },
  { id: 'NEXT_7_DAYS', label: 'Próximos 7 dias' },
  { id: 'NEXT_30_DAYS', label: 'Próximos 30 dias' },
  { id: 'ALL', label: 'Todos' },
];

const SESSION_LABEL: Record<EarningsReleaseSession, string> = {
  BMO: 'Antes da abertura',
  AMC: 'Após fechamento',
  DMT: 'Durante o pregão',
  TBD: 'Horário a definir',
};

export function EarningsCalendarView() {
  const { currency } = useCurrency();
  const navigate = useNavigate();

  const [horizon, setHorizon] = useState<EarningsHorizon>('TODAY');
  const [status, setStatus] = useState<EarningsStatusFilter>('ALL');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);

  const query = useEarningsCalendarQuery({
    horizon,
    status,
    search: search.trim() || undefined,
    page,
    size: 50,
  });

  const rows: EarningsEventDto[] = query.data?.items ?? [];

  const handleClear = () => {
    setHorizon('ALL');
    setStatus('ALL');
    setSearch('');
    setPage(0);
  };

  const columns: ColumnDef<EarningsEventDto, unknown>[] = [
    {
      id: 'ticker',
      accessorKey: 'ticker',
      header: 'Empresa',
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
      id: 'reportDate',
      accessorKey: 'reportDate',
      header: 'Data / Sessão',
      cell: ({ row }) => (
        <div className="space-y-0.5">
          <div className="tabular-nums-mono text-[13px] text-ink">
            {formatIsoDatePtBr(row.original.reportDate)} · {row.original.fiscalQuarter}
          </div>
          <div className="text-[13px] text-muted">
            {SESSION_LABEL[row.original.releaseSession]}
          </div>
        </div>
      ),
    },
    {
      id: 'status',
      accessorKey: 'status',
      header: 'Status',
      cell: ({ row }) => (
        <span
          className={cn(
            'inline-flex rounded-[var(--radius-control)] border px-2 py-0.5 text-[13px] font-medium',
            row.original.status === 'REPORTED'
              ? 'border-up/35 bg-action-tint text-action-strong'
              : 'border-line-strong bg-elevated text-muted',
          )}
        >
          {row.original.status === 'REPORTED' ? 'Divulgado' : 'Aguardando'}
        </span>
      ),
    },
    {
      id: 'epsEstimate',
      accessorKey: 'epsEstimate',
      header: 'EPS est.',
      meta: { numeric: true },
      cell: ({ row }) => <NullableMetricCell value={row.original.epsEstimate} kind="usd" />,
    },
    {
      id: 'epsActual',
      accessorKey: 'epsActual',
      header: 'EPS real',
      meta: { numeric: true },
      cell: ({ row }) => (
        <NullableMetricCell
          value={row.original.epsActual}
          kind="usd"
          emptyTooltip="Aguardando divulgação do resultado"
        />
      ),
    },
    {
      id: 'epsSurprisePct',
      accessorKey: 'epsSurprisePct',
      header: 'Surpresa EPS',
      meta: { numeric: true },
      cell: ({ row }) => (
        <NullableMetricCell
          value={row.original.epsSurprisePct}
          kind="percent"
          colorBySign
          showDirectionIcon
        />
      ),
    },
    {
      id: 'revenueEstimateUsd',
      accessorKey: 'revenueEstimateUsd',
      header: 'Receita est.',
      meta: { numeric: true },
      cell: ({ row }) => (
        <NullableMetricCell value={row.original.revenueEstimateUsd} kind="compactUsd" />
      ),
    },
    {
      id: 'revenueActualUsd',
      accessorKey: 'revenueActualUsd',
      header: 'Receita real',
      meta: { numeric: true },
      cell: ({ row }) => (
        <NullableMetricCell value={row.original.revenueActualUsd} kind="compactUsd" />
      ),
    },
    {
      id: 'priceReactionPct',
      accessorKey: 'priceReactionPct',
      header: 'Reação preço',
      meta: { numeric: true },
      cell: ({ row }) => (
        <NullableMetricCell
          value={row.original.priceReactionPct}
          kind="percent"
          colorBySign
          showDirectionIcon
          emptyTooltip="Reação pós-balanço pendente"
        />
      ),
    },
  ];

  return (
    <div className="space-y-4">
      <FreshnessBanner
        freshness={query.data?.freshness}
        sourceLabel="Calendário de Balanços EUA"
        onRetry={() => void query.refetch()}
        isRetrying={query.isFetching}
      />

      <div className="panel-surface flex flex-wrap items-end justify-between gap-3 p-4">
        <SlidingTabs
          items={HORIZON_TABS}
          activeId={horizon}
          onChange={(next) => {
            setHorizon(next);
            setPage(0);
          }}
          ariaLabel="Horizonte de balanços"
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
            placeholder="Filtrar empresa ou ticker"
            ariaLabel="Buscar empresa no calendário de balanços"
            className="min-w-[220px]"
          />

          <select
            aria-label="Filtrar status do balanço"
            value={status}
            onChange={(event) => {
              setStatus(event.target.value as EarningsStatusFilter);
              setPage(0);
            }}
            className="min-h-[44px] rounded-[var(--radius-control)] border border-line-strong bg-elevated px-3 text-[14px] text-ink md:min-h-[40px]"
          >
            <option value="ALL">Todos os status</option>
            <option value="SCHEDULED">Agendado</option>
            <option value="REPORTED">Divulgado</option>
          </select>
        </div>
      </div>

      <DataTable
        data={rows}
        columns={columns}
        loading={query.isLoading}
        error={query.isError ? normalizeUnknownError(query.error) : null}
        caption="Agenda e resultados de balanços trimestrais nos EUA"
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
              Nenhum balanço encontrado para o horizonte e filtros selecionados.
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
