import type { ColumnDef } from '@tanstack/react-table';
import { Layers, RotateCcw } from 'lucide-react';
import { useState } from 'react';
import { Link } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { normalizeUnknownError } from '@/shared/api/problemDetail';
import { DataTable } from '@/shared/components/DataTable';
import { ProblemDetailAlert } from '@/shared/components/ProblemDetailAlert';
import { formatExactDecimal } from '@/shared/utils/decimalFormat';
import { useEtfConstituentsQuery, useEtfsQuery } from '../api/stocksQueries';
import type { EtfCategoryFilter, EtfSummaryDto } from '../api/stocksTypes';
import { FreshnessBanner } from '../components/FreshnessBanner';
import { NullableMetricCell } from '../components/NullableMetricCell';
import { SearchClearInput } from '../components/SearchClearInput';
import { SlideOverDrawer } from '../components/SlideOverDrawer';
import { SlidingTabs } from '../components/SlidingTabs';
import { buildStockDetailRoute, formatIsoDatePtBr } from '../components/stocksFormatters';

interface EtfRow extends EtfSummaryDto {
  id: string;
}

const CATEGORY_TABS: ReadonlyArray<{ id: EtfCategoryFilter; label: string }> = [
  { id: 'ALL', label: 'Todos' },
  { id: 'BROAD_INDEX', label: 'Índice amplo' },
  { id: 'THEMATIC', label: 'Temáticos' },
  { id: 'SECTOR', label: 'Setoriais' },
];

