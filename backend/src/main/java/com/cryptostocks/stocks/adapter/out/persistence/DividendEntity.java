package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.DividendFrequency;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "st_dividend")
public class DividendEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "ticker", nullable = false, length = 16)
    private String ticker;

    @Column(name = "ex_dividend_date", nullable = false)
    private LocalDate exDividendDate;

    @Column(name = "record_date")
    private LocalDate recordDate;

    @Column(name = "payment_date")
    private LocalDate paymentDate;

    @Column(name = "declaration_date")
    private LocalDate declarationDate;

    @Column(name = "amount_per_share_usd", nullable = false, precision = 20, scale = 8)
    private BigDecimal amountPerShareUsd;

    @Column(name = "annualized_yield_pct", precision = 10, scale = 4)
    private BigDecimal annualizedYieldPct;

    @Enumerated(EnumType.STRING)
    @Column(name = "frequency", nullable = false, length = 16)
    private DividendFrequency frequency;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected DividendEntity() {
    }

    public DividendEntity(
        UUID id,
        String ticker,
        LocalDate exDividendDate,
        LocalDate recordDate,
        LocalDate paymentDate,
        LocalDate declarationDate,
        BigDecimal amountPerShareUsd,
        BigDecimal annualizedYieldPct,
        DividendFrequency frequency,
        Instant updatedAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.ticker = ticker;
        this.exDividendDate = exDividendDate;
        this.recordDate = recordDate;
        this.paymentDate = paymentDate;
        this.declarationDate = declarationDate;
        this.amountPerShareUsd = amountPerShareUsd;
        this.annualizedYieldPct = annualizedYieldPct;
        this.frequency = frequency;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public String getTicker() { return ticker; }
    public LocalDate getExDividendDate() { return exDividendDate; }
    public LocalDate getRecordDate() { return recordDate; }
    public LocalDate getPaymentDate() { return paymentDate; }
    public LocalDate getDeclarationDate() { return declarationDate; }
    public BigDecimal getAmountPerShareUsd() { return amountPerShareUsd; }
    public BigDecimal getAnnualizedYieldPct() { return annualizedYieldPct; }
    public DividendFrequency getFrequency() { return frequency; }
    public Instant getUpdatedAt() { return updatedAt; }
}
