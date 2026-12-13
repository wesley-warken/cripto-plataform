package com.cryptostocks.radar.api;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Public immutable read-only technical snapshot DTO exposed by {@code radar :: api}
 * to downstream modules ({@code portfolio}, {@code monitor}, {@code bubble}, {@code technicalanalysis}).
 * Strictly BigDecimal (zero double/float); missing historical indicators are represented as {@code null}.
 */
public record RadarAssetSnapshotView(
    // Identity & liquidity
    String symbol,
    String name,
    boolean isStablecoin,
    int marketCapRank,
    BigDecimal currentPriceUsd,
    BigDecimal marketCapUsd,
    BigDecimal volume24hUsd,
    int priceDecimalPlaces,
    RadarFreshnessStatus freshnessStatus,
    Instant asOf,

    // BTC x ALT, intraday changes & performance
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

    // Multi-horizon trends
    String trend1h,
    String trend1hTransition,
    String trendShortTerm,
    String trendMediumTerm,
    String trendLongTerm,
    String trendShortTransition,
    String trendMediumTransition,
    String trendLongTransition,

    // Oscillators (RSI & Stochastic)
    BigDecimal rsi1h,
    BigDecimal rsiMa1h,
    BigDecimal rsi4h,
    BigDecimal rsiMa4h,
    BigDecimal rsi1d,
    BigDecimal rsiMa1d,
    BigDecimal rsi1w,
    BigDecimal rsiMa1w,
    String rsi1hZone,
    String rsi4hZone,
    String rsi1dZone,
    String rsi1wZone,
    BigDecimal stochFastValue,
    String stochFastStatus,
    BigDecimal stochSlowValue,
    String stochSlowStatus,

    // Supertrend
    String supertrend1hDir,
    BigDecimal supertrend1hFlipPriceUsd,
    String supertrend4hDir,
    BigDecimal supertrend4hFlipPriceUsd,
    String supertrend1dDir,
    BigDecimal supertrend1dFlipPriceUsd,
    String supertrend1wDir,
    BigDecimal supertrend1wFlipPriceUsd,

    // Attention volume, MACD & Bollinger
    BigDecimal dailySignedChangePct,
    BigDecimal avg10dAbsChangePct,
    BigDecimal attentionVolumeRatio,
    boolean attentionVolumeTriggered,
    String attentionVolumeDirection,
    BigDecimal macdLine,
    BigDecimal macdSignalLine,
    String macdStatus,
    BigDecimal bbUpperPriceUsd,
    BigDecimal bbMiddlePriceUsd,
    BigDecimal bbLowerPriceUsd,
    String bbUpperPosition,
    String bbLowerPosition,

    // SMA/EMA alignment & Classic Daily Pivot Points
    String sma9Vs12,
    String sma9Vs26,
    String sma9Vs50,
    String sma9Vs100,
    String ema9Vs12,
    String ema9Vs26,
    String ema9Vs50,
    String ema9Vs100,
    String ema12Vs501h,
    String ema12Vs504h,
    String ema12Vs501d,
    BigDecimal pivotPointUsd,
    BigDecimal support1Usd,
    BigDecimal support2Usd,
    BigDecimal support3Usd,
    BigDecimal resistance1Usd,
    BigDecimal resistance2Usd,
    BigDecimal resistance3Usd
) {}
