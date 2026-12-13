package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.LiquidityTier;
import com.cryptostocks.stocks.domain.model.StocksEnums.MarketSessionState;
import com.cryptostocks.stocks.domain.model.StocksEnums.PriceDirection;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "st_stock_quote_snapshot")
public class StockQuoteSnapshotEntity {

    @Id
    @Column(name = "ticker", nullable = false, length = 16)
    private String ticker;

    @Column(name = "price_usd", nullable = false, precision = 20, scale = 8)
    private BigDecimal priceUsd;

    @Column(name = "previous_close_usd", nullable = false, precision = 20, scale = 8)
    private BigDecimal previousCloseUsd;

    @Column(name = "daily_change_pct", nullable = false, precision = 10, scale = 4)
    private BigDecimal dailyChangePct;

    @Enumerated(EnumType.STRING)
    @Column(name = "price_direction", nullable = false, length = 8)
    private PriceDirection priceDirection;

    @Column(name = "daily_volume", nullable = false, precision = 28, scale = 8)
    private BigDecimal dailyVolume;

    @Column(name = "avg_volume_30d", precision = 28, scale = 8)
    private BigDecimal avgVolume30d;

    @Column(name = "dollar_volume_usd", nullable = false, precision = 28, scale = 8)
    private BigDecimal dollarVolumeUsd;

    @Column(name = "market_cap_usd", precision = 28, scale = 8)
    private BigDecimal marketCapUsd;

    @Enumerated(EnumType.STRING)
    @Column(name = "liquidity_tier", nullable = false, length = 16)
    private LiquidityTier liquidityTier;

    @Column(name = "low_liquidity_warning", nullable = false)
    private boolean lowLiquidityWarning;

    @Column(name = "change_1h_pct", precision = 10, scale = 4)
    private BigDecimal change1hPct;

    @Column(name = "change_1w_pct", precision = 10, scale = 4)
    private BigDecimal change1wPct;

    @Column(name = "change_1m_pct", precision = 10, scale = 4)
    private BigDecimal change1mPct;

    @Column(name = "change_12m_pct", precision = 10, scale = 4)
    private BigDecimal change12mPct;

    @Column(name = "pe_ratio", precision = 10, scale = 4)
    private BigDecimal peRatio;

    @Column(name = "roe_pct", precision = 10, scale = 4)
    private BigDecimal roePct;

    @Column(name = "high_52w_usd", precision = 20, scale = 8)
    private BigDecimal high52wUsd;

    @Column(name = "low_52w_usd", precision = 20, scale = 8)
    private BigDecimal low52wUsd;

    @Column(name = "oscillation_1y_pct", precision = 10, scale = 4)
    private BigDecimal oscillation1yPct;

    @Column(name = "distance_from_high_pct", precision = 10, scale = 4)
    private BigDecimal distanceFromHighPct;

    @Column(name = "rsi_14", precision = 10, scale = 4)
    private BigDecimal rsi14;

    @Column(name = "sma_20_usd", precision = 20, scale = 8)
    private BigDecimal sma20Usd;

    @Column(name = "sma_50_usd", precision = 20, scale = 8)
    private BigDecimal sma50Usd;

    @Column(name = "days_to_next_earnings")
    private Integer daysToNextEarnings;

    @Column(name = "next_earnings_date")
    private LocalDate nextEarningsDate;

    @Column(name = "short_interest_pct", precision = 10, scale = 4)
    private BigDecimal shortInterestPct;

    @Column(name = "short_ratio_days", precision = 10, scale = 4)
    private BigDecimal shortRatioDays;

    @Column(name = "dividend_yield_pct", precision = 10, scale = 4)
    private BigDecimal dividendYieldPct;

    @Enumerated(EnumType.STRING)
    @Column(name = "market_status", nullable = false, length = 16)
    private MarketSessionState marketStatus;

    @Column(name = "quote_as_of", nullable = false)
    private Instant quoteAsOf;

    @Column(name = "fundamentals_as_of")
    private Instant fundamentalsAsOf;

    @Column(name = "short_interest_as_of")
    private Instant shortInterestAsOf;

    protected StockQuoteSnapshotEntity() {
    }

