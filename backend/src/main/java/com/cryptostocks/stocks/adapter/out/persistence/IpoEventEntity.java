package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.IpoStatus;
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
@Table(name = "st_ipo_event")
public class IpoEventEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "ticker", nullable = false, length = 16)
    private String ticker;

    @Column(name = "company_name", nullable = false, length = 180)
    private String companyName;

    @Column(name = "exchange", nullable = false, length = 16)
    private String exchange;

    @Column(name = "expected_date", nullable = false)
    private LocalDate expectedDate;

    @Column(name = "price_range_display", length = 48)
    private String priceRangeDisplay;

    @Column(name = "offer_amount_usd", precision = 28, scale = 8)
    private BigDecimal offerAmountUsd;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private IpoStatus status;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected IpoEventEntity() {
    }

    public IpoEventEntity(
        UUID id,
        String ticker,
        String companyName,
        String exchange,
        LocalDate expectedDate,
        String priceRangeDisplay,
        BigDecimal offerAmountUsd,
        IpoStatus status,
        Instant updatedAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.ticker = ticker;
        this.companyName = companyName;
        this.exchange = exchange;
        this.expectedDate = expectedDate;
        this.priceRangeDisplay = priceRangeDisplay;
        this.offerAmountUsd = offerAmountUsd;
        this.status = status;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public String getTicker() { return ticker; }
    public String getCompanyName() { return companyName; }
    public String getExchange() { return exchange; }
    public LocalDate getExpectedDate() { return expectedDate; }
    public String getPriceRangeDisplay() { return priceRangeDisplay; }
    public BigDecimal getOfferAmountUsd() { return offerAmountUsd; }
    public IpoStatus getStatus() { return status; }
    public Instant getUpdatedAt() { return updatedAt; }
}
