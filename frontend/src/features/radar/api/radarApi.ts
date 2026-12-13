import { parseProblemDetailResponse } from '@/shared/api/problemDetail';
import type { CurrencyCode } from '@/shared/api/types';
import {
  getRadarTabDefinition,
  type AttentionVolumeQueryRequest,
  type BaseRadarQueryRequest,
  type ChartOverlay,
  type ChartTimeframe,
  type CryptoFavoritesResponse,
  type FavoriteMutationResponse,
  type InlineChartResponse,
  type MacroHeaderResponse,
  type MovingAveragesQueryRequest,
  type RadarAssetRow,
  type RadarMetadataResponse,
  type RadarQueryPageResponse,
  type RadarQueryParams,
  type RadarViewQueryPayload,
} from './radarTypes';

export interface RadarRequestOptions {
  signal?: AbortSignal;
}

const RADAR_API_BASE = '/api/v1/radar';

async function requestRadarJson<T>(
  path: string,
  init: RequestInit = {},
  options: RadarRequestOptions = {},
): Promise<T> {
  const headers = new Headers(init.headers);
  headers.set('Accept', 'application/json, application/problem+json');
  if (init.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  const response = await fetch(`${RADAR_API_BASE}${path}`, {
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

export interface InlineChartQueryParams {
  symbol: string;
  timeframe?: ChartTimeframe;
  overlays?: ChartOverlay[];
  currency?: CurrencyCode;
  limit?: number;
}

function normalizeRadarRows(response: RadarQueryPageResponse): RadarQueryPageResponse {
  const normalizedItems: RadarAssetRow[] = response.items.map((item) => ({
    ...item,
    id: item.id || item.symbol,
  }));
  return {
    ...response,
    items: normalizedItems,
  };
}

function buildStrictOpenApiPayload(params: RadarQueryParams): {
  endpointPath: string;
  body: RadarViewQueryPayload;
} {
  const tabDef = getRadarTabDefinition(params.viewId);
  const apiEndpoint = tabDef.apiEndpoint ?? 'btc-alt';

  const baseBody: BaseRadarQueryRequest = {
    conditions: params.conditions,
    favoritesOnly: params.favoritesOnly,
    search: params.search && params.search.trim().length > 0 ? params.search.trim() : null,
    currency: params.currency,
    sort: params.sort,
    page: params.page,
    size: params.size,
  };

  if (apiEndpoint === 'moving-averages') {
    const maBody: MovingAveragesQueryRequest = {
      ...baseBody,
      maType: tabDef.maType ?? 'EMA',
    };
    return {
      endpointPath: `/${apiEndpoint}/query`,
      body: maBody,
    };
  }

  if (apiEndpoint === 'attention-volume') {
    const attentionBody: AttentionVolumeQueryRequest = {
      ...baseBody,
      onlyTriggered: params.onlyTriggered ?? true,
    };
    return {
      endpointPath: `/${apiEndpoint}/query`,
      body: attentionBody,
    };
  }

  return {
    endpointPath: `/${apiEndpoint}/query`,
    body: baseBody,
  };
}

export const radarApi = {
  getMacroHeader(options?: RadarRequestOptions): Promise<MacroHeaderResponse> {
    return requestRadarJson<MacroHeaderResponse>('/macro', { method: 'GET' }, options);
  },

  getMetadata(options?: RadarRequestOptions): Promise<RadarMetadataResponse> {
    return requestRadarJson<RadarMetadataResponse>('/metadata', { method: 'GET' }, options);
  },

  async queryView(
    params: RadarQueryParams,
    options?: RadarRequestOptions,
  ): Promise<RadarQueryPageResponse> {
    const { endpointPath, body } = buildStrictOpenApiPayload(params);
    const response = await requestRadarJson<RadarQueryPageResponse>(
      endpointPath,
      {
        method: 'POST',
        body: JSON.stringify(body),
      },
      options,
    );
    return normalizeRadarRows(response);
  },

  getInlineChart(
    params: InlineChartQueryParams,
    options?: RadarRequestOptions,
  ): Promise<InlineChartResponse> {
    const search = new URLSearchParams();
    if (params.timeframe) {
      search.set('timeframe', params.timeframe);
    }
    if (params.currency) {
      search.set('currency', params.currency);
    }
    if (params.limit !== undefined) {
      search.set('limit', String(params.limit));
    }
    if (params.overlays && params.overlays.length > 0) {
      for (const overlay of params.overlays) {
        search.append('overlays', overlay);
      }
    }
    const qs = search.toString();
    const safeSymbol = encodeURIComponent(params.symbol.toUpperCase());
    return requestRadarJson<InlineChartResponse>(
      `/assets/${safeSymbol}/inline-chart${qs ? `?${qs}` : ''}`,
      { method: 'GET' },
      options,
    );
  },

  listFavorites(options?: RadarRequestOptions): Promise<CryptoFavoritesResponse> {
    return requestRadarJson<CryptoFavoritesResponse>('/favorites', { method: 'GET' }, options);
  },

  toggleFavorite(
    symbol: string,
    favorited: boolean,
    options?: RadarRequestOptions,
  ): Promise<FavoriteMutationResponse> {
    const safeSymbol = encodeURIComponent(symbol.toUpperCase());
    return requestRadarJson<FavoriteMutationResponse>(
      `/favorites/${safeSymbol}`,
      {
        method: favorited ? 'PUT' : 'DELETE',
      },
      options,
    );
  },
};
