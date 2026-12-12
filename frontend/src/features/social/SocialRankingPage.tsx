import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { ColumnDef, SortingState, Updater } from '@tanstack/react-table';
import {
  ArrowUpRight,
  LineChart,
  Minus,
  RefreshCw,
  TrendingDown,
  TrendingUp,
  Users,
} from 'lucide-react';
import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { socialApi } from '@/shared/api/client';
import { isApiProblemError, normalizeUnknownError } from '@/shared/api/problemDetail';
import type {
  ProblemDetail,
  SocialRankingSort,
  SocialSignalSummary,
  SocialSourceStatusItem,
} from '@/shared/api/types';
import { DataTable } from '@/shared/components/DataTable';
import { NonAdvisoryNotice } from '@/shared/components/NonAdvisoryNotice';
import { StaleDataBadge } from '@/shared/components/StaleDataBadge';
import { cn } from '@/shared/utils/cn';
import {
  formatExactDecimal,
  formatExactPercent,
  formatIntegerCount,
  getDecimalDirection,
} from '@/shared/utils/decimalFormat';
import { AssetSocialDetailDrawer } from './AssetSocialDetailDrawer';
import { SocialSearchInput } from './SocialSearchInput';
import { SocialSourceDegradationBanner } from './SocialSourceDegradationBanner';
import {
  DEFAULT_SOCIAL_NON_ADVISORY_NOTICE,
  SOCIAL_SORT_OPTIONS,
  formatSourceNetworkLabel,
  resolveSocialChartNavigation,
  socialSortToTableState,
  tableStateToSocialSort,
} from './socialHelpers';

interface SocialRankingRow extends SocialSignalSummary {
  id: string;
}

const DEFAULT_PAGE_SIZE = 25;

