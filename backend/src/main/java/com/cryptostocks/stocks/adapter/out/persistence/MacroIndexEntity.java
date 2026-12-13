package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.MacroIndexCode;
import com.cryptostocks.stocks.domain.model.StocksEnums.MarketSessionState;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "st_macro_index")
public class MacroIndexEntity {

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "index_code", nullable = false, length = 16)
    private MacroIndexCode indexCode;

    @Column(name = "display_name", nullable = false, length = 64)
    private String displayName;

    @Column(name = "current_value", nullable = false, precision = 20, scale = 8)
    private BigDecimal currentValue;

    @Column(name = "daily_change_pct", nullable = false, precision = 10, scale = 4)
    private BigDecimal dailyChangePct;

    @Column(name = "unit_currency", nullable = false, length = 8)
    private String unitCurrency;

    @Enumerated(EnumType.STRING)
    @Column(name = "market_status", nullable = false, length = 16)
    private MarketSessionState marketStatus;

    @Column(name = "reference_as_of", nullable = false)
    private Instant referenceAsOf;

    @Column(name = "source_name", nullable = false, length = 32)
    private String sourceName;

    protected MacroIndexEntity() {
    }

    public MacroIndexEntity(
        MacroIndexCode indexCode,
        String displayName,
        BigDecimal currentValue,
        BigDecimal dailyChangePct,
        String unitCurrency,
        MarketSessionState marketStatus,
        Instant referenceAsOf,
        String sourceName
    ) {
        this.indexCode = indexCode;
        this.displayName = displayName;
        this.currentValue = currentValue;
        this.dailyChangePct = dailyChangePct;
        this.unitCurrency = unitCurrency;
        this.marketStatus = marketStatus;
        this.referenceAsOf = referenceAsOf;
        this.sourceName = sourceName;
    }

    public MacroIndexCode getIndexCode() { return indexCode; }
    public String getDisplayName() { return displayName; }
    public BigDecimal getCurrentValue() { return currentValue; }
    public BigDecimal getDailyChangePct() { return dailyChangePct; }
    public String getUnitCurrency() { return unitCurrency; }
    public MarketSessionState getMarketStatus() { return marketStatus; }
    public Instant getReferenceAsOf() { return referenceAsOf; }
    public String getSourceName() { return sourceName; }
}
