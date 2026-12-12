import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Clock,
  LayoutGrid,
  List,
  Newspaper,
  RefreshCw,
  X,
} from 'lucide-react';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { newsApi } from '@/shared/api/client';
import { normalizeUnknownError } from '@/shared/api/problemDetail';
import type {
  NewsCategory,
  NewsItemResponse,
  NewsRefreshStatusResponse,
  ProblemDetail,
} from '@/shared/api/types';
import { NonAdvisoryNotice } from '@/shared/components/NonAdvisoryNotice';
import { ProblemDetailAlert } from '@/shared/components/ProblemDetailAlert';
import { StaleDataBadge } from '@/shared/components/StaleDataBadge';
import AnimatedList, { type AnimatedListEntry } from '@/shared/components/reactbits/AnimatedList';
import { cn } from '@/shared/utils/cn';
import { formatIntegerCount, formatTimestampBrt } from '@/shared/utils/decimalFormat';
import { EmptyNewsState } from './EmptyNewsState';
import { NewsCard } from './NewsCard';
import { NewsFilterBar } from './NewsFilterBar';
import { formatNewsPublishedAt, getNewsCategoryLabel, isNewsCategory } from './newsCategories';

type FeedViewMode = 'cards' | 'compact';

const PAGE_SIZE = 20;
const FILTER_DEBOUNCE_MS = 150;

function useDocumentThemeMode(): 'dark' | 'light' {
  const [themeMode, setThemeMode] = useState<'dark' | 'light'>(() => {
    if (typeof document === 'undefined') {
      return 'dark';
    }
    return document.documentElement.getAttribute('data-theme') === 'light' ? 'light' : 'dark';
  });

  useEffect(() => {
    if (typeof document === 'undefined' || typeof MutationObserver === 'undefined') {
      return;
    }
    const root = document.documentElement;
    const sync = () => {
      setThemeMode(root.getAttribute('data-theme') === 'light' ? 'light' : 'dark');
    };
    sync();
    const observer = new MutationObserver(sync);
    observer.observe(root, { attributes: true, attributeFilter: ['data-theme'] });
    return () => observer.disconnect();
  }, []);

  return themeMode;
}

function NewsFeedSkeletonList() {
  return (
    <div
      aria-busy="true"
      aria-label="Carregando notícias de mercado"
      className="space-y-4"
    >
      {[0, 1, 2, 3].map((slot) => (
        <div key={slot} className="t-skel h-[184px] w-full">
          <div className="t-skel-skeleton is-pulsing panel-elevated flex flex-col justify-between p-5">
            <div className="flex items-center justify-between gap-3">
              <div className="h-4 w-48 rounded-[var(--radius-control)] bg-surface" />
              <div className="h-5 w-24 rounded-[var(--radius-control)] bg-surface" />
            </div>
            <div className="space-y-2">
              <div className="h-5 w-4/5 rounded-[var(--radius-control)] bg-surface" />
              <div className="h-4 w-full rounded-[var(--radius-control)] bg-surface" />
              <div className="h-4 w-2/3 rounded-[var(--radius-control)] bg-surface" />
            </div>
            <div className="flex items-center justify-between border-t border-line pt-3">
              <div className="h-7 w-44 rounded-[var(--radius-control)] bg-surface" />
              <div className="h-5 w-36 rounded-[var(--radius-control)] bg-surface" />
            </div>
          </div>
        </div>
      ))}
    </div>
  );
}

