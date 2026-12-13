package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.InsiderTransactionType;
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
@Table(name = "st_insider_trade")
public class InsiderTradeEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "sec_accession_key", nullable = false, unique = true, length = 128)
    private String secAccessionKey;

    @Column(name = "ticker", nullable = false, length = 16)
    private String ticker;

    @Column(name = "insider_name", nullable = false, length = 160)
    private String insiderName;

    @Column(name = "executive_role", nullable = false, length = 120)
    private String executiveRole;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 8)
    private InsiderTransactionType transactionType;

    @Column(name = "shares_quantity", nullable = false, precision = 20, scale = 8)
    private BigDecimal sharesQuantity;

    @Column(name = "price_per_share_usd", precision = 20, scale = 8)
    private BigDecimal pricePerShareUsd;

    @Column(name = "total_value_usd", nullable = false, precision = 28, scale = 8)
    private BigDecimal totalValueUsd;

    @Column(name = "transaction_date", nullable = false)
    private LocalDate transactionDate;

    @Column(name = "filing_date", nullable = false)
    private LocalDate filingDate;

    @Column(name = "source_name", nullable = false, length = 24)
    private String sourceName;

    @Column(name = "ingested_at", nullable = false)
    private Instant ingestedAt;

    protected InsiderTradeEntity() {
    }

    public InsiderTradeEntity(
        UUID id,
        String secAccessionKey,
        String ticker,
        String insiderName,
        String executiveRole,
        InsiderTransactionType transactionType,
        BigDecimal sharesQuantity,
        BigDecimal pricePerShareUsd,
        BigDecimal totalValueUsd,
        LocalDate transactionDate,
        LocalDate filingDate,
        String sourceName,
        Instant ingestedAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.secAccessionKey = secAccessionKey;
        this.ticker = ticker;
        this.insiderName = insiderName;
        this.executiveRole = executiveRole;
        this.transactionType = transactionType;
        this.sharesQuantity = sharesQuantity;
        this.pricePerShareUsd = pricePerShareUsd;
        this.totalValueUsd = totalValueUsd;
        this.transactionDate = transactionDate;
        this.filingDate = filingDate;
        this.sourceName = sourceName;
        this.ingestedAt = ingestedAt;
    }

    public UUID getId() { return id; }
    public String getSecAccessionKey() { return secAccessionKey; }
    public String getTicker() { return ticker; }
    public String getInsiderName() { return insiderName; }
    public String getExecutiveRole() { return executiveRole; }
    public InsiderTransactionType getTransactionType() { return transactionType; }
    public BigDecimal getSharesQuantity() { return sharesQuantity; }
    public BigDecimal getPricePerShareUsd() { return pricePerShareUsd; }
    public BigDecimal getTotalValueUsd() { return totalValueUsd; }
    public LocalDate getTransactionDate() { return transactionDate; }
    public LocalDate getFilingDate() { return filingDate; }
    public String getSourceName() { return sourceName; }
    public Instant getIngestedAt() { return ingestedAt; }
}
