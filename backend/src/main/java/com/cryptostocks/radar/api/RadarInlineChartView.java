package com.cryptostocks.radar.api;

import com.cryptostocks.shared.domain.CurrencyCode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record RadarInlineChartView(
    String symbol,
    String name,
    int marketCapRank,
    RadarTimeframe timeframe,
    CurrencyCode currency,
    int priceDecimalPlaces,
    List<InlineChartCandleView> candles,
    List<InlineChartRsiPointView> rsiSeries,
    RadarFreshnessStatus freshnessStatus,
    boolean stale,
    Instant asOf
) {
    public RadarInlineChartView {
        candles = candles == null ? List.of() : List.copyOf(candles);
        rsiSeries = rsiSeries == null ? List.of() : List.copyOf(rsiSeries);
    }

    public record InlineChartCandleView(
        Instant openTime,
        BigDecimal open,
        BigDecimal high,
        BigDecimal low,
        BigDecimal close,
        BigDecimal volume
    ) {}

    public record InlineChartRsiPointView(
        Instant time,
        BigDecimal rsi,
        BigDecimal rsiMa
    ) {}
}
