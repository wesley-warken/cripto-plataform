package com.cryptostocks.radar.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "rd_indicator_history")
public class RdIndicatorHistoryEntity {

    @EmbeddedId
    private IndicatorHistoryId id;

    @Column(name = "cycle_id", nullable = false)
    private UUID cycleId;

    @Column(name = "current_price_usd", precision = 20, scale = 8, nullable = false)
    private BigDecimal currentPriceUsd;

    @Column(name = "trend_1h", length = 16)
    private String trend1h;

    @Column(name = "trend_short_term", length = 16)
    private String trendShortTerm;

    @Column(name = "trend_medium_term", length = 16)
    private String trendMediumTerm;

    @Column(name = "trend_long_term", length = 16)
    private String trendLongTerm;

    @Column(name = "supertrend_1h_dir", length = 8)
    private String supertrend1hDir;

    @Column(name = "supertrend_4h_dir", length = 8)
    private String supertrend4hDir;

    @Column(name = "supertrend_1d_dir", length = 8)
    private String supertrend1dDir;

    @Column(name = "supertrend_1w_dir", length = 8)
    private String supertrend1wDir;

    @Column(name = "macd_status", length = 12)
    private String macdStatus;

    @Column(name = "rsi_4h", precision = 8, scale = 4)
    private BigDecimal rsi4h;

    @Column(name = "rsi_1d", precision = 8, scale = 4)
    private BigDecimal rsi1d;

    public RdIndicatorHistoryEntity() {}

    public IndicatorHistoryId getId() { return id; }
    public void setId(IndicatorHistoryId id) { this.id = id; }
    public UUID getCycleId() { return cycleId; }
    public void setCycleId(UUID cycleId) { this.cycleId = cycleId; }
    public BigDecimal getCurrentPriceUsd() { return currentPriceUsd; }
    public void setCurrentPriceUsd(BigDecimal currentPriceUsd) { this.currentPriceUsd = currentPriceUsd; }
    public String getTrend1h() { return trend1h; }
    public void setTrend1h(String trend1h) { this.trend1h = trend1h; }
    public String getTrendShortTerm() { return trendShortTerm; }
    public void setTrendShortTerm(String trendShortTerm) { this.trendShortTerm = trendShortTerm; }
    public String getTrendMediumTerm() { return trendMediumTerm; }
    public void setTrendMediumTerm(String trendMediumTerm) { this.trendMediumTerm = trendMediumTerm; }
    public String getTrendLongTerm() { return trendLongTerm; }
    public void setTrendLongTerm(String trendLongTerm) { this.trendLongTerm = trendLongTerm; }
    public String getSupertrend1hDir() { return supertrend1hDir; }
    public void setSupertrend1hDir(String supertrend1hDir) { this.supertrend1hDir = supertrend1hDir; }
    public String getSupertrend4hDir() { return supertrend4hDir; }
    public void setSupertrend4hDir(String supertrend4hDir) { this.supertrend4hDir = supertrend4hDir; }
    public String getSupertrend1dDir() { return supertrend1dDir; }
    public void setSupertrend1dDir(String supertrend1dDir) { this.supertrend1dDir = supertrend1dDir; }
    public String getSupertrend1wDir() { return supertrend1wDir; }
    public void setSupertrend1wDir(String supertrend1wDir) { this.supertrend1wDir = supertrend1wDir; }
    public String getMacdStatus() { return macdStatus; }
    public void setMacdStatus(String macdStatus) { this.macdStatus = macdStatus; }
    public BigDecimal getRsi4h() { return rsi4h; }
    public void setRsi4h(BigDecimal rsi4h) { this.rsi4h = rsi4h; }
    public BigDecimal getRsi1d() { return rsi1d; }
    public void setRsi1d(BigDecimal rsi1d) { this.rsi1d = rsi1d; }

    @Embeddable
    public static class IndicatorHistoryId implements Serializable {
        @Column(name = "symbol", length = 20, nullable = false)
        private String symbol;

        @Column(name = "recorded_at", nullable = false)
        private Instant recordedAt;

        public IndicatorHistoryId() {}

        public IndicatorHistoryId(String symbol, Instant recordedAt) {
            this.symbol = symbol;
            this.recordedAt = recordedAt;
        }

        public String getSymbol() { return symbol; }
        public void setSymbol(String symbol) { this.symbol = symbol; }
        public Instant getRecordedAt() { return recordedAt; }
        public void setRecordedAt(Instant recordedAt) { this.recordedAt = recordedAt; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof IndicatorHistoryId that)) return false;
            return Objects.equals(symbol, that.symbol)
                && Objects.equals(recordedAt, that.recordedAt);
        }

        @Override
        public int hashCode() {
            return Objects.hash(symbol, recordedAt);
        }
    }
}
