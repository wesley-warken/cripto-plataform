package com.cryptostocks.radar.application.port.in;

import com.cryptostocks.radar.api.RadarFreshnessStatus;
import com.cryptostocks.radar.api.RadarTimeframe;
import com.cryptostocks.radar.domain.enums.ChartOverlay;
import com.cryptostocks.shared.domain.CurrencyCode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public interface GetInlineChartUseCase {

    InlineChartResult getInlineChart(
        String symbol,
        RadarTimeframe timeframe,
        List<ChartOverlay> overlays,
        CurrencyCode requestedCurrency,
        int limit
    );

    record InlineChartResult(
        String symbol,
        String name,
        int rank,
        RadarTimeframe timeframe,
        CurrencyCode currency,
        int priceDecimalPlaces,
        List<CandlePoint> candles,
        List<RsiPoint> rsiSeries,
        List<ChartOverlay> activeOverlays,
        List<BollingerPoint> bollingerOverlay,
        Instant asOf,
        boolean stale,
        RadarFreshnessStatus dataStatus,
        String nonAdvisoryNotice
    ) {}

    record CandlePoint(
        Instant openTime,
        BigDecimal open,
        BigDecimal high,
        BigDecimal low,
        BigDecimal close,
        BigDecimal volume
    ) {}

    record RsiPoint(
        Instant time,
        BigDecimal rsi,
        BigDecimal rsiMa
    ) {}

    record BollingerPoint(
        Instant time,
        BigDecimal upper,
        BigDecimal middle,
        BigDecimal lower
    ) {}
}
