package com.cryptostocks.radar.domain.enums;

import java.util.List;

public enum RadarViewKey {
    BTC_ALT("btc-alt", "BTC x ALT", "/api/v1/radar/btc-alt/query", List.of(), "rank,asc"),
    PERFORMANCE("performance", "Performance", "/api/v1/radar/performance/query", List.of(), "rank,asc"),
    TRENDS("trends", "Tendências", "/api/v1/radar/trends/query", List.of(), "rank,asc"),
    RSI("rsi", "RSI", "/api/v1/radar/rsi/query", List.of(), "rank,asc"),
    STOCHASTIC("stochastic", "Estocástico", "/api/v1/radar/stochastic/query", List.of(), "rank,asc"),
    SUPERTREND("supertrend", "Supertrend", "/api/v1/radar/supertrend/query", List.of(ChartOverlay.SUPERTREND), "rank,asc"),
    ATTENTION_VOLUME("attention-volume", "Volume de Atenção", "/api/v1/radar/attention-volume/query", List.of(), "attentionVolumeRatio,desc"),
    MACD("macd", "MACD Signal", "/api/v1/radar/macd/query", List.of(), "rank,asc"),
    BOLLINGER("bollinger", "Bollinger", "/api/v1/radar/bollinger/query", List.of(ChartOverlay.BOLLINGER), "rank,asc"),
    MOVING_AVERAGES("moving-averages", "SMA / EMA", "/api/v1/radar/moving-averages/query", List.of(ChartOverlay.EMA_9, ChartOverlay.EMA_12, ChartOverlay.EMA_50), "rank,asc"),
    SUPPORT_RESISTANCE("support-resistance", "Suportes e Resistências", "/api/v1/radar/support-resistance/query", List.of(ChartOverlay.PIVOTS), "rank,asc");

    private final String slug;
    private final String label;
    private final String endpoint;
    private final List<ChartOverlay> defaultOverlays;
    private final String defaultSort;

    RadarViewKey(
        String slug,
        String label,
        String endpoint,
        List<ChartOverlay> defaultOverlays,
        String defaultSort
    ) {
        this.slug = slug;
        this.label = label;
        this.endpoint = endpoint;
        this.defaultOverlays = List.copyOf(defaultOverlays);
        this.defaultSort = defaultSort;
    }

    public String slug() {
        return slug;
    }

    public String label() {
        return label;
    }

    public String endpoint() {
        return endpoint;
    }

    public List<ChartOverlay> defaultOverlays() {
        return defaultOverlays;
    }

    public String defaultSort() {
        return defaultSort;
    }
}
