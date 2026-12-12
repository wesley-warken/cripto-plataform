package com.cryptostocks.shared.port;

import com.cryptostocks.shared.domain.AssetSymbol;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.MarketType;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface AssetDirectoryPort {

    Optional<AssetDescriptor> findById(UUID assetId);

    Map<UUID, AssetDescriptor> findAllByIds(Collection<UUID> assetIds);

    Optional<AssetDescriptor> findBySymbolAndMarket(AssetSymbol symbol, MarketType marketType);

    Optional<AssetDescriptor> findByAliasOrSymbol(String rawToken);

    AssetDescriptor findOrRegisterAsset(
        MarketType marketType,
        String symbol,
        String name,
        String externalProviderId
    );

    record AssetDescriptor(
        UUID id,
        AssetSymbol symbol,
        MarketType marketType,
        String displayName,
        CurrencyCode primaryQuoteCurrency,
        Set<CurrencyCode> availableQuoteCurrencies
    ) {}
}
