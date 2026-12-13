package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.SectorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "st_stock_instrument")
public class StockInstrumentEntity {

    @Id
    @Column(name = "ticker", nullable = false, length = 16)
    private String ticker;

    @Column(name = "company_name", nullable = false, length = 180)
    private String companyName;

    @Column(name = "cik", length = 10)
    private String cik;

    @Column(name = "exchange", nullable = false, length = 16)
    private String exchange;

    @Enumerated(EnumType.STRING)
    @Column(name = "sector_code", nullable = false, length = 32)
    private SectorCode sectorCode;

    @Column(name = "sector_name_pt", nullable = false, length = 80)
    private String sectorNamePt;

    @Column(name = "industry_name", length = 120)
    private String industryName;

    @Column(name = "ipo_date")
    private LocalDate ipoDate;

    @Column(name = "is_top_200", nullable = false)
    private boolean top200;

    @Column(name = "market_cap_rank")
    private Integer marketCapRank;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "last_on_demand_requested_at")
    private Instant lastOnDemandRequestedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected StockInstrumentEntity() {
    }

    public StockInstrumentEntity(
        String ticker,
        String companyName,
        String cik,
        String exchange,
        SectorCode sectorCode,
        String sectorNamePt,
        String industryName,
        LocalDate ipoDate,
        boolean top200,
        Integer marketCapRank,
        boolean active,
        Instant lastOnDemandRequestedAt,
        Instant createdAt,
        Instant updatedAt
    ) {
        this.ticker = ticker;
        this.companyName = companyName;
        this.cik = cik;
        this.exchange = exchange;
        this.sectorCode = sectorCode;
        this.sectorNamePt = sectorNamePt;
        this.industryName = industryName;
        this.ipoDate = ipoDate;
        this.top200 = top200;
        this.marketCapRank = marketCapRank;
        this.active = active;
        this.lastOnDemandRequestedAt = lastOnDemandRequestedAt;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public String getTicker() { return ticker; }
    public String getCompanyName() { return companyName; }
    public String getCik() { return cik; }
    public String getExchange() { return exchange; }
    public SectorCode getSectorCode() { return sectorCode; }
    public String getSectorNamePt() { return sectorNamePt; }
    public String getIndustryName() { return industryName; }
    public LocalDate getIpoDate() { return ipoDate; }
    public boolean isTop200() { return top200; }
    public Integer getMarketCapRank() { return marketCapRank; }
    public boolean isActive() { return active; }
    public Instant getLastOnDemandRequestedAt() { return lastOnDemandRequestedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setLastOnDemandRequestedAt(Instant ts) { this.lastOnDemandRequestedAt = ts; }
    public void setUpdatedAt(Instant ts) { this.updatedAt = ts; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }
    public void setMarketCapRank(Integer rank) { this.marketCapRank = rank; }
    public void setTop200(boolean top200) { this.top200 = top200; }
}
