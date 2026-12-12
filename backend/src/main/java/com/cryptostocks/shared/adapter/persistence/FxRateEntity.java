package com.cryptostocks.shared.adapter.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "sh_fx_rates")
public class FxRateEntity {

    @Id
    @Column(name = "pair_code", nullable = false, length = 10)
    private String pairCode;

    @Column(name = "rate", nullable = false, precision = 20, scale = 8)
    private BigDecimal rate;

    @Column(name = "daily_change_pct", precision = 10, scale = 4)
    private BigDecimal dailyChangePct;

    @Column(name = "source_provider", nullable = false, length = 40)
    private String sourceProvider;

    @Column(name = "as_of", nullable = false)
    private Instant asOf;

    @Column(name = "stale", nullable = false)
    private boolean stale;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected FxRateEntity() {
    }

    public FxRateEntity(
        String pairCode,
        BigDecimal rate,
        BigDecimal dailyChangePct,
        String sourceProvider,
        Instant asOf,
        boolean stale,
        Instant updatedAt
    ) {
        this.pairCode = pairCode;
        this.rate = rate;
        this.dailyChangePct = dailyChangePct;
        this.sourceProvider = sourceProvider;
        this.asOf = asOf;
        this.stale = stale;
        this.updatedAt = updatedAt;
    }

    public String getPairCode() { return pairCode; }
    public BigDecimal getRate() { return rate; }
    public BigDecimal getDailyChangePct() { return dailyChangePct; }
    public String getSourceProvider() { return sourceProvider; }
    public Instant getAsOf() { return asOf; }
    public boolean isStale() { return stale; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void update(
        BigDecimal rate,
        BigDecimal dailyChangePct,
        String sourceProvider,
        Instant asOf,
        boolean stale,
        Instant updatedAt
    ) {
        this.rate = rate;
        this.dailyChangePct = dailyChangePct;
        this.sourceProvider = sourceProvider;
        this.asOf = asOf;
        this.stale = stale;
        this.updatedAt = updatedAt;
    }
}
