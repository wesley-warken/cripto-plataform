import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { CurrencyCode } from '@/shared/api/types';
import { radarApi } from './radarApi';
import type {
  ChartOverlay,
  ChartTimeframe,
  CryptoFavoritesResponse,
  FavoriteMutationResponse,
  InlineChartResponse,
  MacroHeaderResponse,
  RadarMetadataResponse,
  RadarQueryPageResponse,
  RadarQueryParams,
} from './radarTypes';

export const radarQueryKeys = {
  all: ['radar'] as const,
  macro: () => [...radarQueryKeys.all, 'macro'] as const,
  metadata: () => [...radarQueryKeys.all, 'metadata'] as const,
  favorites: () => [...radarQueryKeys.all, 'favorites'] as const,
  queries: () => [...radarQueryKeys.all, 'view-query'] as const,
  query: (params: RadarQueryParams) => [...radarQueryKeys.queries(), params] as const,
  inlineChart: (
    symbol: string,
    timeframe: ChartTimeframe,
    overlays: readonly ChartOverlay[],
    currency: CurrencyCode,
  ) =>
    [
      ...radarQueryKeys.all,
      'inline-chart',
      symbol.toUpperCase(),
      timeframe,
      [...overlays].sort().join(','),
      currency,
    ] as const,
};

export function useRadarMacroQuery() {
  return useQuery<MacroHeaderResponse>({
    queryKey: radarQueryKeys.macro(),
    queryFn: ({ signal }) => radarApi.getMacroHeader({ signal }),
    staleTime: 60_000,
    refetchInterval: 15 * 60_000,
  });
}

export function useRadarMetadataQuery() {
  return useQuery<RadarMetadataResponse>({
    queryKey: radarQueryKeys.metadata(),
    queryFn: ({ signal }) => radarApi.getMetadata({ signal }),
    staleTime: 5 * 60_000,
  });
}

export function useRadarFavoritesQuery() {
  return useQuery<CryptoFavoritesResponse>({
    queryKey: radarQueryKeys.favorites(),
    queryFn: ({ signal }) => radarApi.listFavorites({ signal }),
    staleTime: 60_000,
  });
}

export function useRadarViewQuery(params: RadarQueryParams) {
  return useQuery<RadarQueryPageResponse>({
    queryKey: radarQueryKeys.query(params),
    queryFn: ({ signal }) => radarApi.queryView(params, { signal }),
    placeholderData: keepPreviousData,
    staleTime: 30_000,
  });
}

export function useRadarInlineChartQuery(params: {
  symbol: string | null;
  timeframe: ChartTimeframe;
  overlays: ChartOverlay[];
  currency: CurrencyCode;
  limit?: number;
}) {
  const { symbol, timeframe, overlays, currency, limit = 150 } = params;

  return useQuery<InlineChartResponse>({
    queryKey: radarQueryKeys.inlineChart(symbol ?? '', timeframe, overlays, currency),
    queryFn: ({ signal }) => {
      if (!symbol) {
        return Promise.reject(new Error('Símbolo inválido para consulta do gráfico.'));
      }
      return radarApi.getInlineChart(
        {
          symbol,
          timeframe,
          overlays,
          currency,
          limit,
        },
        { signal },
      );
    },
    enabled: Boolean(symbol),
    staleTime: 30_000,
  });
}

interface ToggleFavoriteVariables {
  symbol: string;
  nextFavorited: boolean;
}

interface ToggleFavoriteContext {
  previousQueries: Array<[readonly unknown[], RadarQueryPageResponse | undefined]>;
  previousFavorites: CryptoFavoritesResponse | undefined;
}

export function useToggleRadarFavoriteMutation() {
  const queryClient = useQueryClient();

  return useMutation<FavoriteMutationResponse, Error, ToggleFavoriteVariables, ToggleFavoriteContext>(
    {
      mutationFn: ({ symbol, nextFavorited }) => radarApi.toggleFavorite(symbol, nextFavorited),
      onMutate: async ({ symbol, nextFavorited }) => {
        await queryClient.cancelQueries({ queryKey: radarQueryKeys.queries() });
        const previousQueries = queryClient.getQueriesData<RadarQueryPageResponse>({
          queryKey: radarQueryKeys.queries(),
        });
        const previousFavorites = queryClient.getQueryData<CryptoFavoritesResponse>(
          radarQueryKeys.favorites(),
        );

        const upperSymbol = symbol.toUpperCase();
        for (const [key, data] of previousQueries) {
          if (!data) {
            continue;
          }
          const updatedItems = data.items
            .map((item) =>
              item.symbol.toUpperCase() === upperSymbol
                ? { ...item, isFavorite: nextFavorited }
                : item,
            )
            .filter((item) => !(data.favoritesOnly && !item.isFavorite));

          queryClient.setQueryData<RadarQueryPageResponse>(key, {
            ...data,
            items: updatedItems,
            totalElements: data.favoritesOnly ? updatedItems.length : data.totalElements,
          });
        }

        if (previousFavorites) {
          const nextSymbols = nextFavorited
            ? Array.from(new Set([...previousFavorites.symbols, upperSymbol]))
            : previousFavorites.symbols.filter((s) => s.toUpperCase() !== upperSymbol);
          queryClient.setQueryData<CryptoFavoritesResponse>(radarQueryKeys.favorites(), {
            symbols: nextSymbols,
            total: nextSymbols.length,
          });
        }

        return { previousQueries, previousFavorites };
      },
      onError: (_error, _variables, context) => {
        if (!context) {
          return;
        }
        for (const [key, data] of context.previousQueries) {
          queryClient.setQueryData(key, data);
        }
        if (context.previousFavorites !== undefined) {
          queryClient.setQueryData(radarQueryKeys.favorites(), context.previousFavorites);
        }
      },
      onSettled: () => {
        void queryClient.invalidateQueries({ queryKey: radarQueryKeys.queries() });
        void queryClient.invalidateQueries({ queryKey: radarQueryKeys.favorites() });
      },
    },
  );
}
