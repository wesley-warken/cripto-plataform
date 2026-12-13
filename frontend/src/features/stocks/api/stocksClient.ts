import type { RequestOptions } from '@/shared/api/client';
import { parseProblemDetailResponse } from '@/shared/api/problemDetail';
import type { DecimalString } from '@/shared/api/types';
import type {
  AccelerationPageResponse,
  AccelerationStageFilter,
  ChartRange,
  CompareStocksResponse,
  DailyReportDetailResponse,
  DailyReportEditionFilter,
  DividendSortParam,
  DividendsPageResponse,
  EarningsHorizon,
  EarningsPageResponse,
  EarningsStatusFilter,
  EconomicCalendarResponse,
  EconomicImportanceLevel,
  EtfCategoryFilter,
  EtfConstituentsResponse,
  EtfsPageResponse,
  FundHoldingChangeFilter,
  FundHoldingsResponse,
  FundsPageResponse,
  HighlightCategory,
  HighlightsExpandedResponse,
  InsiderSortParam,
  InsiderTransactionFilter,
  InsidersPageResponse,
  MarketPageResponse,
  MarketSortParam,
  NewsPageResponse,
  OverviewResponse,
  ReportsPageResponse,
  SectorCode,
  SectorDetailResponse,
  SectorPeriod,
  SubviewsStatusResponse,
  TickerDetailResponse,
  TickerSearchResponse,
} from './stocksTypes';

const STOCKS_API_BASE = '/api/v1/stocks';

function buildQuery(
  params: Record<string, string | number | boolean | readonly (string | number)[] | undefined | null>,
): string {
  const search = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (value === undefined || value === null) {
      continue;
    }
    if (Array.isArray(value)) {
      for (const item of value) {
        const text = String(item).trim();
        if (text.length > 0) {
          search.append(key, text);
        }
      }
      continue;
    }
    const text = String(value).trim();
    if (text.length > 0) {
      search.set(key, text);
    }
  }
  const encoded = search.toString();
  return encoded ? `?${encoded}` : '';
}

async function requestStocksJson<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const response = await fetch(`${STOCKS_API_BASE}${path}`, {
    method: 'GET',
    headers: {
      Accept: 'application/json, application/problem+json',
    },
    signal: options.signal,
  });

  if (!response.ok) {
    throw await parseProblemDetailResponse(response);
  }

  return (await response.json()) as T;
}

export interface MarketScreenerQuery {
  search?: string;
  sector?: SectorCode | '';
  peMin?: DecimalString;
  peMax?: DecimalString;
  roeMin?: DecimalString;
  roeMax?: DecimalString;
  rsiMin?: DecimalString;
  rsiMax?: DecimalString;
  dailyChangeMin?: DecimalString;
  dailyChangeMax?: DecimalString;
  distanceFromHighMin?: DecimalString;
  distanceFromHighMax?: DecimalString;
  daysToEarningsMax?: number;
  sort?: MarketSortParam;
  page?: number;
  size?: number;
}

export interface TickerSearchQuery {
  q: string;
  includeOnDemand?: boolean;
  limit?: number;
}

export interface EarningsQuery {
  horizon?: EarningsHorizon;
  status?: EarningsStatusFilter;
  search?: string;
  page?: number;
  size?: number;
}

export interface StocksNewsQuery {
  q?: string;
  ticker?: string;
  page?: number;
  size?: number;
}

export interface InsidersQuery {
  q?: string;
  ticker?: string;
  transactionType?: InsiderTransactionFilter;
  dateFrom?: string;
  dateTo?: string;
  sort?: InsiderSortParam;
  page?: number;
  size?: number;
}

export interface FundsQuery {
  q?: string;
  page?: number;
  size?: number;
}

export interface FundHoldingsQuery {
  changeType?: FundHoldingChangeFilter;
  q?: string;
  page?: number;
  size?: number;
}

export interface EtfsQuery {
  category?: EtfCategoryFilter;
  q?: string;
  page?: number;
  size?: number;
}

export interface EtfConstituentsQuery {
  q?: string;
  page?: number;
  size?: number;
}

export interface DividendsQuery {
  q?: string;
  minYield?: DecimalString;
  dateFrom?: string;
  dateTo?: string;
  sort?: DividendSortParam;
  page?: number;
  size?: number;
}

export interface EconomicCalendarQuery {
  date?: string;
  dateFrom?: string;
  dateTo?: string;
  importance?: EconomicImportanceLevel[];
}

