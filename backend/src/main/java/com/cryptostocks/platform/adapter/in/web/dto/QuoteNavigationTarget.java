package com.cryptostocks.platform.adapter.in.web.dto;

import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.MarketType;
import com.cryptostocks.shared.domain.QuotePairResolution;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public record QuoteNavigationTarget(
    String symbol,
    MarketType marketType,
    CurrencyCode requestedCurrency,
    CurrencyCode resolvedCurrency,
    String pairLabel,
    boolean fallbackToUsdApplied,
    String pairNoticePtBr,
    String targetRoute
) {
    public static QuoteNavigationTarget from(QuotePairResolution resolution) {
        String encodedSymbol = URLEncoder.encode(resolution.symbol().value(), StandardCharsets.UTF_8);
        String quote = resolution.resolvedCurrency().name();
        String targetRoute = switch (resolution.marketType()) {
            case CRYPTO -> "/radar?symbol=" + encodedSymbol + "&quote=" + quote;
            case US_STOCK, ETF, INDEX -> "/stocks/ticker/" + encodedSymbol + "?quote=" + quote;
            case B3_STOCK -> "/bubble?market=B3&symbol=" + encodedSymbol + "&quote=" + quote;
        };
        return new QuoteNavigationTarget(
            resolution.symbol().value(),
            resolution.marketType(),
            resolution.requestedCurrency(),
            resolution.resolvedCurrency(),
            resolution.pairLabel(),
            resolution.fallbackToUsdApplied(),
            resolution.noticePtBr(),
            targetRoute
        );
    }
}
