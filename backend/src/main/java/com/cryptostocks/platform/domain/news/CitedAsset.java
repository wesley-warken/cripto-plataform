package com.cryptostocks.platform.domain.news;

import com.cryptostocks.shared.domain.AssetSymbol;
import com.cryptostocks.shared.domain.MarketType;
import java.util.Objects;

public record CitedAsset(
    AssetSymbol assetSymbol,
    MarketType marketType,
    String displayLabel
) {
    public static final int MAX_DISPLAY_LABEL_LENGTH = 80;

    public CitedAsset {
        Objects.requireNonNull(assetSymbol, "assetSymbol must not be null");
        Objects.requireNonNull(marketType, "marketType must not be null");
        Objects.requireNonNull(displayLabel, "displayLabel must not be null");
        String trimmed = displayLabel.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("displayLabel must not be blank");
        }
        if (trimmed.length() > MAX_DISPLAY_LABEL_LENGTH) {
            trimmed = trimmed.substring(0, MAX_DISPLAY_LABEL_LENGTH).trim();
        }
        displayLabel = trimmed;
    }

    public static CitedAsset of(AssetSymbol symbol, MarketType marketType, String displayName) {
        Objects.requireNonNull(symbol, "symbol must not be null");
        Objects.requireNonNull(marketType, "marketType must not be null");
        String cleanName = (displayName == null || displayName.isBlank()) ? symbol.value() : displayName.trim();
        String label = cleanName.equalsIgnoreCase(symbol.value())
            ? symbol.value()
            : cleanName + " (" + symbol.value() + ")";
        return new CitedAsset(symbol, marketType, label);
    }
}
