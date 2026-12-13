package com.cryptostocks.radar.application.port.out;

import com.cryptostocks.radar.domain.model.OhlcvCandle;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface CoinGeckoMarketPort {

    List<CoinGeckoMarketCoin> fetchTop250Markets();

    Optional<GlobalCryptoStats> fetchGlobalStats();

    List<OhlcvCandle> fetchFallbackDailyOhlc(String symbol, String coingeckoId, int days);

    int currentMonthlyRequestCount();

    record CoinGeckoMarketCoin(
        String coingeckoId,
        String symbol,
        String name,
        int marketCapRank,
        BigDecimal currentPriceUsd,
        BigDecimal marketCapUsd,
        BigDecimal volume24hUsd,
        BigDecimal priceChangePct24h,
        boolean stablecoin,
        Instant observedAt
    ) {}

    record GlobalCryptoStats(
        BigDecimal btcDominancePct,
        BigDecimal marketCapChangePct24h,
        Instant observedAt
    ) {}
}
