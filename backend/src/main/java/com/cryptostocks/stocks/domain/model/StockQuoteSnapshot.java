package com.cryptostocks.stocks.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

public record StockQuoteSnapshot(
    String ticker,
    BigDecimal priceUsd,
    BigDecimal previousCloseUsd,
    BigDecimal dailyChangePct,
    StocksEnums.PriceDirection priceDirection,
    BigDecimal dailyVolume,
    BigDecimal avgVolume30d,
    BigDecimal dollarVolumeUsd,
    BigDecimal marketCapUsd,
    StocksEnums.LiquidityTier liquidityTier,
    boolean lowLiquidityWarning,
    BigDecimal change1hPct,
    BigDecimal change1wPct,
    BigDecimal change1mPct,
    BigDecimal change12mPct,
    BigDecimal peRatio,
    BigDecimal roePct,
    BigDecimal high52wUsd,
    BigDecimal low52wUsd,
    BigDecimal oscillation1yPct,
    BigDecimal distanceFromHighPct,
    BigDecimal rsi14,
    BigDecimal sma20Usd,
    BigDecimal sma50Usd,
    Integer daysToNextEarnings,
    LocalDate nextEarningsDate,
    BigDecimal shortInterestPct,
    BigDecimal shortRatioDays,
    BigDecimal dividendYieldPct,
    StocksEnums.MarketSessionState marketStatus,
    Instant quoteAsOf,
    Instant fundamentalsAsOf,
    Instant shortInterestAsOf
) {
    public StockQuoteSnapshot {
        Objects.requireNonNull(ticker, "ticker must not be null");
        Objects.requireNonNull(priceUsd, "priceUsd must not be null");
        Objects.requireNonNull(previousCloseUsd, "previousCloseUsd must not be null");
        Objects.requireNonNull(dailyChangePct, "dailyChangePct must not be null");
        Objects.requireNonNull(priceDirection, "priceDirection must not be null");
        Objects.requireNonNull(dailyVolume, "dailyVolume must not be null");
        Objects.requireNonNull(dollarVolumeUsd, "dollarVolumeUsd must not be null");
        Objects.requireNonNull(liquidityTier, "liquidityTier must not be null");
        Objects.requireNonNull(marketStatus, "marketStatus must not be null");
        Objects.requireNonNull(quoteAsOf, "quoteAsOf must not be null");
    }
}
