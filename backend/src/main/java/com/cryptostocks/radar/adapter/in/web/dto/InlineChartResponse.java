package com.cryptostocks.radar.adapter.in.web.dto;

import com.cryptostocks.radar.api.RadarFreshnessStatus;
import com.cryptostocks.radar.domain.enums.ChartOverlay;
import com.cryptostocks.shared.domain.CurrencyCode;
import java.time.Instant;
import java.util.List;

public record InlineChartResponse(
    String symbol,
    String name,
    int rank,
    String timeframe,
    CurrencyCode currency,
    int priceDecimalPlaces,
    List<InlineChartCandleDto> candles,
    List<InlineChartRsiPointDto> rsiSeries,
    List<ChartOverlay> activeOverlays,
    List<InlineChartBollingerPointDto> bollingerOverlay,
    Instant asOf,
    boolean stale,
    RadarFreshnessStatus dataStatus,
    String nonAdvisoryNotice
) {
    public record InlineChartCandleDto(
        Instant openTime,
        String open,
        String high,
        String low,
        String close,
        String volume
    ) {}

    public record InlineChartRsiPointDto(
        Instant time,
        String rsi,
        String rsiMa
    ) {}

    public record InlineChartBollingerPointDto(
        Instant time,
        String upper,
        String middle,
        String lower
    ) {}
}
