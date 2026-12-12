package com.cryptostocks.shared.adapter.persistence;

import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.MarketType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "sh_assets")
public class SharedAssetEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "symbol", nullable = false, length = 24)
    private String symbol;

    @Enumerated(EnumType.STRING)
    @Column(name = "market_type", nullable = false, length = 16)
    private MarketType marketType;

    @Column(name = "display_name", nullable = false, length = 160)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(name = "primary_quote_currency", nullable = false, length = 3)
    private CurrencyCode primaryQuoteCurrency;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "available_quote_currencies", nullable = false, columnDefinition = "text[]")
    private String[] availableQuoteCurrencies;

    @Column(name = "is_stablecoin", nullable = false)
    private boolean stablecoin;

    @Column(name = "market_cap_rank")
    private Integer marketCapRank;

    @Column(name = "coingecko_id", length = 120)
    private String coingeckoId;

    @Column(name = "binance_symbol", length = 32)
    private String binanceSymbol;

    @Column(name = "cik", length = 16)
    private String cik;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected SharedAssetEntity() {
    }

    public SharedAssetEntity(
        String symbol,
        MarketType marketType,
        String displayName,
        CurrencyCode primaryQuoteCurrency,
        String[] availableQuoteCurrencies,
        boolean stablecoin,
        Integer marketCapRank,
        String coingeckoId,
        String binanceSymbol,
        String cik,
        boolean active,
        Instant now
    ) {
        this.symbol = symbol;
        this.marketType = marketType;
        this.displayName = displayName;
        this.primaryQuoteCurrency = primaryQuoteCurrency;
        this.availableQuoteCurrencies = availableQuoteCurrencies;
        this.stablecoin = stablecoin;
        this.marketCapRank = marketCapRank;
        this.coingeckoId = coingeckoId;
        this.binanceSymbol = binanceSymbol;
        this.cik = cik;
        this.active = active;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public String getSymbol() { return symbol; }
    public MarketType getMarketType() { return marketType; }
    public String getDisplayName() { return displayName; }
    public CurrencyCode getPrimaryQuoteCurrency() { return primaryQuoteCurrency; }
    public String[] getAvailableQuoteCurrencies() { return availableQuoteCurrencies; }
    public boolean isStablecoin() { return stablecoin; }
    public Integer getMarketCapRank() { return marketCapRank; }
    public String getCoingeckoId() { return coingeckoId; }
    public String getBinanceSymbol() { return binanceSymbol; }
    public String getCik() { return cik; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
