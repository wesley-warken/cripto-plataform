import { parseProblemDetailResponse } from './problemDetail';
import type {
  DeepChartAnalysisResponse,
  DeepChartHistoryPageResponse,
  DeepChartMarketHint,
  GlobalPreferencesResponse,
  NewsCategory,
  NewsItemResponse,
  NewsPageResponse,
  NewsRefreshStatusResponse,
  PlatformNavigationResponse,
  SocialAssetDetailResponse,
  SocialRankingPageResponse,
  SocialRankingSort,
  SocialSourcesStatusResponse,
  UpdateGlobalPreferencesRequest,
} from './types';

export interface RequestOptions {
  signal?: AbortSignal;
  idempotencyKey?: string;
}

const API_BASE = '/api/v1';

function buildQuery(params: Record<string, string | number | undefined | null>): string {
  const search = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== null && String(value).trim() !== '') {
      search.set(key, String(value));
    }
  }
  const encoded = search.toString();
  return encoded ? `?${encoded}` : '';
}

async function requestJson<T>(
  path: string,
  init: RequestInit = {},
  options: RequestOptions = {},
): Promise<T> {
  const headers = new Headers(init.headers);
  headers.set('Accept', 'application/json, application/problem+json');
  if (init.body && !(init.body instanceof FormData) && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  if (options.idempotencyKey) {
    headers.set('Idempotency-Key', options.idempotencyKey);
  }

  const response = await fetch(`${API_BASE}${path}`, {
    ...init,
    headers,
    signal: options.signal,
  });

  if (!response.ok) {
    throw await parseProblemDetailResponse(response);
  }

  if (response.status === 204) {
    return undefined as T;
  }

  return (await response.json()) as T;
}

export const platformApi = {
  getNavigation(options?: RequestOptions): Promise<PlatformNavigationResponse> {
    return requestJson<PlatformNavigationResponse>('/platform/navigation', { method: 'GET' }, options);
  },

  getPreferences(options?: RequestOptions): Promise<GlobalPreferencesResponse> {
    return requestJson<GlobalPreferencesResponse>('/platform/preferences', { method: 'GET' }, options);
  },

  updatePreferences(
    body: UpdateGlobalPreferencesRequest,
    options?: RequestOptions,
  ): Promise<GlobalPreferencesResponse> {
    return requestJson<GlobalPreferencesResponse>(
      '/platform/preferences',
      {
        method: 'PUT',
        body: JSON.stringify(body),
      },
      options,
    );
  },
};

export interface SocialRankingQuery {
  q?: string;
  sort?: SocialRankingSort;
  page?: number;
  size?: number;
}

export const socialApi = {
  listRanking(
    query: SocialRankingQuery = {},
    options?: RequestOptions,
  ): Promise<SocialRankingPageResponse> {
    const qs = buildQuery({
      q: query.q,
      sort: query.sort,
      page: query.page,
      size: query.size,
    });
    return requestJson<SocialRankingPageResponse>(`/social/ranking${qs}`, { method: 'GET' }, options);
  },

  getAssetDetail(symbol: string, options?: RequestOptions): Promise<SocialAssetDetailResponse> {
    return requestJson<SocialAssetDetailResponse>(
      `/social/assets/${encodeURIComponent(symbol)}`,
      { method: 'GET' },
      options,
    );
  },

  getSourcesStatus(options?: RequestOptions): Promise<SocialSourcesStatusResponse> {
    return requestJson<SocialSourcesStatusResponse>(
      '/social/sources/status',
      { method: 'GET' },
      options,
    );
  },

  refreshSources(options?: RequestOptions): Promise<SocialSourcesStatusResponse> {
    return requestJson<SocialSourcesStatusResponse>(
      '/social/sources/refresh',
      { method: 'POST' },
      options,
    );
  },
};

export interface NewsListQuery {
  q?: string;
  symbol?: string;
  category?: NewsCategory;
  page?: number;
  size?: number;
}

export const newsApi = {
  listNews(query: NewsListQuery = {}, options?: RequestOptions): Promise<NewsPageResponse> {
    const qs = buildQuery({
      q: query.q,
      symbol: query.symbol,
      category: query.category,
      page: query.page,
      size: query.size,
    });
    return requestJson<NewsPageResponse>(`/news${qs}`, { method: 'GET' }, options);
  },

  getNewsDetail(id: string, options?: RequestOptions): Promise<NewsItemResponse> {
    return requestJson<NewsItemResponse>(
      `/news/${encodeURIComponent(id)}`,
      { method: 'GET' },
      options,
    );
  },

  refreshNews(options?: RequestOptions): Promise<NewsRefreshStatusResponse> {
    return requestJson<NewsRefreshStatusResponse>('/news/refresh', { method: 'POST' }, options);
  },
};

export const deepChartApi = {
  createAnalysis(
    file: File,
    marketHint: DeepChartMarketHint = 'AUTO',
    options?: RequestOptions,
  ): Promise<DeepChartAnalysisResponse> {
    const formData = new FormData();
    formData.append('file', file);
    formData.append('marketHint', marketHint);
    return requestJson<DeepChartAnalysisResponse>(
      '/deep-chart/analyses',
      {
        method: 'POST',
        body: formData,
      },
      options,
    );
  },

  listHistory(
    page = 0,
    size = 25,
    options?: RequestOptions,
  ): Promise<DeepChartHistoryPageResponse> {
    const qs = buildQuery({ page, size });
    return requestJson<DeepChartHistoryPageResponse>(
      `/deep-chart/analyses${qs}`,
      { method: 'GET' },
      options,
    );
  },

  getAnalysis(id: string, options?: RequestOptions): Promise<DeepChartAnalysisResponse> {
    return requestJson<DeepChartAnalysisResponse>(
      `/deep-chart/analyses/${encodeURIComponent(id)}`,
      { method: 'GET' },
      options,
    );
  },

  deleteAnalysis(id: string, options?: RequestOptions): Promise<void> {
    return requestJson<void>(
      `/deep-chart/analyses/${encodeURIComponent(id)}`,
      { method: 'DELETE' },
      options,
    );
  },

  retryAnalysis(id: string, options?: RequestOptions): Promise<DeepChartAnalysisResponse> {
    return requestJson<DeepChartAnalysisResponse>(
      `/deep-chart/analyses/${encodeURIComponent(id)}/retry`,
      { method: 'POST' },
      options,
    );
  },
};
