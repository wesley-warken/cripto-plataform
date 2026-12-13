import { GitCompareArrows } from 'lucide-react';
import { useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { MarketSessionBadge } from '@/shared/components/MarketSessionBadge';
import { NonAdvisoryNotice } from '@/shared/components/NonAdvisoryNotice';
import { formatExactCurrency } from '@/shared/utils/decimalFormat';
import { useStocksOverviewQuery, useTickerSearchQuery } from './api/stocksQueries';
import type { StocksSubviewId } from './api/stocksTypes';
import { CompareStocksDrawer } from './components/CompareStocksDrawer';
import { SearchClearInput } from './components/SearchClearInput';
import { SlidingTabs, type SlidingTabItem } from './components/SlidingTabs';
import { buildStockDetailRoute, mapUsSessionToBadgeKind } from './components/stocksFormatters';
import { AccelerationView } from './views/AccelerationView';
import { CorporateNewsView } from './views/CorporateNewsView';
import { DailyReportsView } from './views/DailyReportsView';
import { DividendsView } from './views/DividendsView';
import { EarningsCalendarView } from './views/EarningsCalendarView';
import { EconomicCalendarView } from './views/EconomicCalendarView';
import { EtfsView } from './views/EtfsView';
import { Funds13fView } from './views/Funds13fView';
import { InsidersView } from './views/InsidersView';
import { IposView } from './views/IposView';
import { MarketScreenerView } from './views/MarketScreenerView';
import { OverviewView } from './views/OverviewView';
import { SectorsView } from './views/SectorsView';

export { StockDetailPage } from './StockDetailPage';

const STOCKS_SUBVIEW_TABS: ReadonlyArray<SlidingTabItem<StocksSubviewId>> = [
  { id: 'overview', label: 'Visão Geral' },
  { id: 'market', label: 'Mercado' },
  { id: 'sectors', label: 'Setores' },
  { id: 'earnings', label: 'Balanços' },
  { id: 'economic', label: 'Econômico' },
  { id: 'ipos', label: 'IPOs' },
  { id: 'news', label: 'Notícias' },
  { id: 'insiders', label: 'Insiders' },
  { id: 'funds', label: 'Fundos 13F' },
  { id: 'etfs', label: 'ETFs' },
  { id: 'dividends', label: 'Dividendos' },
  { id: 'acceleration', label: 'Aceleração' },
  { id: 'reports', label: 'Relatórios' },
];

const VALID_SUBVIEW_IDS: ReadonlySet<StocksSubviewId> = new Set(
  STOCKS_SUBVIEW_TABS.map((tab) => tab.id),
);

function parseSubviewParam(raw: string | null): StocksSubviewId {
  if (raw && VALID_SUBVIEW_IDS.has(raw as StocksSubviewId)) {
    return raw as StocksSubviewId;
  }
  return 'overview';
}

export default function StocksPage() {
  const { currency } = useCurrency();
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();

  const activeSubview = parseSubviewParam(searchParams.get('tab'));
  const [globalSearch, setGlobalSearch] = useState('');
  const [searchDropdownOpen, setSearchDropdownOpen] = useState(false);
  const [compareOpen, setCompareOpen] = useState(false);

  const sessionOverviewQuery = useStocksOverviewQuery('DAY');
  const tickerSearchQuery = useTickerSearchQuery(
    { q: globalSearch, includeOnDemand: false, limit: 8 },
    searchDropdownOpen && globalSearch.trim().length > 0,
  );

  const usMacro = sessionOverviewQuery.data?.macroIndices.find(
    (idx) => idx.indexCode === 'SP500' || idx.indexCode === 'NASDAQ',
  );
  const sessionBadgeKind = mapUsSessionToBadgeKind(usMacro?.marketStatus);

  const handleSelectSubview = (next: StocksSubviewId) => {
    const updated = new URLSearchParams(searchParams);
    if (next === 'overview') {
      updated.delete('tab');
    } else {
      updated.set('tab', next);
    }
    setSearchParams(updated, { replace: true });
  };

  const handleJumpToDetail = (ticker: string) => {
    const clean = ticker.trim().toUpperCase();
    if (!clean) {
      return;
    }
    setGlobalSearch('');
    setSearchDropdownOpen(false);
    navigate(buildStockDetailRoute(clean, currency));
  };

  return (
    <div className="space-y-5">
      {/* Persistent Stocks Header */}
      <header className="space-y-4">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div className="space-y-1">
            <div className="flex flex-wrap items-center gap-2.5">
              <h1 className="m-0 text-[22px] font-semibold tracking-[-0.025em] text-ink">
                Stocks
              </h1>
              <MarketSessionBadge session={sessionBadgeKind} />
            </div>
            <p className="m-0 text-[14px] text-muted">
              {sessionOverviewQuery.data?.marketFocusLabelPt ??
                'Inteligência de ações americanas (Top 200 EUA e consulta sob demanda)'}{' '}
              · Referência{' '}
              <span className="tabular-nums-mono font-semibold text-ink">{currency}</span>
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2.5">
            <div className="relative min-w-[260px]">
              <SearchClearInput
                value={globalSearch}
                onChange={(val) => {
                  setGlobalSearch(val);
                  setSearchDropdownOpen(true);
                }}
                onFocus={() => setSearchDropdownOpen(true)}
                onBlur={() => window.setTimeout(() => setSearchDropdownOpen(false), 180)}
                onSubmit={() => handleJumpToDetail(globalSearch)}
                placeholder="Ir para ticker EUA (ex.: NVDA, AAPL, PLTR)"
                ariaLabel="Buscar ticker americano para abrir detalhe"
              />
              {searchDropdownOpen && globalSearch.trim().length > 0 ? (
                <div
                  role="listbox"
                  aria-label="Sugestões de ações americanas"
                  className="t-dropdown is-open absolute right-0 top-[calc(100%+6px)] z-40 w-full min-w-[280px] overflow-hidden rounded-[var(--radius-overlay)] border border-line-strong bg-elevated shadow-lg"
                >
                  {(tickerSearchQuery.data?.items ?? []).map((item) => (
                    <button
                      key={item.ticker}
                      type="button"
                      onMouseDown={(event) => {
                        event.preventDefault();
                        handleJumpToDetail(item.ticker);
                      }}
                      className="flex w-full items-center justify-between gap-2 px-3 py-2.5 text-left text-[13px] text-ink transition-colors hover:bg-surface"
                    >
                      <div className="min-w-0">
                        <span className="tabular-nums-mono font-semibold">{item.ticker}</span>
                        <span className="ml-2 truncate text-muted">{item.companyName}</span>
                      </div>
                      <span className="tabular-nums-mono shrink-0 text-muted">
                        {item.priceUsd ? formatExactCurrency(item.priceUsd, 'USD') : item.exchange}
                      </span>
                    </button>
                  ))}
                  <button
                    type="button"
                    onMouseDown={(event) => {
                      event.preventDefault();
                      handleJumpToDetail(globalSearch);
                    }}
                    className="flex w-full items-center justify-between border-t border-line bg-surface px-3 py-2.5 text-left text-[13px] font-medium text-action-strong hover:bg-elevated"
                  >
                    <span>Abrir detalhe de {globalSearch.trim().toUpperCase()}</span>
                  </button>
                </div>
              ) : null}
            </div>

            <button
              type="button"
              onClick={() => setCompareOpen(true)}
              className="btn btn--secondary"
            >
              <GitCompareArrows className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
              <span>Comparar</span>
            </button>
          </div>
        </div>

        <NonAdvisoryNotice variant="inline" className="w-full" />

        {/* Responsive 13-Subview Sliding Tabs */}
        <SlidingTabs
          items={STOCKS_SUBVIEW_TABS}
          activeId={activeSubview}
          onChange={handleSelectSubview}
          ariaLabel="Subvisões de inteligência Stocks EUA"
        />
      </header>

      {/* Active Subview Content */}
      <section aria-label={`Subvisão ${activeSubview}`}>
        {activeSubview === 'overview' ? (
          <OverviewView onSelectSubview={handleSelectSubview} />
        ) : activeSubview === 'market' ? (
          <MarketScreenerView />
        ) : activeSubview === 'sectors' ? (
          <SectorsView />
        ) : activeSubview === 'earnings' ? (
          <EarningsCalendarView />
        ) : activeSubview === 'economic' ? (
          <EconomicCalendarView />
        ) : activeSubview === 'ipos' ? (
          <IposView />
        ) : activeSubview === 'news' ? (
          <CorporateNewsView />
        ) : activeSubview === 'insiders' ? (
          <InsidersView />
        ) : activeSubview === 'funds' ? (
          <Funds13fView />
        ) : activeSubview === 'etfs' ? (
          <EtfsView />
        ) : activeSubview === 'dividends' ? (
          <DividendsView />
        ) : activeSubview === 'acceleration' ? (
          <AccelerationView />
        ) : (
          <DailyReportsView />
        )}
      </section>

      <CompareStocksDrawer open={compareOpen} onClose={() => setCompareOpen(false)} />
    </div>
  );
}