    public StockQuoteSnapshotEntity(
        String ticker,
        BigDecimal priceUsd,
        BigDecimal previousCloseUsd,
        BigDecimal dailyChangePct,
        PriceDirection priceDirection,
        BigDecimal dailyVolume,
        BigDecimal avgVolume30d,
        BigDecimal dollarVolumeUsd,
        BigDecimal marketCapUsd,
        LiquidityTier liquidityTier,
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
        MarketSessionState marketStatus,
        Instant quoteAsOf,
        Instant fundamentalsAsOf,
        Instant shortInterestAsOf
    ) {
        this.ticker = ticker;
        this.priceUsd = priceUsd;
        this.previousCloseUsd = previousCloseUsd;
        this.dailyChangePct = dailyChangePct;
        this.priceDirection = priceDirection;
        this.dailyVolume = dailyVolume;
        this.avgVolume30d = avgVolume30d;
        this.dollarVolumeUsd = dollarVolumeUsd;
        this.marketCapUsd = marketCapUsd;
        this.liquidityTier = liquidityTier;
        this.lowLiquidityWarning = lowLiquidityWarning;
        this.change1hPct = change1hPct;
        this.change1wPct = change1wPct;
        this.change1mPct = change1mPct;
        this.change12mPct = change12mPct;
        this.peRatio = peRatio;
        this.roePct = roePct;
        this.high52wUsd = high52wUsd;
        this.low52wUsd = low52wUsd;
        this.oscillation1yPct = oscillation1yPct;
        this.distanceFromHighPct = distanceFromHighPct;
        this.rsi14 = rsi14;
        this.sma20Usd = sma20Usd;
        this.sma50Usd = sma50Usd;
        this.daysToNextEarnings = daysToNextEarnings;
        this.nextEarningsDate = nextEarningsDate;
        this.shortInterestPct = shortInterestPct;
        this.shortRatioDays = shortRatioDays;
        this.dividendYieldPct = dividendYieldPct;
        this.marketStatus = marketStatus;
        this.quoteAsOf = quoteAsOf;
        this.fundamentalsAsOf = fundamentalsAsOf;
        this.shortInterestAsOf = shortInterestAsOf;
    }

    public String getTicker() { return ticker; }
    public BigDecimal getPriceUsd() { return priceUsd; }
    public BigDecimal getPreviousCloseUsd() { return previousCloseUsd; }
    public BigDecimal getDailyChangePct() { return dailyChangePct; }
    public PriceDirection getPriceDirection() { return priceDirection; }
    public BigDecimal getDailyVolume() { return dailyVolume; }
    public BigDecimal getAvgVolume30d() { return avgVolume30d; }
    public BigDecimal getDollarVolumeUsd() { return dollarVolumeUsd; }
    public BigDecimal getMarketCapUsd() { return marketCapUsd; }
    public LiquidityTier getLiquidityTier() { return liquidityTier; }
    public boolean isLowLiquidityWarning() { return lowLiquidityWarning; }
    public BigDecimal getChange1hPct() { return change1hPct; }
    public BigDecimal getChange1wPct() { return change1wPct; }
    public BigDecimal getChange1mPct() { return change1mPct; }
    public BigDecimal getChange12mPct() { return change12mPct; }
    public BigDecimal getPeRatio() { return peRatio; }
    public BigDecimal getRoePct() { return roePct; }
    public BigDecimal getHigh52wUsd() { return high52wUsd; }
    public BigDecimal getLow52wUsd() { return low52wUsd; }
    public BigDecimal getOscillation1yPct() { return oscillation1yPct; }
    public BigDecimal getDistanceFromHighPct() { return distanceFromHighPct; }
    public BigDecimal getRsi14() { return rsi14; }
    public BigDecimal getSma20Usd() { return sma20Usd; }
    public BigDecimal getSma50Usd() { return sma50Usd; }
    public Integer getDaysToNextEarnings() { return daysToNextEarnings; }
    public LocalDate getNextEarningsDate() { return nextEarningsDate; }
    public BigDecimal getShortInterestPct() { return shortInterestPct; }
    public BigDecimal getShortRatioDays() { return shortRatioDays; }
    public BigDecimal getDividendYieldPct() { return dividendYieldPct; }
    public MarketSessionState getMarketStatus() { return marketStatus; }
    public Instant getQuoteAsOf() { return quoteAsOf; }
    public Instant getFundamentalsAsOf() { return fundamentalsAsOf; }
    public Instant getShortInterestAsOf() { return shortInterestAsOf; }
}
