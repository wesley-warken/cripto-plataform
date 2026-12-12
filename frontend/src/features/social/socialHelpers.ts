import type { SortingState } from '@tanstack/react-table';
import type {
  CurrencyCode,
  QuoteNavigationTarget,
  SocialRankingSort,
  SocialSourceAvailabilityStatus,
} from '@/shared/api/types';
import { buildAssetRoute, resolveTargetRouteForPreference } from '@/shared/utils/quoteLink';

export interface SocialSortOption {
  value: SocialRankingSort;
  label: string;
}

export const SOCIAL_SORT_OPTIONS: SocialSortOption[] = [
  { value: 'rank,asc', label: 'Posição no ranking (1º → último)' },
  { value: 'engagementScore,desc', label: 'Maior pontuação de engajamento' },
  { value: 'mentionCount,desc', label: 'Mais menções comunitárias' },
  { value: 'interactionCount,desc', label: 'Mais interações' },
  { value: 'activityDeltaPct,desc', label: 'Maior alta de atividade' },
  { value: 'activityDeltaPct,asc', label: 'Menor atividade / queda' },
];

export const DEFAULT_SOCIAL_NON_ADVISORY_NOTICE =
  'Alto engajamento comunitário ou menções por influenciadores têm caráter estritamente informativo e não constituem recomendação de compra, venda ou alocação financeira.';

export function socialSortToTableState(sort: SocialRankingSort): SortingState {
  switch (sort) {
    case 'rank,asc':
      return [{ id: 'rankPosition', desc: false }];
    case 'engagementScore,desc':
      return [{ id: 'engagementScore', desc: true }];
    case 'mentionCount,desc':
      return [{ id: 'mentionCount', desc: true }];
    case 'interactionCount,desc':
      return [{ id: 'interactionCount', desc: true }];
    case 'activityDeltaPct,desc':
      return [{ id: 'activityDeltaPct', desc: true }];
    case 'activityDeltaPct,asc':
      return [{ id: 'activityDeltaPct', desc: false }];
  }
}

export function tableStateToSocialSort(
  nextState: SortingState,
  currentSort: SocialRankingSort,
): SocialRankingSort {
  const primary = nextState[0];
  if (!primary) {
    return 'rank,asc';
  }
  switch (primary.id) {
    case 'rankPosition':
      return 'rank,asc';
    case 'engagementScore':
      return 'engagementScore,desc';
    case 'mentionCount':
      return 'mentionCount,desc';
    case 'interactionCount':
      return 'interactionCount,desc';
    case 'activityDeltaPct':
      if (currentSort === 'activityDeltaPct,desc') {
        return 'activityDeltaPct,asc';
      }
      return 'activityDeltaPct,desc';
    default:
      return 'rank,asc';
  }
}

export function formatSourceNetworkLabel(sourceCode: string): string {
  switch (sourceCode.toUpperCase()) {
    case 'BLUESKY_PUBLIC':
      return 'Bluesky';
    case 'COINGECKO_TRENDING':
      return 'CoinGecko Trending';
    case 'REDDIT_OAUTH':
      return 'Reddit';
    case 'X_TWITTER':
      return 'X / Twitter';
    default:
      return sourceCode;
  }
}

export function formatAvailabilityLabel(status: SocialSourceAvailabilityStatus): string {
  switch (status) {
    case 'OPERATIONAL':
      return 'Operacional';
    case 'DEGRADED':
      return 'Degradada';
    case 'RATE_LIMITED':
      return 'Limite temporário';
    case 'UNAVAILABLE_REGIONAL':
      return 'Restrição regional';
    case 'UNAVAILABLE_PAID_ONLY':
      return 'Acesso pago externo';
    case 'DISABLED':
      return 'Opcional desativada';
  }
}

export interface ResolvedSocialChartLink {
  to: string;
  resolvedCurrency: CurrencyCode;
  pairLabel: string;
  fallbackToUsdApplied: boolean;
  pairNoticePtBr: string | null;
}

/**
 * Resolves the chart navigation route strictly honoring the user's configured currency
 * (USD default, 0% accidental BRL redirect) and surfacing transparent USD fallback notices.
 */
export function resolveSocialChartNavigation(
  target: QuoteNavigationTarget,
  userPreferredCurrency: CurrencyCode,
): ResolvedSocialChartLink {
  const cleanSymbol = target.symbol.trim().toUpperCase();

  if (userPreferredCurrency === 'USD' && target.marketType !== 'B3_STOCK') {
    return {
      to: resolveTargetRouteForPreference(target, 'USD'),
      resolvedCurrency: 'USD',
      pairLabel: `${cleanSymbol}/USD`,
      fallbackToUsdApplied: false,
      pairNoticePtBr: null,
    };
  }

  const resolvedCurrency: CurrencyCode =
    target.requestedCurrency === userPreferredCurrency ? target.resolvedCurrency : 'USD';
  const to =
    target.requestedCurrency === userPreferredCurrency
      ? resolveTargetRouteForPreference(target, userPreferredCurrency)
      : buildAssetRoute(cleanSymbol, target.marketType, resolvedCurrency);

  const fallbackToUsdApplied =
    target.requestedCurrency === userPreferredCurrency
      ? target.fallbackToUsdApplied
      : userPreferredCurrency !== 'USD';

  const pairNoticePtBr =
    target.requestedCurrency === userPreferredCurrency
      ? target.pairNoticePtBr
      : fallbackToUsdApplied
        ? `Par direto em ${userPreferredCurrency} indisponível para ${cleanSymbol}; exibindo referência padrão em USD.`
        : null;

  return {
    to,
    resolvedCurrency,
    pairLabel: `${cleanSymbol}/${resolvedCurrency}`,
    fallbackToUsdApplied,
    pairNoticePtBr,
  };
}
