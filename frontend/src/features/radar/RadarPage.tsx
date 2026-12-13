import type { SortingState } from '@tanstack/react-table';
import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useSearchParams } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { normalizeUnknownError } from '@/shared/api/problemDetail';
import { MarketSessionBadge } from '@/shared/components/MarketSessionBadge';
import { NonAdvisoryNotice } from '@/shared/components/NonAdvisoryNotice';
import { StaleDataBadge } from '@/shared/components/StaleDataBadge';
import { cn } from '@/shared/utils/cn';
import { normalizeCurrencyCode } from '@/shared/utils/quoteLink';
import {
  useRadarMacroQuery,
  useRadarMetadataQuery,
  useRadarViewQuery,
  useToggleRadarFavoriteMutation,
} from './api/radarQueries';
import {
  getRadarTabDefinition,
  type BaseFilterConditionPayload,
  type ChartOverlay,
  type RadarAssetRow,
  type RadarFilterCondition,
  type RadarViewId,
} from './api/radarTypes';
import { MacroHeaderBar } from './components/MacroHeaderBar';
import { QuickChartModal } from './components/QuickChartModal';
import { RadarFilterModal } from './components/RadarFilterModal';
import { RadarFilterToolbar } from './components/RadarFilterToolbar';
import { RadarSnapshotTable } from './components/RadarSnapshotTable';
import { RadarTabBar } from './components/RadarTabBar';

interface PerViewQueryState {
  conditions: RadarFilterCondition[];
  sort: string;
  page: number;
  size: number;
  onlyTriggered: boolean;
}

const DEFAULT_PAGE_SIZE = 50;

function createInitialPerViewState(): Record<RadarViewId, PerViewQueryState> {
  return {
    'btc-alt': { conditions: [], sort: 'rank,asc', page: 0, size: DEFAULT_PAGE_SIZE, onlyTriggered: true },
    performance: { conditions: [], sort: 'rank,asc', page: 0, size: DEFAULT_PAGE_SIZE, onlyTriggered: true },
    trends: { conditions: [], sort: 'rank,asc', page: 0, size: DEFAULT_PAGE_SIZE, onlyTriggered: true },
    rsi: { conditions: [], sort: 'rank,asc', page: 0, size: DEFAULT_PAGE_SIZE, onlyTriggered: true },
    stochastic: { conditions: [], sort: 'rank,asc', page: 0, size: DEFAULT_PAGE_SIZE, onlyTriggered: true },
    supertrend: { conditions: [], sort: 'rank,asc', page: 0, size: DEFAULT_PAGE_SIZE, onlyTriggered: true },
    'attention-volume': {
      conditions: [],
      sort: 'attentionVolumeRatio,desc',
      page: 0,
      size: DEFAULT_PAGE_SIZE,
      onlyTriggered: true,
    },
    macd: { conditions: [], sort: 'rank,asc', page: 0, size: DEFAULT_PAGE_SIZE, onlyTriggered: true },
    bollinger: { conditions: [], sort: 'rank,asc', page: 0, size: DEFAULT_PAGE_SIZE, onlyTriggered: true },
    sma: { conditions: [], sort: 'rank,asc', page: 0, size: DEFAULT_PAGE_SIZE, onlyTriggered: true },
    ema: { conditions: [], sort: 'rank,asc', page: 0, size: DEFAULT_PAGE_SIZE, onlyTriggered: true },
    'support-resistance': { conditions: [], sort: 'rank,asc', page: 0, size: DEFAULT_PAGE_SIZE, onlyTriggered: true },
  };
}

function parseSortToTableState(sort: string): SortingState {
  const [field, dir] = sort.split(',');
  if (!field) {
    return [];
  }
  return [{ id: field, desc: dir === 'desc' }];
}

function formatTableSortToCanonical(sorting: SortingState, fallback: string): string {
  const first = sorting[0];
  if (!first) {
    return fallback;
  }
  return `${first.id},${first.desc ? 'desc' : 'asc'}`;
}