export function SocialRankingPage() {
  const { currency, displayTimezone, setLastActiveModule } = useCurrency();
  const queryClient = useQueryClient();

  const [searchInput, setSearchInput] = useState('');
  const [sort, setSort] = useState<SocialRankingSort>('rank,asc');
  const [page, setPage] = useState(0);
  const [selectedSymbol, setSelectedSymbol] = useState<string | null>(null);
  const [overriddenSources, setOverriddenSources] = useState<SocialSourceStatusItem[] | null>(null);
  const [refreshError, setRefreshError] = useState<ProblemDetail | null>(null);
  const [retryAfterSeconds, setRetryAfterSeconds] = useState<number | null>(null);

  useEffect(() => {
    setLastActiveModule('SOCIAL');
  }, [setLastActiveModule]);

  const trimmedQuery = searchInput.trim();

  const rankingQuery = useQuery({
    queryKey: ['social', 'ranking', { q: trimmedQuery, sort, page, size: DEFAULT_PAGE_SIZE, currency }],
    queryFn: ({ signal }) =>
      socialApi.listRanking(
        {
          q: trimmedQuery || undefined,
          sort,
          page,
          size: DEFAULT_PAGE_SIZE,
        },
        { signal },
      ),
  });

  const refreshMutation = useMutation({
    mutationFn: () => socialApi.refreshSources(),
    onMutate: () => {
      setRefreshError(null);
      setRetryAfterSeconds(null);
    },
    onSuccess: (response) => {
      setOverriddenSources(response.sources);
      void queryClient.invalidateQueries({ queryKey: ['social'] });
    },
    onError: (error) => {
      setRefreshError(normalizeUnknownError(error));
      if (isApiProblemError(error)) {
        setRetryAfterSeconds(error.retryAfterSeconds);
      } else {
        setRetryAfterSeconds(null);
      }
    },
  });

  const rows: SocialRankingRow[] = (rankingQuery.data?.items ?? []).map((item) => ({
    ...item,
    id: item.assetSymbol,
  }));

  const selectedSummary =
    selectedSymbol !== null
      ? (rows.find((row) => row.assetSymbol === selectedSymbol) ?? null)
      : null;

  const activeSources = overriddenSources ?? rankingQuery.data?.sourceStatuses ?? [];
  const tableSorting = socialSortToTableState(sort);

  function handleSearchChange(nextValue: string) {
    setSearchInput(nextValue);
    setPage(0);
  }

  function handleSortingChange(updater: Updater<SortingState>) {
    const nextState = typeof updater === 'function' ? updater(tableSorting) : updater;
    const nextSort = tableStateToSocialSort(nextState, sort);
    setSort(nextSort);
    setPage(0);
  }

  function handleSortSelectChange(nextSort: SocialRankingSort) {
    setSort(nextSort);
    setPage(0);
  }

  function handleRetrySources() {
    refreshMutation.mutate();
  }

  const columns: ColumnDef<SocialRankingRow, unknown>[] = [
    {
      id: 'rankPosition',
      accessorKey: 'rankPosition',
      header: 'Rank',
      enableSorting: true,
      meta: { numeric: true },
      cell: ({ row }) => {
        const item = row.original;
        return (
          <div className="flex items-center justify-end gap-2">
            {item.trendingRank != null ? (
              <span className="rounded-[var(--radius-control)] border border-info/35 bg-info-tint px-1.5 py-0.5 font-mono text-[13px] font-medium text-info-text">
                T#{item.trendingRank}
              </span>
            ) : null}
            <span className="tabular-nums-mono font-semibold text-ink">#{item.rankPosition}</span>
          </div>
        );
      },
    },
    {
      id: 'assetSymbol',
      accessorKey: 'assetSymbol',
      header: 'Ativo',
      enableSorting: false,
      cell: ({ row }) => {
        const item = row.original;
        return (
          <div className="flex flex-col gap-0.5">
            <div className="flex items-center gap-2">
              <span className="font-mono text-[14px] font-semibold text-ink">
                {item.assetSymbol}
              </span>
              <span className="text-[14px] text-muted">{item.assetName}</span>
            </div>
            {item.contributingSources.length > 0 ? (
              <span className="text-[13px] text-muted">
                {item.contributingSources.map(formatSourceNetworkLabel).join(' · ')}
              </span>
            ) : null}
          </div>
        );
      },
    },
    {
      id: 'mentionCount',
      accessorKey: 'mentionCount',
      header: 'Menções',
      enableSorting: true,
      meta: { numeric: true },
      cell: ({ row }) => (
        <span className="tabular-nums-mono font-medium text-ink">
          {formatIntegerCount(row.original.mentionCount)}
        </span>
      ),
    },
    {
      id: 'interactionCount',
      accessorKey: 'interactionCount',
      header: 'Interações',
      enableSorting: true,
      meta: { numeric: true },
      cell: ({ row }) => (
        <span className="tabular-nums-mono font-medium text-ink">
          {formatIntegerCount(row.original.interactionCount)}
        </span>
      ),
    },
    {
      id: 'engagementScore',
      accessorKey: 'engagementScore',
      header: 'Engajamento',
      enableSorting: true,
      meta: { numeric: true },
      cell: ({ row }) => (
        <span className="tabular-nums-mono font-semibold text-ink">
          {formatExactDecimal(row.original.engagementScore, { scale: 2 })}
        </span>
      ),
    },
    {
      id: 'activityDeltaPct',
      accessorKey: 'activityDeltaPct',
      header: 'Variação 30m',
      enableSorting: true,
      meta: { numeric: true },
      cell: ({ row }) => {
        const delta = row.original.activityDeltaPct;
        const direction = getDecimalDirection(delta);
        const tone =
          direction === 'up'
            ? 'text-up'
            : direction === 'down'
              ? 'text-down-text'
              : 'text-muted';
        return (
          <span className={cn('tabular-nums-mono inline-flex items-center justify-end gap-1 font-medium', tone)}>
            {direction === 'up' ? (
              <TrendingUp className="h-3.5 w-3.5 shrink-0" strokeWidth={1.5} aria-hidden="true" />
            ) : direction === 'down' ? (
              <TrendingDown className="h-3.5 w-3.5 shrink-0" strokeWidth={1.5} aria-hidden="true" />
            ) : (
              <Minus className="h-3.5 w-3.5 shrink-0" strokeWidth={1.5} aria-hidden="true" />
            )}
            <span>{formatExactPercent(delta)}</span>
          </span>
        );
      },
    },
    {
      id: 'actions',
      header: 'Ações',
      enableSorting: false,
      cell: ({ row }) => {
        const item = row.original;
        const chartLink = resolveSocialChartNavigation(item.quoteNavigation, currency);
        return (
          <div className="flex items-center justify-end gap-2">
            <button
              type="button"
              onClick={(event) => {
                event.stopPropagation();
                setSelectedSymbol(item.assetSymbol);
              }}
              aria-label={`Ver influenciadores de ${item.assetSymbol}`}
              className="btn btn--secondary min-h-[36px] px-3 text-[13px]"
            >
              <Users className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
              <span>Influenciadores</span>
            </button>

            <Link
              to={chartLink.to}
              onClick={(event) => event.stopPropagation()}
              title={chartLink.pairNoticePtBr ?? `Abrir gráfico ${chartLink.pairLabel}`}
              aria-label={`Abrir gráfico de ${item.assetSymbol} em ${chartLink.resolvedCurrency}`}
              className="btn btn--secondary min-h-[36px] px-3 font-mono text-[13px] text-action-strong hover:text-action-hover"
            >
              <LineChart className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
              <span>{chartLink.pairLabel}</span>
              <ArrowUpRight className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
            </Link>
          </div>
        );
      },
    },
  ];

  const rankingError = rankingQuery.isError ? normalizeUnknownError(rankingQuery.error) : null;

  return (
    <div className="space-y-6">
      <header className="flex flex-wrap items-start justify-between gap-4">
        <div className="space-y-1">
          <h1 className="m-0 text-[22px] font-semibold tracking-[-0.025em] text-ink">Social</h1>
          <p className="m-0 text-[14px] text-muted">
            Ranking comunitário de criptoativos em fontes públicas gratuitas (cadência de 30 minutos).
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <span
            className="inline-flex items-center rounded-[var(--radius-control)] border border-line bg-surface px-2.5 py-1.5 font-mono text-[13px] font-medium text-ink"
            aria-label={`Moeda ativa de cotação: ${currency}`}
          >
            Cotação: {currency}
          </span>

          {rankingQuery.data ? (
            <StaleDataBadge
              status={rankingQuery.data.dataStatus}
              stale={rankingQuery.data.stale}
              asOf={rankingQuery.data.asOf}
              timezone={displayTimezone}
            />
          ) : null}

          <button
            type="button"
            onClick={handleRetrySources}
            disabled={refreshMutation.isPending}
            className="btn btn--secondary"
          >
            <RefreshCw
              className={cn('h-4 w-4', refreshMutation.isPending && 'animate-spin')}
              strokeWidth={1.5}
              aria-hidden="true"
            />
            <span>{refreshMutation.isPending ? 'Atualizando fontes...' : 'Atualizar fontes'}</span>
          </button>
        </div>
      </header>

      <SocialSourceDegradationBanner
        sources={activeSources}
        onRetry={handleRetrySources}
        isRetrying={refreshMutation.isPending}
        refreshError={refreshError}
        retryAfterSeconds={retryAfterSeconds}
        onDismissRefreshError={() => {
          setRefreshError(null);
          setRetryAfterSeconds(null);
        }}
      />

      <section
        aria-label="Controles de busca e ordenação do ranking social"
        className="panel-surface flex flex-col gap-3 p-4 md:flex-row md:items-center md:justify-between"
      >
        <div className="w-full md:max-w-md">
          <SocialSearchInput
            value={searchInput}
            onChange={handleSearchChange}
            disabled={rankingQuery.isError && !rankingQuery.data}
          />
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <label htmlFor="social-ranking-sort" className="text-[13px] font-medium text-muted">
            Ordenar por
          </label>
          <select
            id="social-ranking-sort"
            value={sort}
            onChange={(event) => handleSortSelectChange(event.target.value as SocialRankingSort)}
            className="min-h-[44px] rounded-[var(--radius-control)] border border-line-strong bg-elevated px-3 text-[14px] text-ink transition-colors hover:border-action focus:border-action focus:outline-none md:min-h-[40px]"
          >
            {SOCIAL_SORT_OPTIONS.map((option) => (
              <option key={option.value} value={option.value}>
                {option.label}
              </option>
            ))}
          </select>
        </div>
      </section>

      {rankingError ? (
        <div className="space-y-3">
          <DataTable
            data={rows}
            columns={columns}
            loading={false}
            error={rankingError}
            caption="Ranking social de criptoativos por engajamento comunitário"
          />
          <button
            type="button"
            onClick={() => void rankingQuery.refetch()}
            className="btn btn--secondary"
          >
            <RefreshCw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            <span>Tentar novamente</span>
          </button>
        </div>
      ) : (
        <DataTable
          data={rows}
          columns={columns}
          loading={rankingQuery.isLoading}
          error={null}
          caption="Ranking social de criptoativos por engajamento comunitário"
          sorting={tableSorting}
          onSortingChange={handleSortingChange}
          manualSorting
          onRowClick={(row) => setSelectedSymbol(row.assetSymbol)}
          pagination={
            rankingQuery.data
              ? {
                  page: rankingQuery.data.page,
                  size: rankingQuery.data.size,
                  totalElements: rankingQuery.data.totalElements,
                  totalPages: rankingQuery.data.totalPages,
                  onPageChange: (nextPage) => setPage(nextPage),
                }
              : undefined
          }
          emptyState={
            <div className="space-y-3 py-2">
              <p className="m-0 text-[15px] font-medium text-ink">
                {trimmedQuery
                  ? `Nenhum criptoativo encontrado para "${trimmedQuery}".`
                  : 'Nenhum sinal social disponível no momento.'}
              </p>
              <p className="m-0 text-[13px] text-muted">
                {trimmedQuery
                  ? 'Verifique o ticker ou nome pesquisado ou limpe o filtro para ver o ranking completo.'
                  : 'Clique em Atualizar fontes para consultar novamente as redes públicas gratuitas.'}
              </p>
              {trimmedQuery ? (
                <div>
                  <button
                    type="button"
                    onClick={() => handleSearchChange('')}
                    className="btn btn--secondary"
                  >
                    Limpar busca
                  </button>
                </div>
              ) : null}
            </div>
          }
        />
      )}

      <NonAdvisoryNotice
        variant="banner"
        message={rankingQuery.data?.nonAdvisoryNotice ?? DEFAULT_SOCIAL_NON_ADVISORY_NOTICE}
      />

      <AssetSocialDetailDrawer
        symbol={selectedSymbol}
        initialSummary={selectedSummary}
        fallbackSources={activeSources}
        onClose={() => setSelectedSymbol(null)}
        onRetrySources={handleRetrySources}
        isRetryingSources={refreshMutation.isPending}
        refreshError={refreshError}
        retryAfterSeconds={retryAfterSeconds}
      />
    </div>
  );
}

export default SocialRankingPage;
