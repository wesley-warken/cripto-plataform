package com.cryptostocks.radar.api;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface CryptoMarketDataPort {

    List<CryptoQuoteView> getCurrentQuotes(Collection<String> symbols);

    List<CryptoQuoteView> getTop250Quotes();

    List<CryptoAssetSummaryView> getMonitoredUniverse();

    List<OhlcvCandleView> getOhlcvCandles(String symbol, RadarTimeframe timeframe, int limit);

    Map<String, List<OhlcvCandleView>> getLatestDailyCandlesBatch(int limitPerAsset);

    Optional<CryptoQuoteView> findQuoteBySymbol(String symbol);
}
