package com.cryptostocks.stocks.adapter.out.persistence;

import com.cryptostocks.stocks.domain.model.StocksEnums.SectorCode;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorPeriod;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "st_sector_performance")
public class SectorPerformanceEntity {

    @EmbeddedId
    private SectorPerformanceId id;

    @Column(name = "sector_name_pt", nullable = false, length = 80)
    private String sectorNamePt;

    @Column(name = "return_pct", nullable = false, precision = 10, scale = 4)
    private BigDecimal returnPct;

    @Column(name = "monitored_stock_count", nullable = false)
    private int monitoredStockCount;

    @Column(name = "small_sample_warning", nullable = false)
    private boolean smallSampleWarning;

    @Column(name = "leader_ticker", length = 16)
    private String leaderTicker;

    @Column(name = "laggard_ticker", length = 16)
    private String laggardTicker;

    @Column(name = "calculated_as_of", nullable = false)
    private Instant calculatedAsOf;

    protected SectorPerformanceEntity() {
    }

    public SectorPerformanceEntity(
        SectorPerformanceId id,
        String sectorNamePt,
        BigDecimal returnPct,
        int monitoredStockCount,
        boolean smallSampleWarning,
        String leaderTicker,
        String laggardTicker,
        Instant calculatedAsOf
    ) {
        this.id = id;
        this.sectorNamePt = sectorNamePt;
        this.returnPct = returnPct;
        this.monitoredStockCount = monitoredStockCount;
        this.smallSampleWarning = smallSampleWarning;
        this.leaderTicker = leaderTicker;
        this.laggardTicker = laggardTicker;
        this.calculatedAsOf = calculatedAsOf;
    }

    public SectorPerformanceId getId() { return id; }
    public String getSectorNamePt() { return sectorNamePt; }
    public BigDecimal getReturnPct() { return returnPct; }
    public int getMonitoredStockCount() { return monitoredStockCount; }
    public boolean isSmallSampleWarning() { return smallSampleWarning; }
    public String getLeaderTicker() { return leaderTicker; }
    public String getLaggardTicker() { return laggardTicker; }
    public Instant getCalculatedAsOf() { return calculatedAsOf; }

    @Embeddable
    public static class SectorPerformanceId implements Serializable {

        @Enumerated(EnumType.STRING)
        @Column(name = "sector_code", nullable = false, length = 32)
        private SectorCode sectorCode;

        @Enumerated(EnumType.STRING)
        @Column(name = "period_type", nullable = false, length = 8)
        private SectorPeriod periodType;

        protected SectorPerformanceId() {
        }

        public SectorPerformanceId(SectorCode sectorCode, SectorPeriod periodType) {
            this.sectorCode = sectorCode;
            this.periodType = periodType;
        }

        public SectorCode getSectorCode() { return sectorCode; }
        public SectorPeriod getPeriodType() { return periodType; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof SectorPerformanceId that)) return false;
            return sectorCode == that.sectorCode && periodType == that.periodType;
        }

        @Override
        public int hashCode() {
            return Objects.hash(sectorCode, periodType);
        }
    }
}
