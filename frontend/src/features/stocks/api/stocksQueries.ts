import { useQuery } from '@tanstack/react-query';
import {
  stocksClient,
  type AccelerationQuery,
  type DailyReportsQuery,
  type DividendsQuery,
  type EarningsQuery,
  type EconomicCalendarQuery,
  type EtfConstituentsQuery,
  type EtfsQuery,
  type FundHoldingsQuery,
  type FundsQuery,
  type InsidersQuery,
  type MarketScreenerQuery,
  type StocksNewsQuery,
  type TickerSearchQuery,
} from './stocksClient';
import type {
  ChartRange,
  HighlightCategory,
  SectorCode,
  SectorPeriod,
} from './stocksTypes';

export const stocksQueryKeys = {
  all: ['stocks'] as const,
  overview: (sectorPeriod: SectorPeriod) => ['stocks', 'overview', sectorPeriod] as const,
  highlights: (category: HighlightCategory, page: number, size: number) =>
    ['stocks', 'highlights', category, page, size] as const,
  sectorConstituents: (sector: SectorCode, period: SectorPeriod) =>
    ['stocks', 'sector-constituents', sector, period] as const,
  market: (query: MarketScreenerQuery) => ['stocks', 'market', query] as const,
  tickerSearch: (query: TickerSearchQuery) => ['stocks', 'ticker-search', query] as const,
  tickerDetail: (ticker: string, chartRange: ChartRange) =>
    ['stocks', 'ticker-detail', ticker.trim().toUpperCase(), chartRange] as const,
  compare: (tickers: string[], range: ChartRange) =>
    ['stocks', 'compare', tickers.map((t) => t.trim().toUpperCase()), range] as const,
  earnings: (query: EarningsQuery) => ['stocks', 'earnings', query] as const,
  news: (query: StocksNewsQuery) => ['stocks', 'news', query] as const,
  insiders: (query: InsidersQuery) => ['stocks', 'insiders', query] as const,
  funds: (query: FundsQuery) => ['stocks', 'funds', query] as const,
  fundHoldings: (fundId: string, query: FundHoldingsQuery) =>
    ['stocks', 'fund-holdings', fundId, query] as const,
  etfs: (query: EtfsQuery) => ['stocks', 'etfs', query] as const,
  etfConstituents: (ticker: string, query: EtfConstituentsQuery) =>
    ['stocks', 'etf-constituents', ticker.trim().toUpperCase(), query] as const,
  dividends: (query: DividendsQuery) => ['stocks', 'dividends', query] as const,
  economicCalendar: (query: EconomicCalendarQuery) =>
    ['stocks', 'economic-calendar', query] as const,
  acceleration: (query: AccelerationQuery) => ['stocks', 'acceleration', query] as const,
  reports: (query: DailyReportsQuery) => ['stocks', 'reports', query] as const,
  reportDetail: (id: string) => ['stocks', 'report-detail', id] as const,
  status: () => ['stocks', 'status'] as const,
};

export function useStocksOverviewQuery(sectorPeriod: SectorPeriod = 'DAY', enabled = true) {
  return useQuery({
    queryKey: stocksQueryKeys.overview(sectorPeriod),
    queryFn: ({ signal }) => stocksClient.getOverview(sectorPeriod, { signal }),
    staleTime: 60_000,
    enabled,
  });
}

export function useExpandedHighlightsQuery(
  category: HighlightCategory | null,
  page = 0,
  size = 50,
) {
  return useQuery({
    queryKey: stocksQueryKeys.highlights(category ?? 'GAINERS', page, size),
    queryFn: ({ signal }) =>
      stocksClient.getExpandedHighlights(category as HighlightCategory, page, size, { signal }),
    enabled: category !== null,
    staleTime: 60_000,
  });
}

export function useSectorConstituentsQuery(
  sector: SectorCode | null,
  period: SectorPeriod = 'DAY',
) {
  return useQuery({
    queryKey: stocksQueryKeys.sectorConstituents(sector ?? 'INFORMATION_TECHNOLOGY', period),
    queryFn: ({ signal }) =>
      stocksClient.getSectorConstituents(sector as SectorCode, period, { signal }),
    enabled: sector !== null,
    staleTime: 60_000,
  });
}

export function useMarketScreenerQuery(query: MarketScreenerQuery = {}) {
  return useQuery({
    queryKey: stocksQueryKeys.market(query),
    queryFn: ({ signal }) => stocksClient.queryMarket(query, { signal }),
    staleTime: 60_000,
  });
}

export function useTickerSearchQuery(query: TickerSearchQuery, enabled = true) {
  const cleanQ = query.q.trim();
  return useQuery({
    queryKey: stocksQueryKeys.tickerSearch({ ...query, q: cleanQ }),
    queryFn: ({ signal }) => stocksClient.searchTickers({ ...query, q: cleanQ }, { signal }),
    enabled: enabled && cleanQ.length >= 1,
    staleTime: 30_000,
  });
}

