package com.cryptostocks.shared.domain;

import java.util.Objects;

public record QuotePairResolution(
    AssetSymbol symbol,
    MarketType marketType,
    CurrencyCode requestedCurrency,
    CurrencyCode resolvedCurrency,
    String pairLabel,
    boolean fallbackToUsdApplied,
    String noticePtBr
) {
    public QuotePairResolution {
        Objects.requireNonNull(symbol, "symbol must not be null");
        Objects.requireNonNull(marketType, "marketType must not be null");
        Objects.requireNonNull(requestedCurrency, "requestedCurrency must not be null");
        Objects.requireNonNull(resolvedCurrency, "resolvedCurrency must not be null");
        Objects.requireNonNull(pairLabel, "pairLabel must not be null");
    }
}
