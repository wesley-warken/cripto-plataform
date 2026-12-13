package com.cryptostocks.stocks.domain.model;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Stateless Value Object enforcing the strict 1..3 distinct US ticker invariant for Compare (FR-018/FR-019).
 */
public record ComparisonSet(List<String> tickers) {

    public static final int MAX_ALLOWED_TICKERS = 3;

    public ComparisonSet {
        if (tickers == null || tickers.isEmpty()) {
            throw StocksDomainException.compareLimitExceeded(
                "Informe entre 1 e 3 tickers americanos distintos para comparação."
            );
        }
        List<String> normalized = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String raw : tickers) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            for (String token : raw.split(",")) {
                String clean = token.trim().toUpperCase(Locale.ROOT);
                if (clean.isEmpty()) {
                    continue;
                }
                if (!StocksConstants.TICKER_PATTERN.matcher(clean).matches()) {
                    throw StocksDomainException.validationError("Ticker inválido para comparação: " + clean);
                }
                if (!seen.add(clean)) {
                    throw StocksDomainException.duplicateTickerInCompare(clean);
                }
                normalized.add(clean);
            }
        }
        if (normalized.isEmpty()) {
            throw StocksDomainException.compareLimitExceeded(
                "Informe entre 1 e 3 tickers americanos distintos para comparação."
            );
        }
        if (normalized.size() > MAX_ALLOWED_TICKERS) {
            throw StocksDomainException.compareLimitExceeded(
                "A comparação aceita no máximo 3 ações americanas simultaneamente. Foram informadas "
                    + normalized.size() + "."
            );
        }
        tickers = List.copyOf(normalized);
    }

    public static ComparisonSet of(List<String> rawTickers) {
        return new ComparisonSet(rawTickers);
    }
}
