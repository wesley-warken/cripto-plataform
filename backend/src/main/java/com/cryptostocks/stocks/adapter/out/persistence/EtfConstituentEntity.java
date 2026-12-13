package com.cryptostocks.stocks.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "st_etf_constituent")
public class EtfConstituentEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "etf_ticker", nullable = false, length = 16)
    private String etfTicker;

    @Column(name = "constituent_ticker", nullable = false, length = 16)
    private String constituentTicker;

    @Column(name = "constituent_name", nullable = false, length = 180)
    private String constituentName;

    @Column(name = "weight_pct", nullable = false, precision = 10, scale = 4)
    private BigDecimal weightPct;

    @Column(name = "shares_held", precision = 20, scale = 8)
    private BigDecimal sharesHeld;

    @Column(name = "as_of_date", nullable = false)
    private LocalDate asOfDate;

    protected EtfConstituentEntity() {
    }

    public EtfConstituentEntity(
        UUID id,
        String etfTicker,
        String constituentTicker,
        String constituentName,
        BigDecimal weightPct,
        BigDecimal sharesHeld,
        LocalDate asOfDate
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.etfTicker = etfTicker;
        this.constituentTicker = constituentTicker;
        this.constituentName = constituentName;
        this.weightPct = weightPct;
        this.sharesHeld = sharesHeld;
        this.asOfDate = asOfDate;
    }

    public UUID getId() { return id; }
    public String getEtfTicker() { return etfTicker; }
    public String getConstituentTicker() { return constituentTicker; }
    public String getConstituentName() { return constituentName; }
    public BigDecimal getWeightPct() { return weightPct; }
    public BigDecimal getSharesHeld() { return sharesHeld; }
    public LocalDate getAsOfDate() { return asOfDate; }
}
