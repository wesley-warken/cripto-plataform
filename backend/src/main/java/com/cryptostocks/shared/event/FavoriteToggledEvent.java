package com.cryptostocks.shared.event;

import com.cryptostocks.shared.domain.AssetSymbol;
import com.cryptostocks.shared.domain.MarketType;
import com.cryptostocks.shared.domain.OwnerId;
import java.time.Instant;
import java.util.UUID;

public record FavoriteToggledEvent(
    OwnerId ownerId,
    UUID assetId,
    MarketType marketType,
    AssetSymbol symbol,
    boolean favorited,
    Instant occurredAt
) {}
