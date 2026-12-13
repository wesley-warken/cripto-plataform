package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.EtfCategory;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "st_etf")
public class EtfEntity {

    @Id
    @Column(name = "ticker", nullable = false, length = 16)
    private String ticker;

    @Column(name = "name", nullable = false, length = 180)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 24)
    private EtfCategory category;

    @Column(name = "theme_label_pt", nullable = false, length = 80)
    private String themeLabelPt;

    @Column(name = "price_usd", nullable = false, precision = 20, scale = 8)
    private BigDecimal priceUsd;

    @Column(name = "daily_change_pct", nullable = false, precision = 10, scale = 4)
    private BigDecimal dailyChangePct;

    @Column(name = "aum_usd", precision = 28, scale = 8)
    private BigDecimal aumUsd;

    @Column(name = "expense_ratio_pct", precision = 10, scale = 4)
    private BigDecimal expenseRatioPct;

    @Column(name = "dividend_yield_pct", precision = 10, scale = 4)
    private BigDecimal dividendYieldPct;

    @Column(name = "constituents_count", nullable = false)
    private int constituentsCount;

    @Column(name = "quote_as_of", nullable = false)
    private Instant quoteAsOf;

    @Column(name = "constituents_as_of")
    private Instant constituentsAsOf;

    protected EtfEntity() {
    }

    public EtfEntity(
        String ticker,
        String name,
        EtfCategory category,
        String themeLabelPt,
        BigDecimal priceUsd,
        BigDecimal dailyChangePct,
        BigDecimal aumUsd,
        BigDecimal expenseRatioPct,
        BigDecimal dividendYieldPct,
        int constituentsCount,
        Instant quoteAsOf,
        Instant constituentsAsOf
    ) {
        this.ticker = ticker;
        this.name = name;
        this.category = category;
        this.themeLabelPt = themeLabelPt;
        this.priceUsd = priceUsd;
        this.dailyChangePct = dailyChangePct;
        this.aumUsd = aumUsd;
        this.expenseRatioPct = expenseRatioPct;
        this.dividendYieldPct = dividendYieldPct;
        this.constituentsCount = constituentsCount;
        this.quoteAsOf = quoteAsOf;
        this.constituentsAsOf = constituentsAsOf;
    }

    public String getTicker() { return ticker; }
    public String getName() { return name; }
    public EtfCategory getCategory() { return category; }
    public String getThemeLabelPt() { return themeLabelPt; }
    public BigDecimal getPriceUsd() { return priceUsd; }
    public BigDecimal getDailyChangePct() { return dailyChangePct; }
    public BigDecimal getAumUsd() { return aumUsd; }
    public BigDecimal getExpenseRatioPct() { return expenseRatioPct; }
    public BigDecimal getDividendYieldPct() { return dividendYieldPct; }
    public int getConstituentsCount() { return constituentsCount; }
    public Instant getQuoteAsOf() { return quoteAsOf; }
    public Instant getConstituentsAsOf() { return constituentsAsOf; }
}