export function NewsFeedPage() {
  const { currency, displayTimezone, setLastActiveModule } = useCurrency();
  const themeMode = useDocumentThemeMode();
  const queryClient = useQueryClient();
  const [searchParams, setSearchParams] = useSearchParams();

  const initialQuery = searchParams.get('q') ?? '';
  const initialSymbol = (searchParams.get('symbol') ?? '').toUpperCase();
  const rawInitialCategory = searchParams.get('category');
  const initialCategory: NewsCategory | undefined = isNewsCategory(rawInitialCategory)
    ? rawInitialCategory
    : undefined;
  const initialPage = Math.max(0, Number.parseInt(searchParams.get('page') ?? '0', 10) || 0);

  const [queryInput, setQueryInput] = useState<string>(initialQuery);
  const [symbolInput, setSymbolInput] = useState<string>(initialSymbol);
  const [appliedQuery, setAppliedQuery] = useState<string>(initialQuery.trim());
  const [appliedSymbol, setAppliedSymbol] = useState<string>(initialSymbol.trim().toUpperCase());
  const [category, setCategory] = useState<NewsCategory | undefined>(initialCategory);
  const [page, setPage] = useState<number>(initialPage);
  const [viewMode, setViewMode] = useState<FeedViewMode>('cards');
  const [selectedCompactIndex, setSelectedCompactIndex] = useState<number>(0);

  const [refreshFeedback, setRefreshFeedback] = useState<NewsRefreshStatusResponse | null>(null);
  const [refreshError, setRefreshError] = useState<ProblemDetail | null>(null);
  const [refreshErrorShakeKey, setRefreshErrorShakeKey] = useState<number>(0);

  useEffect(() => {
    setLastActiveModule('NEWS');
  }, [setLastActiveModule]);

  // Debounce text & ticker filter inputs while keeping immediate flush on clear/submit.
  useEffect(() => {
    const nextQuery = queryInput.trim();
    const nextSymbol = symbolInput.trim().toUpperCase();

    if (nextQuery === appliedQuery && nextSymbol === appliedSymbol) {
      return;
    }

    const timer = window.setTimeout(() => {
      setAppliedQuery(nextQuery);
      setAppliedSymbol(nextSymbol);
      setPage(0);
    }, FILTER_DEBOUNCE_MS);

    return () => window.clearTimeout(timer);
  }, [queryInput, symbolInput, appliedQuery, appliedSymbol]);

  // Synchronize active filters into URL search parameters without polluting history stack.
  useEffect(() => {
    const nextParams = new URLSearchParams();
    if (appliedQuery) {
      nextParams.set('q', appliedQuery);
    }
    if (appliedSymbol) {
      nextParams.set('symbol', appliedSymbol);
    }
    if (category) {
      nextParams.set('category', category);
    }
    if (page > 0) {
      nextParams.set('page', String(page));
    }

    if (nextParams.toString() !== searchParams.toString()) {
      setSearchParams(nextParams, { replace: true });
    }
  }, [appliedQuery, appliedSymbol, category, page, searchParams, setSearchParams]);

  const queryParams = useMemo(
    () => ({
      q: appliedQuery || undefined,
      symbol: appliedSymbol || undefined,
      category,
      page,
      size: PAGE_SIZE,
    }),
    [appliedQuery, appliedSymbol, category, page],
  );

  const newsQuery = useQuery({
    queryKey: ['news', 'list', queryParams, currency],
    queryFn: ({ signal }) => newsApi.listNews(queryParams, { signal }),
    placeholderData: keepPreviousData,
  });

  const refreshMutation = useMutation({
    mutationFn: () => newsApi.refreshNews(),
    onMutate: () => {
      setRefreshError(null);
    },
    onSuccess: async (status) => {
      setRefreshFeedback(status);
      await queryClient.invalidateQueries({ queryKey: ['news', 'list'] });
    },
    onError: (error) => {
      setRefreshFeedback(null);
      setRefreshError(normalizeUnknownError(error));
      setRefreshErrorShakeKey((current) => current + 1);
    },
  });

  const handleClearFilters = useCallback(() => {
    setQueryInput('');
    setSymbolInput('');
    setAppliedQuery('');
    setAppliedSymbol('');
    setCategory(undefined);
    setPage(0);
  }, []);

  const handleImmediateSearchSubmit = useCallback(() => {
    setAppliedQuery(queryInput.trim());
    setAppliedSymbol(symbolInput.trim().toUpperCase());
    setPage(0);
  }, [queryInput, symbolInput]);

  const handleCategoryChange = useCallback((nextCategory: NewsCategory | undefined) => {
    setCategory(nextCategory);
    setPage(0);
  }, []);

  const handleManualRefresh = useCallback(() => {
    refreshMutation.mutate();
  }, [refreshMutation]);

  const data = newsQuery.data;
  const items: NewsItemResponse[] = data?.items ?? [];

  useEffect(() => {
    if (items.length === 0) {
      setSelectedCompactIndex(0);
    } else if (selectedCompactIndex >= items.length) {
      setSelectedCompactIndex(0);
    }
  }, [items.length, selectedCompactIndex]);

  const hasActiveFilters = Boolean(
    queryInput.trim() || symbolInput.trim() || appliedQuery || appliedSymbol || category,
  );
  const isInitialLoading = newsQuery.isPending && !data;
  const isInitialError = newsQuery.isError && !data;
  const isEmpty = Boolean(data && items.length === 0);

  const effectiveStale = Boolean(
    data?.stale ||
      data?.dataStatus === 'STALE' ||
      data?.dataStatus === 'PARTIAL' ||
      refreshFeedback?.stale,
  );

  const effectiveAsOf = refreshFeedback?.asOf ?? data?.asOf ?? null;
  const formattedAsOf = formatTimestampBrt(effectiveAsOf, displayTimezone);
  const staleBannerMessage =
    data?.staleNoticePtBr ??
    (refreshFeedback?.stale ? refreshFeedback.messagePtBr : null) ??
    'Atraso temporário na atualização do provedor de notícias. As publicações previamente carregadas permanecem visíveis abaixo.';

  const queryProblem: ProblemDetail | null = newsQuery.isError
    ? normalizeUnknownError(newsQuery.error)
    : null;

  const compactEntries: AnimatedListEntry[] = useMemo(
    () =>
      items.map((item) => {
        const ts = formatNewsPublishedAt(item.publishedAt, displayTimezone);
        return {
          id: item.id,
          icon: <Newspaper className="h-4 w-4 text-info" strokeWidth={1.5} aria-hidden="true" />,
          title: item.title,
          description: `${item.sourceName} · ${item.categories.map(getNewsCategoryLabel).join(', ')}`,
          meta: ts.relative ?? ts.absolute,
        };
      }),
    [items, displayTimezone],
  );

  const selectedCompactArticle = items[selectedCompactIndex] ?? items[0] ?? null;

  return (
    <div className="space-y-6">
      {/* Page header & operational status */}
      <header className="flex flex-col gap-4 lg:flex-row lg:items-start lg:justify-between">
        <div className="space-y-1">
          <h1 className="m-0 text-[22px] font-semibold tracking-[-0.025em] text-ink">
            Notícias
          </h1>
          <p className="m-0 max-w-[65ch] text-[14px] leading-relaxed text-muted">
            Central curada de notícias macro e cripto (Monitor → Notícias). Clique nos ativos citados para abrir gráficos preservando sua moeda global ({currency}).
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          {data ? (
            <StaleDataBadge
              status={data.dataStatus}
              asOf={effectiveAsOf}
              timezone={displayTimezone}
              stale={effectiveStale}
            />
          ) : null}

          <button
            type="button"
            onClick={handleManualRefresh}
            disabled={refreshMutation.isPending}
            className="btn btn--secondary"
          >
            <RefreshCw
              className={cn('h-4 w-4', refreshMutation.isPending && 'animate-spin')}
              strokeWidth={1.5}
              aria-hidden="true"
            />
            <span>{refreshMutation.isPending ? 'Atualizando...' : 'Atualizar notícias'}</span>
          </button>

          <div
            role="group"
            aria-label="Modo de exibição do feed"
            className="inline-flex rounded-[var(--radius-control)] border border-line bg-surface p-0.5"
          >
            <button
              type="button"
              aria-pressed={viewMode === 'cards'}
              onClick={() => setViewMode('cards')}
              className={cn(
                'inline-flex min-h-[38px] items-center gap-1.5 rounded-[var(--radius-control)] px-2.5 text-[13px] font-medium transition-colors md:min-h-[34px]',
                viewMode === 'cards'
                  ? 'bg-action-tint text-action-strong'
                  : 'text-muted hover:text-ink',
              )}
            >
              <LayoutGrid className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
              <span>Cartões</span>
            </button>
            <button
              type="button"
              aria-pressed={viewMode === 'compact'}
              onClick={() => setViewMode('compact')}
              className={cn(
                'inline-flex min-h-[38px] items-center gap-1.5 rounded-[var(--radius-control)] px-2.5 text-[13px] font-medium transition-colors md:min-h-[34px]',
                viewMode === 'compact'
                  ? 'bg-action-tint text-action-strong'
                  : 'text-muted hover:text-ink',
              )}
            >
              <List className="h-3.5 w-3.5" strokeWidth={1.5} aria-hidden="true" />
              <span>Lista rápida</span>
            </button>
          </div>
        </div>
      </header>

      {/* Filters bar */}
      <NewsFilterBar
        query={queryInput}
        symbol={symbolInput}
        category={category}
        totalElements={data?.totalElements}
        hasActiveFilters={hasActiveFilters}
        hideClearAction={isEmpty}
        isFetching={newsQuery.isFetching && !isInitialLoading}
        onQueryChange={setQueryInput}
        onSymbolChange={setSymbolInput}
        onCategoryChange={handleCategoryChange}
        onClearFilters={handleClearFilters}
        onSubmitSearch={handleImmediateSearchSubmit}
      />

      {/* Discrete stale-while-revalidate banner preserving previously loaded articles */}
      {effectiveStale && data ? (
        <div
          role="status"
          aria-live="polite"
          className="flex flex-col gap-3 rounded-[var(--radius-panel)] border border-warn/40 bg-surface px-4 py-3 text-[14px] sm:flex-row sm:items-center sm:justify-between"
        >
          <div className="flex items-start gap-2.5">
            <Clock
              className="mt-0.5 h-4 w-4 shrink-0 text-warn"
              strokeWidth={1.5}
              aria-hidden="true"
            />
            <div className="space-y-0.5">
              <p className="m-0 font-medium text-ink">{staleBannerMessage}</p>
              <p className="m-0 tabular-nums-mono text-[13px] text-muted">
                Última atualização preservada: {formattedAsOf.display}
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={handleManualRefresh}
            disabled={refreshMutation.isPending}
            className="btn btn--secondary shrink-0"
          >
            <RefreshCw
              className={cn('h-4 w-4', refreshMutation.isPending && 'animate-spin')}
              strokeWidth={1.5}
              aria-hidden="true"
            />
            <span>Atualizar agora</span>
          </button>
        </div>
      ) : null}

      {/* Positive manual refresh confirmation */}
      {refreshFeedback && !refreshFeedback.stale ? (
        <div
          role="status"
          aria-live="polite"
          className="flex items-center justify-between gap-3 rounded-[var(--radius-panel)] border border-up/35 bg-surface px-4 py-3 text-[14px]"
        >
          <div className="flex items-center gap-2.5">
            <CheckCircle2
              className="h-4 w-4 shrink-0 text-up"
              strokeWidth={1.5}
              aria-hidden="true"
            />
            <span className="text-ink">
              {refreshFeedback.messagePtBr}{' '}
              <span className="tabular-nums-mono text-[13px] text-muted">
                ({formatIntegerCount(refreshFeedback.newlyIngestedCount)} novas)
              </span>
            </span>
          </div>
          <button
            type="button"
            onClick={() => setRefreshFeedback(null)}
            aria-label="Fechar confirmação de atualização"
            className="inline-flex h-8 w-8 shrink-0 items-center justify-center rounded-[var(--radius-control)] text-muted transition-colors hover:bg-elevated hover:text-ink"
          >
            <X className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
          </button>
        </div>
      ) : null}

      {/* Manual refresh RFC 9457 error (preserves existing news below) */}
      {refreshError ? (
        <ProblemDetailAlert
          problem={refreshError}
          shakeKey={refreshErrorShakeKey}
          onDismiss={() => setRefreshError(null)}
        />
      ) : null}

      {/* Background query error while keeping previously loaded news visible */}
      {newsQuery.isError && data ? (
        <ProblemDetailAlert problem={queryProblem} />
      ) : null}

      {/* Main content states: loading / initial error / empty / feed */}
      {isInitialLoading ? (
        <NewsFeedSkeletonList />
      ) : isInitialError ? (
        <div className="space-y-3">
          <ProblemDetailAlert problem={queryProblem} />
          <div>
            <button
              type="button"
              onClick={() => {
                void newsQuery.refetch();
              }}
              className="btn btn--primary"
            >
              <RefreshCw className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
              <span>Tentar novamente</span>
            </button>
          </div>
        </div>
      ) : isEmpty ? (
        <EmptyNewsState
          hasActiveFilters={hasActiveFilters}
          query={appliedQuery || queryInput}
          symbol={appliedSymbol || symbolInput}
          category={category}
          onClearFilters={handleClearFilters}
          onRefresh={handleManualRefresh}
          isRefreshing={refreshMutation.isPending}
        />
      ) : viewMode === 'compact' ? (
        <section
          aria-label="Feed rápido de notícias"
          className="grid grid-cols-1 gap-4 xl:grid-cols-[minmax(0,420px)_minmax(0,1fr)]"
        >
          <AnimatedList
            items={compactEntries}
            initialSelectedIndex={selectedCompactIndex}
            onItemSelect={(_item, index) => setSelectedCompactIndex(index)}
            selectOnHover={false}
            animation="fade"
            showGradients={false}
            frame={false}
            theme={themeMode}
            width="100%"
            maxHeight={520}
            radius={10}
            gap={8}
            renderItem={(rawItem) => {
              const entry =
                rawItem !== null && typeof rawItem === 'object'
                  ? rawItem
                  : { title: String(rawItem) };
              return (
                <div className="flex min-w-0 flex-1 items-start gap-3">
                  <span className="mt-0.5 inline-flex h-8 w-8 shrink-0 items-center justify-center rounded-[var(--radius-control)] border border-line bg-surface">
                    {entry.icon}
                  </span>
                  <div className="min-w-0 flex-1 space-y-0.5">
                    <p className="m-0 line-clamp-2 text-[14px] font-medium leading-snug text-ink">
                      {entry.title}
                    </p>
                    {entry.description ? (
                      <p className="m-0 truncate text-[13px] text-muted">{entry.description}</p>
                    ) : null}
                  </div>
                  {entry.meta ? (
                    <span className="shrink-0 tabular-nums-mono text-[13px] text-muted">
                      {entry.meta}
                    </span>
                  ) : null}
                </div>
              );
            }}
          />

          {selectedCompactArticle ? (
            <div className="t-panel-slide" data-open="true">
              <NewsCard
                item={selectedCompactArticle}
                preferredCurrency={currency}
                displayTimezone={displayTimezone}
              />
            </div>
          ) : null}
        </section>
      ) : (
        <section aria-label="Lista de notícias de mercado" className="space-y-4">
          <ul className="m-0 list-none space-y-4 p-0">
            {items.map((item) => (
              <li key={item.id}>
                <NewsCard
                  item={item}
                  preferredCurrency={currency}
                  displayTimezone={displayTimezone}
                />
              </li>
            ))}
          </ul>
        </section>
      )}

      {/* Pagination */}
      {data && data.totalPages > 1 ? (
        <nav
          aria-label="Paginação de notícias"
          className="panel-surface flex flex-wrap items-center justify-between gap-3 px-4 py-3"
        >
          <p className="m-0 tabular-nums-mono text-[13px] text-muted">
            Página {formatIntegerCount(data.page + 1)} de {formatIntegerCount(data.totalPages)} ·{' '}
            {formatIntegerCount(data.totalElements)} resultados
          </p>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => setPage((current) => Math.max(0, current - 1))}
              disabled={page <= 0 || newsQuery.isFetching}
              className="btn btn--secondary"
            >
              <ChevronLeft className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
              <span>Anterior</span>
            </button>

            <button
              type="button"
              onClick={() =>
                setPage((current) =>
                  data.totalPages > 0 ? Math.min(data.totalPages - 1, current + 1) : current,
                )
              }
              disabled={page + 1 >= data.totalPages || newsQuery.isFetching}
              className="btn btn--secondary"
            >
              <span>Próxima</span>
              <ChevronRight className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            </button>
          </div>
        </nav>
      ) : null}

      {/* Mandatory non-advisory posture banner */}
      <NonAdvisoryNotice message={data?.nonAdvisoryNotice} variant="banner" />
    </div>
  );
}

export default NewsFeedPage;
