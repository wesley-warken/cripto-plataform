package com.cryptostocks.radar.domain.model;

import com.cryptostocks.radar.api.RadarFreshnessStatus;
import com.cryptostocks.radar.domain.enums.OscillatorZone;
import com.cryptostocks.radar.domain.enums.RelativePosition;
import com.cryptostocks.radar.domain.enums.SignedDirection;
import com.cryptostocks.radar.domain.enums.SupertrendDirection;
import com.cryptostocks.radar.domain.enums.TrendLevel;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Pure immutable technical snapshot consolidating all 11 screening views for a single crypto asset.
 * Strictly BigDecimal (zero double/float). Missing history is represented as {@code null}.
 */
public record AssetTechnicalSnapshot(
    // Block A
    String symbol,
    UUID cycleId,
    String name,
    boolean isStablecoin,
    int marketCapRank,
    BigDecimal currentPriceUsd,
    BigDecimal marketCapUsd,
    BigDecimal volume24hUsd,
    int priceDecimalPlaces,
    RadarFreshnessStatus dataStatus,
    Instant asOf,

    // Block B
    BigDecimal btcRel1h,
    BigDecimal btcRel1d,
    BigDecimal btcRel7d,
    BigDecimal btcRel30d,
    BigDecimal btcRel120d,
    BigDecimal priceChange1hPct,
    BigDecimal priceChange4hPct,
    BigDecimal perf1d,
    BigDecimal perf1w,
    BigDecimal perf1m,
    BigDecimal perf3m,
    BigDecimal perf6m,
    BigDecimal perf1y,

    // Block C
    TrendLevel trend1h,
    TrendLevel trend1hPrev,
    String trend1hTransition,
    TrendLevel trendShortTerm,
    TrendLevel trendMediumTerm,
    TrendLevel trendLongTerm,
    TrendLevel trendShortPrev,
    TrendLevel trendMediumPrev,
    TrendLevel trendLongPrev,
    String trendShortTransition,
    String trendMediumTransition,
    String trendLongTransition,

    // Block D
    BigDecimal rsi1h,
    BigDecimal rsiMa1h,
    BigDecimal rsi4h,
    BigDecimal rsiMa4h,
    BigDecimal rsi1d,
    BigDecimal rsiMa1d,
    BigDecimal rsi1w,
    BigDecimal rsiMa1w,
    OscillatorZone rsi1hZone,
    OscillatorZone rsi4hZone,
    OscillatorZone rsi1dZone,
    OscillatorZone rsi1wZone,
    BigDecimal stochFastValue,
    BigDecimal stochSlowValue,
    OscillatorZone stochFastStatus,
    OscillatorZone stochSlowStatus,

    // Block E
    SupertrendDirection supertrend1hDir,
    SupertrendDirection supertrend4hDir,
    SupertrendDirection supertrend1dDir,
    SupertrendDirection supertrend1wDir,
    BigDecimal supertrend1hFlipPrice,
    BigDecimal supertrend4hFlipPrice,
    BigDecimal supertrend1dFlipPrice,
    BigDecimal supertrend1wFlipPrice,
    BigDecimal dailySignedChangePct,
    BigDecimal dailyAbsChangePct,
    BigDecimal avg10dAbsChangePct,
    BigDecimal attentionVolumeRatio,
    boolean attentionVolumeTriggered,
    SignedDirection attentionVolumeDirection,
    BigDecimal macdLine,
    BigDecimal macdSignalLine,
    BigDecimal macdHistogram,
    SignedDirection macdStatus,
    BigDecimal bbUpperPrice,
    BigDecimal bbMiddlePrice,
    BigDecimal bbLowerPrice,
    RelativePosition bbUpperPosition,
    RelativePosition bbLowerPosition,

    // Block F
    RelativePosition sma9Vs12,
    RelativePosition sma9Vs26,
    RelativePosition sma9Vs50,
    RelativePosition sma9Vs100,
    RelativePosition ema9Vs12,
    RelativePosition ema9Vs26,
    RelativePosition ema9Vs50,
    RelativePosition ema9Vs100,
    RelativePosition ema12Vs501h,
    RelativePosition ema12Vs504h,
    RelativePosition ema12Vs501d,
    BigDecimal pivotPoint,
    BigDecimal support1,
    BigDecimal support2,
    BigDecimal support3,
    BigDecimal resistance1,
    BigDecimal resistance2,
    BigDecimal resistance3
) {
    public AssetTechnicalSnapshot {
        Objects.requireNonNull(symbol, "symbol must not be null");
        Objects.requireNonNull(cycleId, "cycleId must not be null");
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(currentPriceUsd, "currentPriceUsd must not be null");
        Objects.requireNonNull(marketCapUsd, "marketCapUsd must not be null");
        Objects.requireNonNull(volume24hUsd, "volume24hUsd must not be null");
        Objects.requireNonNull(dataStatus, "dataStatus must not be null");
        Objects.requireNonNull(asOf, "asOf must not be null");
    }

    public AssetTechnicalSnapshot markStale(UUID newCycleId) {
        return new AssetTechnicalSnapshot(
            symbol, newCycleId, name, isStablecoin, marketCapRank,
            currentPriceUsd, marketCapUsd, volume24hUsd, priceDecimalPlaces,
            RadarFreshnessStatus.STALE, asOf,
            btcRel1h, btcRel1d, btcRel7d, btcRel30d, btcRel120d,
            priceChange1hPct, priceChange4hPct,
            perf1d, perf1w, perf1m, perf3m, perf6m, perf1y,
            trend1h, trend1hPrev, trend1hTransition,
            trendShortTerm, trendMediumTerm, trendLongTerm,
            trendShortPrev, trendMediumPrev, trendLongPrev,
            trendShortTransition, trendMediumTransition, trendLongTransition,
            rsi1h, rsiMa1h, rsi4h, rsiMa4h, rsi1d, rsiMa1d, rsi1w, rsiMa1w,
            rsi1hZone, rsi4hZone, rsi1dZone, rsi1wZone,
            stochFastValue, stochSlowValue, stochFastStatus, stochSlowStatus,
            supertrend1hDir, supertrend4hDir, supertrend1dDir, supertrend1wDir,
            supertrend1hFlipPrice, supertrend4hFlipPrice, supertrend1dFlipPrice, supertrend1wFlipPrice,
            dailySignedChangePct, dailyAbsChangePct, avg10dAbsChangePct,
            attentionVolumeRatio, attentionVolumeTriggered, attentionVolumeDirection,
            macdLine, macdSignalLine, macdHistogram, macdStatus,
            bbUpperPrice, bbMiddlePrice, bbLowerPrice, bbUpperPosition, bbLowerPosition,
            sma9Vs12, sma9Vs26, sma9Vs50, sma9Vs100,
            ema9Vs12, ema9Vs26, ema9Vs50, ema9Vs100,
            ema12Vs501h, ema12Vs504h, ema12Vs501d,
            pivotPoint, support1, support2, support3, resistance1, resistance2, resistance3
        );
    }
}
