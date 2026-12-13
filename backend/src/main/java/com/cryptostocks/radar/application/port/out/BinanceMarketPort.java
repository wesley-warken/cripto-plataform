package com.cryptostocks.radar.application.port.out;

import com.cryptostocks.radar.api.RadarTimeframe;
import com.cryptostocks.radar.domain.model.OhlcvCandle;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public interface BinanceMarketPort {

    Map<String, SpotTicker> fetchAllUsdtSpotTickers();

    List<OhlcvCandle> fetchKlines(String symbol, String binancePair, RadarTimeframe timeframe, int limit);

    int lastObservedUsedWeight1m();

    record SpotTicker(
        String binancePair,
        String baseSymbol,
        BigDecimal lastPriceUsd,
        BigDecimal quoteVolume24hUsd,
        BigDecimal priceChangePct24h,
        Instant observedAt
    ) {}
}