export interface AccelerationQuery {
  stage?: AccelerationStageFilter;
  minScore?: number;
  sector?: SectorCode | '';
  q?: string;
  page?: number;
  size?: number;
}

export interface DailyReportsQuery {
  editionType?: DailyReportEditionFilter;
  dateFrom?: string;
  dateTo?: string;
  page?: number;
  size?: number;
}

export const stocksClient = {
  getOverview(sectorPeriod: SectorPeriod = 'DAY', options?: RequestOptions): Promise<OverviewResponse> {
    const qs = buildQuery({ sectorPeriod });
    return requestStocksJson<OverviewResponse>(`/overview${qs}`, options);
  },

  getExpandedHighlights(
    category: HighlightCategory,
    page = 0,
    size = 50,
    options?: RequestOptions,
  ): Promise<HighlightsExpandedResponse> {
    const qs = buildQuery({ page, size });
    return requestStocksJson<HighlightsExpandedResponse>(
      `/overview/highlights/${encodeURIComponent(category)}${qs}`,
      options,
    );
  },

  getSectorConstituents(
    sector: SectorCode,
    period: SectorPeriod = 'DAY',
    options?: RequestOptions,
  ): Promise<SectorDetailResponse> {
    const qs = buildQuery({ period });
    return requestStocksJson<SectorDetailResponse>(
      `/overview/sectors/${encodeURIComponent(sector)}${qs}`,
      options,
    );
  },

  queryMarket(query: MarketScreenerQuery = {}, options?: RequestOptions): Promise<MarketPageResponse> {
    const qs = buildQuery({
      search: query.search,
      sector: query.sector || undefined,
      peMin: query.peMin,
      peMax: query.peMax,
      roeMin: query.roeMin,
      roeMax: query.roeMax,
      rsiMin: query.rsiMin,
      rsiMax: query.rsiMax,
      dailyChangeMin: query.dailyChangeMin,
      dailyChangeMax: query.dailyChangeMax,
      distanceFromHighMin: query.distanceFromHighMin,
      distanceFromHighMax: query.distanceFromHighMax,
      daysToEarningsMax: query.daysToEarningsMax,
      sort: query.sort ?? 'marketCapUsd,desc',
      page: query.page ?? 0,
      size: query.size ?? 50,
    });
    return requestStocksJson<MarketPageResponse>(`/market${qs}`, options);
  },

  searchTickers(query: TickerSearchQuery, options?: RequestOptions): Promise<TickerSearchResponse> {
    const qs = buildQuery({
      q: query.q,
      includeOnDemand: query.includeOnDemand ?? false,
      limit: query.limit ?? 10,
    });
    return requestStocksJson<TickerSearchResponse>(`/tickers/search${qs}`, options);
  },

  getTickerDetail(
    ticker: string,
    chartRange: ChartRange = 'FIVE_YEARS',
    options?: RequestOptions,
  ): Promise<TickerDetailResponse> {
    const cleanTicker = encodeURIComponent(ticker.trim().toUpperCase());
    const qs = buildQuery({ chartRange });
    return requestStocksJson<TickerDetailResponse>(`/tickers/${cleanTicker}${qs}`, options);
  },

  compareStocks(
    tickers: string[],
    range: ChartRange = 'ONE_YEAR',
    options?: RequestOptions,
  ): Promise<CompareStocksResponse> {
    const cleanTickers = tickers.map((t) => t.trim().toUpperCase()).filter(Boolean);
    const qs = buildQuery({ tickers: cleanTickers, range });
    return requestStocksJson<CompareStocksResponse>(`/compare${qs}`, options);
  },

  getEarnings(query: EarningsQuery = {}, options?: RequestOptions): Promise<EarningsPageResponse> {
    const qs = buildQuery({
      horizon: query.horizon ?? 'TODAY',
      status: query.status ?? 'ALL',
      search: query.search,
      page: query.page ?? 0,
      size: query.size ?? 50,
    });
    return requestStocksJson<EarningsPageResponse>(`/earnings${qs}`, options);
  },

  getNews(query: StocksNewsQuery = {}, options?: RequestOptions): Promise<NewsPageResponse> {
    const qs = buildQuery({
      q: query.q,
      ticker: query.ticker,
      page: query.page ?? 0,
      size: query.size ?? 50,
    });
    return requestStocksJson<NewsPageResponse>(`/news${qs}`, options);
  },

  getInsiders(query: InsidersQuery = {}, options?: RequestOptions): Promise<InsidersPageResponse> {
    const qs = buildQuery({
      q: query.q,
      ticker: query.ticker,
      transactionType: query.transactionType ?? 'ALL',
      dateFrom: query.dateFrom,
      dateTo: query.dateTo,
      sort: query.sort ?? 'transactionDate,desc',
      page: query.page ?? 0,
      size: query.size ?? 50,
    });
    return requestStocksJson<InsidersPageResponse>(`/insiders${qs}`, options);
  },

  listFunds(query: FundsQuery = {}, options?: RequestOptions): Promise<FundsPageResponse> {
    const qs = buildQuery({
      q: query.q,
      page: query.page ?? 0,
      size: query.size ?? 50,
    });
    return requestStocksJson<FundsPageResponse>(`/funds${qs}`, options);
  },

  getFundHoldings(
    fundId: string,
    query: FundHoldingsQuery = {},
    options?: RequestOptions,
  ): Promise<FundHoldingsResponse> {
    const qs = buildQuery({
      changeType: query.changeType ?? 'ALL',
      q: query.q,
      page: query.page ?? 0,
      size: query.size ?? 50,
    });
    return requestStocksJson<FundHoldingsResponse>(
      `/funds/${encodeURIComponent(fundId)}/holdings${qs}`,
      options,
    );
  },

  listEtfs(query: EtfsQuery = {}, options?: RequestOptions): Promise<EtfsPageResponse> {
    const qs = buildQuery({
      category: query.category ?? 'ALL',
      q: query.q,
      page: query.page ?? 0,
      size: query.size ?? 50,
    });
    return requestStocksJson<EtfsPageResponse>(`/etfs${qs}`, options);
  },

  getEtfConstituents(
    ticker: string,
    query: EtfConstituentsQuery = {},
    options?: RequestOptions,
  ): Promise<EtfConstituentsResponse> {
    const qs = buildQuery({
      q: query.q,
      page: query.page ?? 0,
      size: query.size ?? 50,
    });
    return requestStocksJson<EtfConstituentsResponse>(
      `/etfs/${encodeURIComponent(ticker.trim().toUpperCase())}/constituents${qs}`,
      options,
    );
  },

  getDividends(query: DividendsQuery = {}, options?: RequestOptions): Promise<DividendsPageResponse> {
    const qs = buildQuery({
      q: query.q,
      minYield: query.minYield,
      dateFrom: query.dateFrom,
      dateTo: query.dateTo,
      sort: query.sort ?? 'annualizedYieldPct,desc',
      page: query.page ?? 0,
      size: query.size ?? 50,
    });
    return requestStocksJson<DividendsPageResponse>(`/dividends${qs}`, options);
  },

  getEconomicCalendar(
    query: EconomicCalendarQuery = {},
    options?: RequestOptions,
  ): Promise<EconomicCalendarResponse> {
    const qs = buildQuery({
      date: query.date,
      dateFrom: query.dateFrom,
      dateTo: query.dateTo,
      importance: query.importance,
    });
    return requestStocksJson<EconomicCalendarResponse>(`/economic-calendar${qs}`, options);
  },

  getAcceleration(
    query: AccelerationQuery = {},
    options?: RequestOptions,
  ): Promise<AccelerationPageResponse> {
    const qs = buildQuery({
      stage: query.stage ?? 'ALL',
      minScore: query.minScore,
      sector: query.sector || undefined,
      q: query.q,
      page: query.page ?? 0,
      size: query.size ?? 50,
    });
    return requestStocksJson<AccelerationPageResponse>(`/acceleration${qs}`, options);
  },

  listReports(query: DailyReportsQuery = {}, options?: RequestOptions): Promise<ReportsPageResponse> {
    const qs = buildQuery({
      editionType: query.editionType ?? 'ALL',
      dateFrom: query.dateFrom,
      dateTo: query.dateTo,
      page: query.page ?? 0,
      size: query.size ?? 25,
    });
    return requestStocksJson<ReportsPageResponse>(`/reports${qs}`, options);
  },

  getReportById(id: string, options?: RequestOptions): Promise<DailyReportDetailResponse> {
    return requestStocksJson<DailyReportDetailResponse>(
      `/reports/${encodeURIComponent(id)}`,
      options,
    );
  },

  getStatus(options?: RequestOptions): Promise<SubviewsStatusResponse> {
    return requestStocksJson<SubviewsStatusResponse>('/status', options);
  },
};
