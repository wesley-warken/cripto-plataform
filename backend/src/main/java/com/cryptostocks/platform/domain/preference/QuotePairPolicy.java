package com.cryptostocks.platform.domain.preference;

import com.cryptostocks.shared.domain.AssetSymbol;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.MarketType;
import com.cryptostocks.shared.domain.QuotePairResolution;
import java.util.Objects;
import java.util.Set;

/**
 * Pure deterministic quote pair resolution policy enforcing:
 * - Default USD with 0% accidental BRL redirection (SC-003, FR-008, FR-013)
 * - Explicit compatible pairs when user selects BRL or EUR and asset has liquid support (e.g. BTC/BRL, PETR4/BRL)
 * - Deterministic fallback to USD with explicit PT-BR notice when selected currency has no liquid pair
 */
public final class QuotePairPolicy {

    public QuotePairResolution resolve(
        AssetSymbol symbol,
        MarketType marketType,
        CurrencyCode requestedCurrency,
        Set<CurrencyCode> availableQuoteCurrencies
    ) {
        Objects.requireNonNull(symbol, "symbol must not be null");
        Objects.requireNonNull(marketType, "marketType must not be null");

        CurrencyCode requested = requestedCurrency != null ? requestedCurrency : CurrencyCode.USD;
        Set<CurrencyCode> available = (availableQuoteCurrencies == null || availableQuoteCurrencies.isEmpty())
            ? defaultAvailableQuotes(marketType)
            : availableQuoteCurrencies;

        if (marketType == MarketType.B3_STOCK) {
            if (requested == CurrencyCode.BRL || available.contains(requested)) {
                CurrencyCode resolved = available.contains(requested) ? requested : CurrencyCode.BRL;
                return new QuotePairResolution(
                    symbol,
                    marketType,
                    requested,
                    resolved,
                    symbol.value() + "/" + resolved.name(),
                    false,
                    null
                );
            }
            return new QuotePairResolution(
                symbol,
                marketType,
                requested,
                CurrencyCode.BRL,
                symbol.value() + "/BRL",
                false,
                "Ativo negociado nativamente na B3 em BRL; exibindo par " + symbol.value() + "/BRL."
            );
        }

        // Non-B3 assets (CRYPTO, US_STOCK, ETF, INDEX): USD NEVER redirects to BRL
        if (requested == CurrencyCode.USD) {
            return new QuotePairResolution(
                symbol,
                marketType,
                CurrencyCode.USD,
                CurrencyCode.USD,
                symbol.value() + "/USD",
                false,
                null
            );
        }

        if (available.contains(requested)) {
            return new QuotePairResolution(
                symbol,
                marketType,
                requested,
                requested,
                symbol.value() + "/" + requested.name(),
                false,
                null
            );
        }

        String notice = "Par direto em " + requested.name() + " indisponível para "
            + symbol.value() + "; exibindo referência padrão em USD.";
        return new QuotePairResolution(
            symbol,
            marketType,
            requested,
            CurrencyCode.USD,
            symbol.value() + "/USD",
            true,
            notice
        );
    }

    private Set<CurrencyCode> defaultAvailableQuotes(MarketType marketType) {
        return marketType == MarketType.B3_STOCK
            ? Set.of(CurrencyCode.BRL)
            : Set.of(CurrencyCode.USD);
    }
}