export function useTickerDetailQuery(ticker: string, chartRange: ChartRange = 'FIVE_YEARS') {
  const cleanTicker = ticker.trim().toUpperCase();
  return useQuery({
    queryKey: stocksQueryKeys.tickerDetail(cleanTicker, chartRange),
    queryFn: ({ signal }) => stocksClient.getTickerDetail(cleanTicker, chartRange, { signal }),
    enabled: cleanTicker.length > 0,
    staleTime: 60_000,
  });
}

export function useCompareStocksQuery(tickers: string[], range: ChartRange = 'ONE_YEAR') {
  const clean = tickers.map((t) => t.trim().toUpperCase()).filter(Boolean);
  return useQuery({
    queryKey: stocksQueryKeys.compare(clean, range),
    queryFn: ({ signal }) => stocksClient.compareStocks(clean, range, { signal }),
    enabled: clean.length >= 1 && clean.length <= 3,
    staleTime: 60_000,
  });
}

export function useEarningsCalendarQuery(query: EarningsQuery = {}) {
  return useQuery({
    queryKey: stocksQueryKeys.earnings(query),
    queryFn: ({ signal }) => stocksClient.getEarnings(query, { signal }),
    staleTime: 60_000,
  });
}

export function useStocksNewsQuery(query: StocksNewsQuery = {}) {
  return useQuery({
    queryKey: stocksQueryKeys.news(query),
    queryFn: ({ signal }) => stocksClient.getNews(query, { signal }),
    staleTime: 60_000,
  });
}

export function useInsidersQuery(query: InsidersQuery = {}) {
  return useQuery({
    queryKey: stocksQueryKeys.insiders(query),
    queryFn: ({ signal }) => stocksClient.getInsiders(query, { signal }),
    staleTime: 60_000,
  });
}

export function useFunds13fQuery(query: FundsQuery = {}) {
  return useQuery({
    queryKey: stocksQueryKeys.funds(query),
    queryFn: ({ signal }) => stocksClient.listFunds(query, { signal }),
    staleTime: 120_000,
  });
}

export function useFundHoldingsQuery(fundId: string | null, query: FundHoldingsQuery = {}) {
  return useQuery({
    queryKey: stocksQueryKeys.fundHoldings(fundId ?? '', query),
    queryFn: ({ signal }) => stocksClient.getFundHoldings(fundId as string, query, { signal }),
    enabled: Boolean(fundId),
    staleTime: 120_000,
  });
}

export function useEtfsQuery(query: EtfsQuery = {}) {
  return useQuery({
    queryKey: stocksQueryKeys.etfs(query),
    queryFn: ({ signal }) => stocksClient.listEtfs(query, { signal }),
    staleTime: 60_000,
  });
}

export function useEtfConstituentsQuery(ticker: string | null, query: EtfConstituentsQuery = {}) {
  return useQuery({
    queryKey: stocksQueryKeys.etfConstituents(ticker ?? '', query),
    queryFn: ({ signal }) =>
      stocksClient.getEtfConstituents(ticker as string, query, { signal }),
    enabled: Boolean(ticker),
    staleTime: 120_000,
  });
}

export function useDividendsQuery(query: DividendsQuery = {}, enabled = true) {
  return useQuery({
    queryKey: stocksQueryKeys.dividends(query),
    queryFn: ({ signal }) => stocksClient.getDividends(query, { signal }),
    enabled,
    staleTime: 120_000,
  });
}

export function useEconomicCalendarQuery(query: EconomicCalendarQuery = {}) {
  return useQuery({
    queryKey: stocksQueryKeys.economicCalendar(query),
    queryFn: ({ signal }) => stocksClient.getEconomicCalendar(query, { signal }),
    staleTime: 60_000,
  });
}

export function useAccelerationQuery(query: AccelerationQuery = {}) {
  return useQuery({
    queryKey: stocksQueryKeys.acceleration(query),
    queryFn: ({ signal }) => stocksClient.getAcceleration(query, { signal }),
    staleTime: 60_000,
  });
}

export function useDailyReportsQuery(query: DailyReportsQuery = {}, enabled = true) {
  return useQuery({
    queryKey: stocksQueryKeys.reports(query),
    queryFn: ({ signal }) => stocksClient.listReports(query, { signal }),
    enabled,
    staleTime: 60_000,
  });
}

export function useDailyReportDetailQuery(id: string | null) {
  return useQuery({
    queryKey: stocksQueryKeys.reportDetail(id ?? ''),
    queryFn: ({ signal }) => stocksClient.getReportById(id as string, { signal }),
    enabled: Boolean(id),
    staleTime: 120_000,
  });
}

export function useStocksStatusQuery() {
  return useQuery({
    queryKey: stocksQueryKeys.status(),
    queryFn: ({ signal }) => stocksClient.getStatus({ signal }),
    staleTime: 60_000,
  });
}
