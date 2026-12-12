package com.cryptostocks.shared.adapter.persistence;

import com.cryptostocks.shared.domain.AssetSymbol;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.MarketType;
import com.cryptostocks.shared.port.AssetDirectoryPort;
import com.cryptostocks.shared.port.TextSanitizerPort;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AssetDirectoryAdapter implements AssetDirectoryPort {

    private final SharedAssetRepository assetRepository;
    private final TextSanitizerPort textSanitizer;
    private final Clock clock;

    public AssetDirectoryAdapter(
        SharedAssetRepository assetRepository,
        TextSanitizerPort textSanitizer,
        Clock clock
    ) {
        this.assetRepository = assetRepository;
        this.textSanitizer = textSanitizer;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AssetDescriptor> findById(UUID assetId) {
        if (assetId == null) {
            return Optional.empty();
        }
        return assetRepository.findById(assetId).map(this::toDescriptor);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, AssetDescriptor> findAllByIds(Collection<UUID> assetIds) {
        if (assetIds == null || assetIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, AssetDescriptor> result = new LinkedHashMap<>();
        for (SharedAssetEntity entity : assetRepository.findAllByIdIn(assetIds)) {
            result.put(entity.getId(), toDescriptor(entity));
        }
        return Map.copyOf(result);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AssetDescriptor> findBySymbolAndMarket(AssetSymbol symbol, MarketType marketType) {
        Objects.requireNonNull(symbol, "symbol must not be null");
        Objects.requireNonNull(marketType, "marketType must not be null");
        return assetRepository.findBySymbolAndMarketType(symbol.value(), marketType)
            .map(this::toDescriptor);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AssetDescriptor> findByAliasOrSymbol(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }
        String cleaned = rawToken.trim();
        Optional<SharedAssetEntity> bySymbol =
            assetRepository.findFirstBySymbolIgnoreCaseAndActiveTrueOrderByMarketCapRankAsc(cleaned);
        if (bySymbol.isPresent()) {
            return bySymbol.map(this::toDescriptor);
        }
        return assetRepository.findFirstByDisplayNameIgnoreCaseAndActiveTrueOrderByMarketCapRankAsc(cleaned)
            .map(this::toDescriptor);
    }

    @Override
    @Transactional
    public AssetDescriptor findOrRegisterAsset(
        MarketType marketType,
        String symbol,
        String name,
        String externalProviderId
    ) {
        Objects.requireNonNull(marketType, "marketType must not be null");
        AssetSymbol canonicalSymbol = AssetSymbol.of(symbol);
        return assetRepository.findBySymbolAndMarketType(canonicalSymbol.value(), marketType)
            .map(this::toDescriptor)
            .orElseGet(() -> {
                CurrencyCode primaryCurrency = marketType == MarketType.B3_STOCK
                    ? CurrencyCode.BRL
                    : CurrencyCode.USD;
                String[] availableQuotes = new String[]{primaryCurrency.name()};
                String cleanName = textSanitizer.toStrictPlainText(
                    (name == null || name.isBlank()) ? canonicalSymbol.value() : name,
                    160
                );
                String coingeckoId = marketType == MarketType.CRYPTO && externalProviderId != null
                    ? textSanitizer.toStrictPlainText(externalProviderId, 120).toLowerCase(Locale.ROOT)
                    : null;
                SharedAssetEntity created = new SharedAssetEntity(
                    canonicalSymbol.value(),
                    marketType,
                    cleanName,
                    primaryCurrency,
                    availableQuotes,
                    false,
                    null,
                    coingeckoId,
                    null,
                    null,
                    true,
                    Instant.now(clock)
                );
                return toDescriptor(assetRepository.save(created));
            });
    }

    private AssetDescriptor toDescriptor(SharedAssetEntity entity) {
        Set<CurrencyCode> quotes = EnumSet.noneOf(CurrencyCode.class);
        if (entity.getAvailableQuoteCurrencies() != null) {
            Arrays.stream(entity.getAvailableQuoteCurrencies())
                .filter(Objects::nonNull)
                .forEach(code -> {
                    try {
                        quotes.add(CurrencyCode.valueOf(code.trim().toUpperCase(Locale.ROOT)));
                    } catch (IllegalArgumentException ignored) {
                        // ignore unsupported legacy currency codes
                    }
                });
        }
        if (quotes.isEmpty()) {
            quotes.add(entity.getPrimaryQuoteCurrency());
        }
        return new AssetDescriptor(
            entity.getId(),
            AssetSymbol.of(entity.getSymbol()),
            entity.getMarketType(),
            entity.getDisplayName(),
            entity.getPrimaryQuoteCurrency(),
            Set.copyOf(quotes)
        );
    }
}
