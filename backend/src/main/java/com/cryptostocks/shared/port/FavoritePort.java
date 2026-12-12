package com.cryptostocks.shared.port;

import com.cryptostocks.shared.domain.AssetSymbol;
import com.cryptostocks.shared.domain.MarketType;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface FavoritePort {

    List<FavoriteEntry> listFavorites(MarketType marketType);

    Set<AssetSymbol> listFavoriteSymbols(MarketType marketType);

    boolean isFavorite(MarketType marketType, AssetSymbol symbol);

    FavoriteEntry addFavorite(MarketType marketType, AssetSymbol symbol);

    FavoriteEntry addFavoriteByAssetId(MarketType marketType, UUID assetId);

    void removeFavorite(MarketType marketType, AssetSymbol symbol);

    void removeFavoriteByAssetId(MarketType marketType, UUID assetId);

    record FavoriteEntry(
        UUID assetId,
        MarketType marketType,
        AssetSymbol symbol,
        String displayName,
        Instant createdAt
    ) {}
}
