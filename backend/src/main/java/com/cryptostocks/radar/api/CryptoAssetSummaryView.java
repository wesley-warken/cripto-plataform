package com.cryptostocks.radar.api;

public record CryptoAssetSummaryView(
    String symbol,
    String name,
    boolean isStablecoin,
    int marketCapRank,
    int decimalPlaces
) {}
