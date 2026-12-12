import type { CurrencyCode, MarketType, QuoteNavigationTarget } from '@/shared/api/types';

export const DEFAULT_CURRENCY: CurrencyCode = 'USD';

export function normalizeCurrencyCode(raw: string | null | undefined): CurrencyCode {
  if (raw === 'USD' || raw === 'BRL' || raw === 'EUR') {
    return raw;
  }
  return DEFAULT_CURRENCY;
}

/**
 * Canonical route builder by MarketType matching specs/007-social-noticias-plataforma/contracts/openapi.yaml:
 * - CRYPTO -> /radar?symbol={symbol}&quote={currency}
 * - US_STOCK | ETF | INDEX -> /stocks/ticker/{symbol}?quote={currency}
 * - B3_STOCK -> /bubble?market=B3&symbol={symbol}&quote={currency}
 *
 * Guarantees 0% accidental BRL redirection when requested currency is USD (or when BRL is unsupported).
 */
export function buildAssetRoute(
  symbol: string,
  marketType: MarketType,
  quoteCurrency: CurrencyCode = DEFAULT_CURRENCY,
): string {
  const cleanSymbol = encodeURIComponent(symbol.trim().toUpperCase());
  const safeQuote = normalizeCurrencyCode(quoteCurrency);

  switch (marketType) {
    case 'CRYPTO':
      return `/radar?symbol=${cleanSymbol}&quote=${safeQuote}`;
    case 'US_STOCK':
    case 'ETF':
    case 'INDEX':
      return `/stocks/ticker/${cleanSymbol}?quote=${safeQuote}`;
    case 'B3_STOCK':
      return `/bubble?market=B3&symbol=${cleanSymbol}&quote=${safeQuote}`;
  }
}

export function resolveQuoteNavigation(params: {
  symbol: string;
  marketType: MarketType;
  requestedCurrency?: CurrencyCode;
  availableQuoteCurrencies?: CurrencyCode[];
}): QuoteNavigationTarget {
  const symbol = params.symbol.trim().toUpperCase();
  const requestedCurrency = normalizeCurrencyCode(params.requestedCurrency);
  const available =
    params.availableQuoteCurrencies && params.availableQuoteCurrencies.length > 0
      ? params.availableQuoteCurrencies
      : params.marketType === 'B3_STOCK'
        ? (['BRL'] as CurrencyCode[])
        : (['USD'] as CurrencyCode[]);

  let resolvedCurrency: CurrencyCode;
  let fallbackToUsdApplied = false;
  let pairNoticePtBr: string | null = null;

  if (available.includes(requestedCurrency)) {
    resolvedCurrency = requestedCurrency;
  } else if (params.marketType === 'B3_STOCK' && available.includes('BRL')) {
    resolvedCurrency = 'BRL';
  } else {
    resolvedCurrency = DEFAULT_CURRENCY;
    fallbackToUsdApplied = requestedCurrency !== DEFAULT_CURRENCY;
    if (fallbackToUsdApplied) {
      pairNoticePtBr = `Par direto em ${requestedCurrency} indisponível para ${symbol}; exibindo referência padrão em USD.`;
    }
  }

  return {
    symbol,
    marketType: params.marketType,
    requestedCurrency,
    resolvedCurrency,
    pairLabel: `${symbol}/${resolvedCurrency}`,
    fallbackToUsdApplied,
    pairNoticePtBr,
    targetRoute: buildAssetRoute(symbol, params.marketType, resolvedCurrency),
  };
}

/**
 * Resolves the safe navigation URL from a backend QuoteNavigationTarget,
 * preventing any accidental BRL redirect when user preference is USD.
 */
export function resolveTargetRouteForPreference(
  target: QuoteNavigationTarget,
  userPreferredCurrency: CurrencyCode,
): string {
  const safeCurrency =
    userPreferredCurrency === 'USD' && target.marketType !== 'B3_STOCK'
      ? 'USD'
      : target.resolvedCurrency;
  return buildAssetRoute(target.symbol, target.marketType, safeCurrency);
}
