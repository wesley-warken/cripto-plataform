package com.cryptostocks.radar.adapter.in.web.dto;

import com.cryptostocks.radar.api.RadarFreshnessStatus;
import com.cryptostocks.radar.domain.enums.MovingAverageType;
import com.cryptostocks.radar.domain.enums.OscillatorZone;
import com.cryptostocks.radar.domain.enums.RelativePosition;
import com.cryptostocks.radar.domain.enums.SignedDirection;
import com.cryptostocks.radar.domain.enums.SupertrendDirection;
import com.cryptostocks.radar.domain.enums.TrendLevel;

/**
 * Immutable OpenAPI 3.1 row DTOs for all 11 Radar screening views.
 * Every decimal value is serialized as an exact plain DecimalString (zero scientific notation, zero float/double).
 */
public final class RadarViewRows {

    private RadarViewRows() {}

    public record BtcAltRow(
        String symbol, String name, int rank, boolean isStablecoin, boolean isFavorite,
        String currentPrice, int priceDecimalPlaces, RadarFreshnessStatus dataStatus,
        String btcRel1h, String btcRel1d, String btcRel7d, String btcRel30d, String btcRel120d
    ) {}

    public record PerformanceRow(
        String symbol, String name, int rank, boolean isStablecoin, boolean isFavorite,
        String currentPrice, int priceDecimalPlaces, RadarFreshnessStatus dataStatus,
        String perf1d, String perf1w, String perf1m, String perf3m, String perf6m, String perf1y,
        TrendLevel trendShortTerm
    ) {}

    public record TrendsRow(
        String symbol, String name, int rank, boolean isStablecoin, boolean isFavorite,
        String currentPrice, int priceDecimalPlaces, RadarFreshnessStatus dataStatus,
        TrendLevel trendShortTerm, String trendShortTransition, String trendShortTransitionLabel,
        TrendLevel trendMediumTerm, String trendMediumTransition, String trendMediumTransitionLabel,
        TrendLevel trendLongTerm, String trendLongTransition, String trendLongTransitionLabel
    ) {}

    public record RsiRow(
        String symbol, String name, int rank, boolean isStablecoin, boolean isFavorite,
        String currentPrice, int priceDecimalPlaces, RadarFreshnessStatus dataStatus,
        String rsi1h, OscillatorZone rsi1hZone, String rsiMa1h,
        String rsi4h, OscillatorZone rsi4hZone, String rsiMa4h,
        String rsi1d, OscillatorZone rsi1dZone, String rsiMa1d,
        String rsi1w, OscillatorZone rsi1wZone, String rsiMa1w
    ) {}

    public record StochasticRow(
        String symbol, String name, int rank, boolean isStablecoin, boolean isFavorite,
        String currentPrice, int priceDecimalPlaces, RadarFreshnessStatus dataStatus,
        String stochFastValue, OscillatorZone stochFastStatus,
        String stochSlowValue, OscillatorZone stochSlowStatus
    ) {}

    public record SupertrendRow(
        String symbol, String name, int rank, boolean isStablecoin, boolean isFavorite,
        String currentPrice, int priceDecimalPlaces, RadarFreshnessStatus dataStatus,
        SupertrendDirection supertrend1hDir, String supertrend1hFlipPrice,
        SupertrendDirection supertrend4hDir, String supertrend4hFlipPrice,
        SupertrendDirection supertrend1dDir, String supertrend1dFlipPrice,
        SupertrendDirection supertrend1wDir, String supertrend1wFlipPrice
    ) {}

    public record AttentionVolumeRow(
        String symbol, String name, int rank, boolean isStablecoin, boolean isFavorite,
        String currentPrice, int priceDecimalPlaces, RadarFreshnessStatus dataStatus,
        String dailySignedChangePct, String dailyAbsChangePct, String avg10dAbsChangePct,
        String attentionVolumeRatio, boolean attentionVolumeTriggered, SignedDirection attentionVolumeDirection
    ) {}

    public record MacdRow(
        String symbol, String name, int rank, boolean isStablecoin, boolean isFavorite,
        String currentPrice, int priceDecimalPlaces, RadarFreshnessStatus dataStatus,
        SignedDirection macdStatus, String macdLine, String macdSignalLine, String macdHistogram
    ) {}

    public record BollingerRow(
        String symbol, String name, int rank, boolean isStablecoin, boolean isFavorite,
        String currentPrice, int priceDecimalPlaces, RadarFreshnessStatus dataStatus,
        RelativePosition bbUpperPosition, RelativePosition bbLowerPosition,
        String bbUpperPrice, String bbMiddlePrice, String bbLowerPrice
    ) {}

    public record MovingAveragesRow(
        String symbol, String name, int rank, boolean isStablecoin, boolean isFavorite,
        String currentPrice, int priceDecimalPlaces, RadarFreshnessStatus dataStatus,
        MovingAverageType maType,
        RelativePosition ma9Vs12, RelativePosition ma9Vs26, RelativePosition ma9Vs50, RelativePosition ma9Vs100,
        RelativePosition ema12Vs50_1h, RelativePosition ema12Vs50_4h, RelativePosition ema12Vs50_1d
    ) {}

    public record SupportResistanceRow(
        String symbol, String name, int rank, boolean isStablecoin, boolean isFavorite,
        String currentPrice, int priceDecimalPlaces, RadarFreshnessStatus dataStatus,
        String pivotPoint, String support1, String support2, String support3,
        String resistance1, String resistance2, String resistance3
    ) {}
}
