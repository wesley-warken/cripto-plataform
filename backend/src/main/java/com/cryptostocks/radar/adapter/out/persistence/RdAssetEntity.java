package com.cryptostocks.radar.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "rd_asset")
public class RdAssetEntity {

    @Id
    @Column(name = "symbol", length = 20, nullable = false)
    private String symbol;

    @Column(name = "name", length = 120, nullable = false)
    private String name;

    @Column(name = "coingecko_id", length = 100, unique = true)
    private String coingeckoId;

    @Column(name = "binance_symbol", length = 24)
    private String binanceSymbol;

    @Column(name = "is_stablecoin", nullable = false)
    private boolean stablecoin;

    @Column(name = "market_cap_rank", nullable = false)
    private int marketCapRank;

    @Column(name = "market_cap_usd", precision = 28, scale = 8, nullable = false)
    private BigDecimal marketCapUsd;

    @Column(name = "current_price_usd", precision = 20, scale = 8, nullable = false)
    private BigDecimal currentPriceUsd;

    @Column(name = "volume_24h_usd", precision = 28, scale = 8, nullable = false)
    private BigDecimal volume24hUsd;

    @Column(name = "price_change_pct_24h", precision = 12, scale = 4)
    private BigDecimal priceChangePct24h;

    @Column(name = "price_decimal_places", nullable = false)
    private short priceDecimalPlaces;

    @Column(name = "in_top_250", nullable = false)
    private boolean inTop250;

    @Column(name = "quote_source", length = 20, nullable = false)
    private String quoteSource;

    @Column(name = "quote_as_of", nullable = false)
    private Instant quoteAsOf;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public RdAssetEntity() {}

    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCoingeckoId() { return coingeckoId; }
    public void setCoingeckoId(String coingeckoId) { this.coingeckoId = coingeckoId; }
    public String getBinanceSymbol() { return binanceSymbol; }
    public void setBinanceSymbol(String binanceSymbol) { this.binanceSymbol = binanceSymbol; }
    public boolean isStablecoin() { return stablecoin; }
    public void setStablecoin(boolean stablecoin) { this.stablecoin = stablecoin; }
    public int getMarketCapRank() { return marketCapRank; }
    public void setMarketCapRank(int marketCapRank) { this.marketCapRank = marketCapRank; }
    public BigDecimal getMarketCapUsd() { return marketCapUsd; }
    public void setMarketCapUsd(BigDecimal marketCapUsd) { this.marketCapUsd = marketCapUsd; }
    public BigDecimal getCurrentPriceUsd() { return currentPriceUsd; }
    public void setCurrentPriceUsd(BigDecimal currentPriceUsd) { this.currentPriceUsd = currentPriceUsd; }
    public BigDecimal getVolume24hUsd() { return volume24hUsd; }
    public void setVolume24hUsd(BigDecimal volume24hUsd) { this.volume24hUsd = volume24hUsd; }
    public BigDecimal getPriceChangePct24h() { return priceChangePct24h; }
    public void setPriceChangePct24h(BigDecimal priceChangePct24h) { this.priceChangePct24h = priceChangePct24h; }
    public short getPriceDecimalPlaces() { return priceDecimalPlaces; }
    public void setPriceDecimalPlaces(short priceDecimalPlaces) { this.priceDecimalPlaces = priceDecimalPlaces; }
    public boolean isInTop250() { return inTop250; }
    public void setInTop250(boolean inTop250) { this.inTop250 = inTop250; }
    public String getQuoteSource() { return quoteSource; }
    public void setQuoteSource(String quoteSource) { this.quoteSource = quoteSource; }
    public Instant getQuoteAsOf() { return quoteAsOf; }
    public void setQuoteAsOf(Instant quoteAsOf) { this.quoteAsOf = quoteAsOf; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
