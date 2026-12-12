package com.cryptostocks.shared.adapter.persistence;

import com.cryptostocks.shared.domain.AssetSymbol;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.MarketType;
import com.cryptostocks.shared.domain.QuotePairResolution;
import com.cryptostocks.shared.port.AssetDirectoryPort;
import com.cryptostocks.shared.port.CurrencyPreferencePort;
import java.time.ZoneId;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

/**
 * Fallback CurrencyPreferencePort bean active ONLY until platform's GlobalPreferenceService (US1)
 * is registered via DIP. Guarantees USD default and 0% accidental BRL redirects.
 */
@Component
@ConditionalOnMissingBean(CurrencyPreferencePort.class)
public class FallbackCurrencyPreferenceAdapter implements CurrencyPreferencePort {

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("America/Sao_Paulo");

    private final AssetDirectoryPort assetDirectoryPort;
    private final AtomicReference<CurrencyCode> preferredCurrency = new AtomicReference<>(CurrencyCode.USD);

    public FallbackCurrencyPreferenceAdapter(AssetDirectoryPort assetDirectoryPort) {
        this.assetDirectoryPort = assetDirectoryPort;
    }

    @Override
    public CurrencyCode currentPreferredCurrency() {
        return preferredCurrency.get();
    }

    @Override
    public ZoneId currentDisplayZoneId() {
        return DEFAULT_ZONE;
    }

    @Override
    public void updatePreferredCurrency(CurrencyCode currency) {
        preferredCurrency.set(Objects.requireNonNull(currency, "currency must not be null"));
    }

    @Override
    public QuotePairResolution resolveQuotePair(AssetSymbol symbol, MarketType marketType) {
        return resolveQuotePair(symbol, marketType, currentPreferredCurrency());
    }

    @Override
    public QuotePairResolution resolveQuotePair(
        AssetSymbol symbol,
        MarketType marketType,
        CurrencyCode requestedCurrency
    ) {
        Objects.requireNonNull(symbol, "symbol must not be null");
        Objects.requireNonNull(marketType, "marketType must not be null");
        CurrencyCode requested = requestedCurrency != null ? requestedCurrency : CurrencyCode.USD;

        if (marketType == MarketType.B3_STOCK) {
            return new QuotePairResolution(
                symbol,
                marketType,
                requested,
                CurrencyCode.BRL,
                symbol.value() + "/BRL",
                false,
                null
            );
        }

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

        Optional<AssetDirectoryPort.AssetDescriptor> descriptor =
            assetDirectoryPort.findBySymbolAndMarket(symbol, marketType);
        Set<CurrencyCode> available = descriptor
            .map(AssetDirectoryPort.AssetDescriptor::availableQuoteCurrencies)
            .orElse(Set.of(CurrencyCode.USD));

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

        String notice = "Par direto em " + requested.name() + " indisponível para " + symbol.value()
            + "; exibindo referência padrão em USD.";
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
}
