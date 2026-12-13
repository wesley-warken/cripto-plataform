package com.cryptostocks.radar.application.port.out;

import com.cryptostocks.radar.api.RadarTimeframe;
import com.cryptostocks.radar.domain.model.OhlcvCandle;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface OhlcvRepositoryPort {

    void upsertAll(Collection<OhlcvCandle> candles);

    /**
     * Returns up to {@code limit} candles sorted ascending by openTime.
     */
    List<OhlcvCandle> findLatestCandlesAsc(String symbol, RadarTimeframe timeframe, int limit);

    /**
     * Returns up to {@code limitPerAsset} latest closed daily candles per symbol (ascending by openTime).
     */
    Map<String, List<OhlcvCandle>> findLatestDailyCandlesBatchAsc(Collection<String> symbols, int limitPerAsset);
}
