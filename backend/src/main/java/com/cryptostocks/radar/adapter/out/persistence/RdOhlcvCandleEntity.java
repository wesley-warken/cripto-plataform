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

@Entity
@Table(name = "rd_ohlcv_candle")
public class RdOhlcvCandleEntity {

    @EmbeddedId
    private CandleId id;

    @Column(name = "close_time", nullable = false)
    private Instant closeTime;

    @Column(name = "open_price", precision = 20, scale = 8, nullable = false)
    private BigDecimal openPrice;

    @Column(name = "high_price", precision = 20, scale = 8, nullable = false)
    private BigDecimal highPrice;

    @Column(name = "low_price", precision = 20, scale = 8, nullable = false)
    private BigDecimal lowPrice;

    @Column(name = "close_price", precision = 20, scale = 8, nullable = false)
    private BigDecimal closePrice;

    @Column(name = "volume_base", precision = 28, scale = 8, nullable = false)
    private BigDecimal volumeBase;

    @Column(name = "volume_quote_usd", precision = 28, scale = 8, nullable = false)
    private BigDecimal volumeQuoteUsd;

    @Column(name = "is_closed", nullable = false)
    private boolean closed;

    @Column(name = "source", length = 20, nullable = false)
    private String source;

    @Column(name = "ingested_at", nullable = false)
    private Instant ingestedAt;

    public RdOhlcvCandleEntity() {}

    public CandleId getId() { return id; }
    public void setId(CandleId id) { this.id = id; }
    public Instant getCloseTime() { return closeTime; }
    public void setCloseTime(Instant closeTime) { this.closeTime = closeTime; }
    public BigDecimal getOpenPrice() { return openPrice; }
    public void setOpenPrice(BigDecimal openPrice) { this.openPrice = openPrice; }
    public BigDecimal getHighPrice() { return highPrice; }
    public void setHighPrice(BigDecimal highPrice) { this.highPrice = highPrice; }
    public BigDecimal getLowPrice() { return lowPrice; }
    public void setLowPrice(BigDecimal lowPrice) { this.lowPrice = lowPrice; }
    public BigDecimal getClosePrice() { return closePrice; }
    public void setClosePrice(BigDecimal closePrice) { this.closePrice = closePrice; }
    public BigDecimal getVolumeBase() { return volumeBase; }
    public void setVolumeBase(BigDecimal volumeBase) { this.volumeBase = volumeBase; }
    public BigDecimal getVolumeQuoteUsd() { return volumeQuoteUsd; }
    public void setVolumeQuoteUsd(BigDecimal volumeQuoteUsd) { this.volumeQuoteUsd = volumeQuoteUsd; }
    public boolean isClosed() { return closed; }
    public void setClosed(boolean closed) { this.closed = closed; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public Instant getIngestedAt() { return ingestedAt; }
    public void setIngestedAt(Instant ingestedAt) { this.ingestedAt = ingestedAt; }

    @Embeddable
    public static class CandleId implements Serializable {
        @Column(name = "symbol", length = 20, nullable = false)
        private String symbol;

        @Column(name = "timeframe", length = 4, nullable = false)
        private String timeframe;

        @Column(name = "open_time", nullable = false)
        private Instant openTime;

        public CandleId() {}

        public CandleId(String symbol, String timeframe, Instant openTime) {
            this.symbol = symbol;
            this.timeframe = timeframe;
            this.openTime = openTime;
        }

        public String getSymbol() { return symbol; }
        public void setSymbol(String symbol) { this.symbol = symbol; }
        public String getTimeframe() { return timeframe; }
        public void setTimeframe(String timeframe) { this.timeframe = timeframe; }
        public Instant getOpenTime() { return openTime; }
        public void setOpenTime(Instant openTime) { this.openTime = openTime; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof CandleId that)) return false;
            return Objects.equals(symbol, that.symbol)
                && Objects.equals(timeframe, that.timeframe)
                && Objects.equals(openTime, that.openTime);
        }

        @Override
        public int hashCode() {
            return Objects.hash(symbol, timeframe, openTime);
        }
    }
}