export function EtfsView() {
  const { currency } = useCurrency();
  const [category, setCategory] = useState<EtfCategoryFilter>('ALL');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [selectedEtf, setSelectedEtf] = useState<EtfSummaryDto | null>(null);
  const [constituentSearch, setConstituentSearch] = useState('');

  const etfsQuery = useEtfsQuery({
    category,
    q: search.trim() || undefined,
    page,
    size: 50,
  });

  const constituentsQuery = useEtfConstituentsQuery(selectedEtf?.ticker ?? null, {
    q: constituentSearch.trim() || undefined,
    page: 0,
    size: 50,
  });

  const rows: EtfRow[] = (etfsQuery.data?.items ?? []).map((item) => ({
    ...item,
    id: item.ticker,
  }));

  const handleClear = () => {
    setCategory('ALL');
    setSearch('');
    setPage(0);
  };

  const columns: ColumnDef<EtfRow, unknown>[] = [
    {
      id: 'ticker',
      accessorKey: 'ticker',
      header: 'ETF',
      cell: ({ row }) => (
        <div className="min-w-[160px]">
          <div className="tabular-nums-mono font-semibold text-ink">{row.original.ticker}</div>
          <div className="max-w-[240px] truncate text-[13px] text-muted">{row.original.name}</div>
        </div>
      ),
    },
    {
      id: 'themeLabelPt',
      accessorKey: 'themeLabelPt',
      header: 'Tema / Categoria',
      cell: ({ row }) => (
        <span className="rounded-[var(--radius-control)] border border-line bg-elevated px-2 py-0.5 text-[13px] text-muted">
          {row.original.themeLabelPt}
        </span>
      ),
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
      id: 'aumUsd',
      accessorKey: 'aumUsd',
      header: 'AUM',
      meta: { numeric: true },
      cell: ({ row }) => <NullableMetricCell value={row.original.aumUsd} kind="compactUsd" />,
    },
    {
      id: 'expenseRatioPct',
      accessorKey: 'expenseRatioPct',
      header: 'Taxa adm.',
      meta: { numeric: true },
      cell: ({ row }) => (
        <NullableMetricCell value={row.original.expenseRatioPct} kind="percentUnsigned" />
      ),
    },
    {
      id: 'dividendYieldPct',
      accessorKey: 'dividendYieldPct',
      header: 'Yield',
      meta: { numeric: true },
      cell: ({ row }) => (
        <NullableMetricCell value={row.original.dividendYieldPct} kind="percentUnsigned" />
      ),
    },
    {
      id: 'constituentsCount',
      accessorKey: 'constituentsCount',
      header: 'Ativos',
      meta: { numeric: true },
      cell: ({ row }) => (
        <button
          type="button"
          onClick={(event) => {
            event.stopPropagation();
            setSelectedEtf(row.original);
            setConstituentSearch('');
          }}
          className="inline-flex min-h-[32px] items-center gap-1.5 rounded-[var(--radius-control)] border border-line-strong bg-elevated px-2.5 text-[13px] font-medium text-ink transition-colors hover:border-action"
        >
          <Layers className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
          <span className="tabular-nums-mono">{row.original.constituentsCount}</span>
        </button>
      ),
    },
  ];

  return (
    <div className="space-y-4">
      <FreshnessBanner
        freshness={etfsQuery.data?.freshness}
        sourceLabel="ETFs Americanos (SEC N-PORT)"
        onRetry={() => void etfsQuery.refetch()}
        isRetrying={etfsQuery.isFetching}
      />

      <div className="panel-surface flex flex-wrap items-center justify-between gap-3 p-4">
        <SlidingTabs
          items={CATEGORY_TABS}
          activeId={category}
          onChange={(next) => {
            setCategory(next);
            setPage(0);
          }}
          ariaLabel="Filtrar ETFs por categoria"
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
            placeholder="Buscar ETF ou tema (ex.: SPY, QQQ, IA)"
            ariaLabel="Buscar ETFs americanos"
            className="min-w-[240px]"
          />
          {search || category !== 'ALL' ? (
            <button type="button" onClick={handleClear} className="btn btn--secondary">
              <RotateCcw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
              <span>Limpar filtros</span>
            </button>
          ) : null}
        </div>
      </div>

      <DataTable
        data={rows}
        columns={columns}
        loading={etfsQuery.isLoading}
        error={etfsQuery.isError ? normalizeUnknownError(etfsQuery.error) : null}
        caption="ETFs americanos de índices amplos, temáticos e setoriais"
        onRowClick={(row) => {
          setSelectedEtf(row);
          setConstituentSearch('');
        }}
        pagination={
          etfsQuery.data
            ? {
                page: etfsQuery.data.page,
                size: etfsQuery.data.size,
                totalElements: etfsQuery.data.totalElements,
                totalPages: etfsQuery.data.totalPages,
                onPageChange: setPage,
              }
            : undefined
        }
        emptyState={
          <div className="space-y-3 py-4">
            <p className="m-0 text-[14px] text-muted">
              Nenhum ETF encontrado para os critérios selecionados.
            </p>
            <button type="button" onClick={handleClear} className="btn btn--secondary">
              <RotateCcw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
              <span>Limpar filtros</span>
            </button>
          </div>
        }
      />

      <SlideOverDrawer
        open={selectedEtf !== null}
        title={selectedEtf ? `${selectedEtf.ticker} · ${selectedEtf.name}` : 'Constituintes do ETF'}
        subtitle={
          selectedEtf
            ? `${selectedEtf.themeLabelPt} · ${selectedEtf.constituentsCount} constituintes`
            : undefined
        }
        onClose={() => setSelectedEtf(null)}
      >
        <div className="space-y-4">
          <SearchClearInput
            value={constituentSearch}
            onChange={setConstituentSearch}
            placeholder="Filtrar ação constituinte"
            ariaLabel="Buscar constituinte do ETF"
          />

          {constituentsQuery.isError ? (
            <ProblemDetailAlert problem={normalizeUnknownError(constituentsQuery.error)} />
          ) : constituentsQuery.isLoading ? (
            <div className="t-skel space-y-2" aria-busy="true">
              {Array.from({ length: 6 }).map((_, idx) => (
                <div
                  key={`etf-c-skel-${idx}`}
                  className="t-skel-skeleton h-12 rounded-[var(--radius-control)] bg-elevated"
                />
              ))}
            </div>
          ) : (constituentsQuery.data?.items ?? []).length === 0 ? (
            <p className="m-0 py-6 text-center text-[14px] text-muted">
              Nenhum constituinte encontrado para este filtro.
            </p>
          ) : (
            <div className="overflow-x-auto rounded-[var(--radius-panel)] border border-line bg-elevated">
              <table className="w-full border-collapse text-left text-[13px]">
                <thead className="border-b border-line bg-surface text-muted">
                  <tr>
                    <th scope="col" className="px-3 py-2.5 font-medium">
                      Ativo
                    </th>
                    <th scope="col" className="px-3 py-2.5 text-right font-medium">
                      Peso %
                    </th>
                    <th scope="col" className="px-3 py-2.5 text-right font-medium">
                      Ações detidas
                    </th>
                    <th scope="col" className="px-3 py-2.5 text-right font-medium">
                      Referência
                    </th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {(constituentsQuery.data?.items ?? []).map((item) => (
                    <tr key={item.constituentTicker} className="hover:bg-surface">
                      <td className="px-3 py-2.5">
                        <Link
                          to={buildStockDetailRoute(item.constituentTicker, currency)}
                          onClick={() => setSelectedEtf(null)}
                          className="tabular-nums-mono font-semibold text-action-strong hover:underline"
                        >
                          {item.constituentTicker}
                        </Link>
                        <div className="max-w-[200px] truncate text-muted">
                          {item.constituentName}
                        </div>
                      </td>
                      <td className="tabular-nums-mono whitespace-nowrap px-3 py-2.5 text-right font-semibold text-ink">
                        <NullableMetricCell value={item.weightPct} kind="percentUnsigned" />
                      </td>
                      <td className="tabular-nums-mono whitespace-nowrap px-3 py-2.5 text-right text-muted">
                        {item.sharesHeld
                          ? formatExactDecimal(item.sharesHeld, { scale: 0, locale: 'pt-BR' })
                          : '—'}
                      </td>
                      <td className="tabular-nums-mono whitespace-nowrap px-3 py-2.5 text-right text-muted">
                        {formatIsoDatePtBr(item.asOfDate)}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      </SlideOverDrawer>
    </div>
  );
}