export function RadarPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const { currency: globalCurrency, displayTimezone, setLastActiveModule } = useCurrency();
  const filterButtonRef = useRef<HTMLButtonElement>(null);

  const quoteParam = searchParams.get('quote');
  const effectiveCurrency = normalizeCurrencyCode(quoteParam ?? globalCurrency);
  const urlSymbol = searchParams.get('symbol')?.trim().toUpperCase() || null;

  const [activeView, setActiveView] = useState<RadarViewId>('btc-alt');
  const [perViewState, setPerViewState] = useState<Record<RadarViewId, PerViewQueryState>>(
    createInitialPerViewState,
  );
  const [search, setSearch] = useState('');
  const [favoritesOnly, setFavoritesOnly] = useState(false);
  const [excludeStablecoins, setExcludeStablecoins] = useState(false);
  const [filterModalOpen, setFilterModalOpen] = useState(false);
  const [isFullscreen, setIsFullscreen] = useState(false);

  const [chartTarget, setChartTarget] = useState<{
    symbol: string;
    row: RadarAssetRow | null;
    overlays: ChartOverlay[];
  } | null>(() =>
    urlSymbol ? { symbol: urlSymbol, row: null, overlays: [] } : null,
  );

  useEffect(() => {
    setLastActiveModule('RADAR');
  }, [setLastActiveModule]);

  // Auto-open QuickChartModal when URL contains ?symbol=...
  useEffect(() => {
    if (urlSymbol) {
      setChartTarget((prev) => {
        if (prev && prev.symbol === urlSymbol) {
          return prev;
        }
        return {
          symbol: urlSymbol,
          row: null,
          overlays: getRadarTabDefinition(activeView).defaultOverlays,
        };
      });
    }
  }, [urlSymbol, activeView]);

  // ESC exits fullscreen when no modal is open
  useEffect(() => {
    if (!isFullscreen || filterModalOpen || chartTarget) {
      return;
    }
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        setIsFullscreen(false);
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isFullscreen, filterModalOpen, chartTarget]);

  const currentViewState = perViewState[activeView];
  const activeTabDef = getRadarTabDefinition(activeView);

  const macroQuery = useRadarMacroQuery();
  const metadataQuery = useRadarMetadataQuery();
  const favoriteMutation = useToggleRadarFavoriteMutation();

  const conditionsPayload = useMemo<BaseFilterConditionPayload[]>(
    () =>
      currentViewState.conditions.map(({ field, operator, value }) => ({
        field,
        operator,
        value,
      })),
    [currentViewState.conditions],
  );

  const snapshotsQuery = useRadarViewQuery({
    viewId: activeView,
    conditions: conditionsPayload,
    favoritesOnly,
    search: search.trim() || null,
    currency: effectiveCurrency,
    sort: currentViewState.sort,
    page: currentViewState.page,
    size: currentViewState.size,
    onlyTriggered: activeView === 'attention-volume' ? currentViewState.onlyTriggered : undefined,
  });

  const visibleRows = useMemo(() => {
    const items = snapshotsQuery.data?.items ?? [];
    if (!excludeStablecoins) {
      return items;
    }
    return items.filter((item) => !item.isStablecoin);
  }, [snapshotsQuery.data?.items, excludeStablecoins]);

  const displayedTotalElements = useMemo(() => {
    if (!snapshotsQuery.data) {
      return 0;
    }
    if (!excludeStablecoins) {
      return snapshotsQuery.data.totalElements;
    }
    const hiddenOnPage = snapshotsQuery.data.items.length - visibleRows.length;
    return Math.max(0, snapshotsQuery.data.totalElements - hiddenOnPage);
  }, [snapshotsQuery.data, excludeStablecoins, visibleRows.length]);

  const quickSymbols = useMemo(() => {
    const seen = new Set<string>();
    const list: Array<{ symbol: string; name: string }> = [];
    for (const row of visibleRows) {
      if (!seen.has(row.symbol)) {
        seen.add(row.symbol);
        list.push({ symbol: row.symbol, name: row.name });
      }
    }
    return list;
  }, [visibleRows]);

  const activeMetadataColumns = useMemo(() => {
    const views = metadataQuery.data?.views ?? [];
    const endpoint = activeTabDef.apiEndpoint;
    const match = views.find(
      (v) =>
        v.viewKey.toLowerCase() === activeView ||
        (endpoint !== null && v.endpoint.includes(`/${endpoint}/query`)),
    );
    return match?.filterableColumns;
  }, [metadataQuery.data?.views, activeView, activeTabDef.apiEndpoint]);

  const updateCurrentView = useCallback(
    (updater: (prev: PerViewQueryState) => PerViewQueryState) => {
      setPerViewState((prev) => ({
        ...prev,
        [activeView]: updater(prev[activeView]),
      }));
    },
    [activeView],
  );

  const handleSelectView = useCallback((nextView: RadarViewId) => {
    setActiveView(nextView);
    setFilterModalOpen(false);
  }, []);

  const handleApplyConditions = useCallback(
    (nextConditions: RadarFilterCondition[]) => {
      updateCurrentView((prev) => ({
        ...prev,
        conditions: nextConditions,
        page: 0,
      }));
    },
    [updateCurrentView],
  );

  const handleRemoveCondition = useCallback(
    (conditionId: string) => {
      updateCurrentView((prev) => ({
        ...prev,
        conditions: prev.conditions.filter((c) => c.id !== conditionId),
        page: 0,
      }));
    },
    [updateCurrentView],
  );

  const handleClearCurrentFilters = useCallback(() => {
    setSearch('');
    updateCurrentView((prev) => ({
      ...prev,
      conditions: [],
      page: 0,
    }));
  }, [updateCurrentView]);

  const handleShowAllAssets = useCallback(() => {
    setFavoritesOnly(false);
    setExcludeStablecoins(false);
    setSearch('');
    updateCurrentView((prev) => ({
      ...prev,
      conditions: [],
      page: 0,
    }));
  }, [updateCurrentView]);

  const handleSortingChange = useCallback(
    (updater: SortingState | ((old: SortingState) => SortingState)) => {
      const currentSorting = parseSortToTableState(currentViewState.sort);
      const nextSorting = typeof updater === 'function' ? updater(currentSorting) : updater;
      const nextCanonicalSort = formatTableSortToCanonical(nextSorting, activeTabDef.defaultSort);
      updateCurrentView((prev) => ({
        ...prev,
        sort: nextCanonicalSort,
        page: 0,
      }));
    },
    [activeTabDef.defaultSort, currentViewState.sort, updateCurrentView],
  );

  const handleOpenChartForRow = useCallback(
    (row: RadarAssetRow) => {
      setChartTarget({
        symbol: row.symbol,
        row,
        overlays: activeTabDef.defaultOverlays,
      });
    },
    [activeTabDef.defaultOverlays],
  );

  const handleQuickOpenChart = useCallback(
    (symbol: string) => {
      const upper = symbol.toUpperCase();
      const matchedRow = visibleRows.find((r) => r.symbol.toUpperCase() === upper) ?? null;
      setChartTarget({
        symbol: upper,
        row: matchedRow,
        overlays: activeTabDef.defaultOverlays,
      });
    },
    [activeTabDef.defaultOverlays, visibleRows],
  );

  const handleCloseChart = useCallback(() => {
    setChartTarget(null);
    if (searchParams.has('symbol')) {
      const nextParams = new URLSearchParams(searchParams);
      nextParams.delete('symbol');
      setSearchParams(nextParams, { replace: true });
    }
  }, [searchParams, setSearchParams]);

  const handleToggleFavorite = useCallback(
    (symbol: string, nextFavorited: boolean) => {
      favoriteMutation.mutate({ symbol, nextFavorited });
    },
    [favoriteMutation],
  );

  const tableError = snapshotsQuery.isError ? normalizeUnknownError(snapshotsQuery.error) : null;
  const togglingSymbol = favoriteMutation.isPending
    ? (favoriteMutation.variables?.symbol ?? null)
    : null;

  return (
    <div
      className={cn(
        'space-y-5',
        isFullscreen && 'fixed inset-0 z-40 overflow-y-auto bg-canvas p-4 sm:p-6',
      )}
    >
      {/* Page Header */}
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div className="space-y-1">
          <h1 className="m-0 text-[22px] font-semibold tracking-[-0.025em] text-ink">
            Indicadores
          </h1>
          <p className="m-0 text-[14px] text-muted">
            {activeTabDef.shortDescription} · Cotação em{' '}
            <span className="tabular-nums-mono font-semibold text-ink">{effectiveCurrency}</span>.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <MarketSessionBadge session="CRYPTO_24_7" />
          {snapshotsQuery.data ? (
            <StaleDataBadge
              status={snapshotsQuery.data.dataStatus}
              stale={snapshotsQuery.data.stale}
              asOf={snapshotsQuery.data.asOf}
              timezone={displayTimezone}
            />
          ) : null}
        </div>
      </div>

      {/* Persistent Macro Header (4 KPI cards with isolated StaleDataBadge) */}
      <MacroHeaderBar
        data={macroQuery.data}
        loading={macroQuery.isLoading}
        error={macroQuery.isError ? macroQuery.error : null}
        timezone={displayTimezone}
      />

      {/* Unified 13 Sub-tabs Bar (Monitor + 12 Radar technical views) */}
      <RadarTabBar activeView={activeView} onSelectView={handleSelectView} />

      {/* Search, Toggles, Composable AND Filter Trigger & Chips */}
      <RadarFilterToolbar
        activeView={activeView}
        search={search}
        onSearchChange={(val) => {
          setSearch(val);
          updateCurrentView((prev) => ({ ...prev, page: 0 }));
        }}
        favoritesOnly={favoritesOnly}
        onFavoritesOnlyChange={(val) => {
          setFavoritesOnly(val);
          updateCurrentView((prev) => ({ ...prev, page: 0 }));
        }}
        excludeStablecoins={excludeStablecoins}
        onExcludeStablecoinsChange={setExcludeStablecoins}
        onlyTriggered={currentViewState.onlyTriggered}
        onOnlyTriggeredChange={(val) =>
          updateCurrentView((prev) => ({ ...prev, onlyTriggered: val, page: 0 }))
        }
        conditions={currentViewState.conditions}
        onOpenFilterModal={() => setFilterModalOpen(true)}
        onRemoveCondition={handleRemoveCondition}
        onClearAllFilters={handleClearCurrentFilters}
        totalElements={displayedTotalElements}
        quickSymbols={quickSymbols}
        onQuickOpenChart={handleQuickOpenChart}
        isFullscreen={isFullscreen}
        onToggleFullscreen={() => setIsFullscreen((prev) => !prev)}
        filterButtonRef={filterButtonRef}
      />

      {/* Dynamic Technical Snapshot DataTable */}
      <RadarSnapshotTable
        viewId={activeView}
        rows={visibleRows}
        currency={effectiveCurrency}
        loading={snapshotsQuery.isLoading}
        error={tableError}
        sorting={parseSortToTableState(currentViewState.sort)}
        onSortingChange={handleSortingChange}
        pagination={{
          page: snapshotsQuery.data?.page ?? currentViewState.page,
          size: snapshotsQuery.data?.size ?? currentViewState.size,
          totalElements: displayedTotalElements,
          totalPages: snapshotsQuery.data?.totalPages ?? 1,
          onPageChange: (nextPage) =>
            updateCurrentView((prev) => ({ ...prev, page: nextPage })),
        }}
        onRowClick={handleOpenChartForRow}
        onToggleFavorite={handleToggleFavorite}
        togglingSymbol={togglingSymbol}
        contradictoryFiltersDetected={Boolean(snapshotsQuery.data?.contradictoryFiltersDetected)}
        emptyReason={snapshotsQuery.data?.emptyReason ?? null}
        favoritesOnly={favoritesOnly}
        onClearFilters={handleClearCurrentFilters}
        onShowAllAssets={handleShowAllAssets}
      />

      {/* Mandatory Non-Advisory Disclaimer */}
      <NonAdvisoryNotice
        variant="banner"
        message={snapshotsQuery.data?.nonAdvisoryNotice ?? macroQuery.data?.nonAdvisoryNotice}
      />

      {/* Composable AND Filter Modal (Portal) */}
      <RadarFilterModal
        open={filterModalOpen}
        viewId={activeView}
        initialConditions={currentViewState.conditions}
        metadataColumns={activeMetadataColumns}
        onApply={handleApplyConditions}
        onClear={handleClearCurrentFilters}
        onClose={() => setFilterModalOpen(false)}
        returnFocusTo={filterButtonRef}
      />

      {/* Inline Quick Chart Modal (Portal + Lightweight Charts 5.3.0 addSeries) */}
      <QuickChartModal
        symbol={chartTarget?.symbol ?? null}
        assetContext={chartTarget?.row ?? null}
        defaultOverlays={chartTarget?.overlays ?? activeTabDef.defaultOverlays}
        currency={effectiveCurrency}
        timezone={displayTimezone}
        onClose={handleCloseChart}
      />
    </div>
  );
}

export default RadarPage;
