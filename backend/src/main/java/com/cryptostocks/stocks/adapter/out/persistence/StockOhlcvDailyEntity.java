package com.cryptostocks.stocks.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

@Entity
@Table(name = "st_stock_ohlcv_daily")
public class StockOhlcvDailyEntity {

    @EmbeddedId
    private StockOhlcvDailyId id;

    @Column(name = "trade_date", nullable = false)
    private LocalDate tradeDate;

    @Column(name = "open_price", nullable = false, precision = 20, scale = 8)
    private BigDecimal openPrice;

    @Column(name = "high_price", nullable = false, precision = 20, scale = 8)
    private BigDecimal highPrice;

    @Column(name = "low_price", nullable = false, precision = 20, scale = 8)
    private BigDecimal lowPrice;

    @Column(name = "close_price", nullable = false, precision = 20, scale = 8)
    private BigDecimal closePrice;

    @Column(name = "adjusted_close", nullable = false, precision = 20, scale = 8)
    private BigDecimal adjustedClose;

    @Column(name = "volume", nullable = false, precision = 28, scale = 8)
    private BigDecimal volume;

    protected StockOhlcvDailyEntity() {
    }

    public StockOhlcvDailyEntity(
        StockOhlcvDailyId id,
        LocalDate tradeDate,
        BigDecimal openPrice,
        BigDecimal highPrice,
        BigDecimal lowPrice,
        BigDecimal closePrice,
        BigDecimal adjustedClose,
        BigDecimal volume
    ) {
        this.id = id;
        this.tradeDate = tradeDate;
        this.openPrice = openPrice;
        this.highPrice = highPrice;
        this.lowPrice = lowPrice;
        this.closePrice = closePrice;
        this.adjustedClose = adjustedClose;
        this.volume = volume;
    }

    public StockOhlcvDailyId getId() { return id; }
    public LocalDate getTradeDate() { return tradeDate; }
    public BigDecimal getOpenPrice() { return openPrice; }
    public BigDecimal getHighPrice() { return highPrice; }
    public BigDecimal getLowPrice() { return lowPrice; }
    public BigDecimal getClosePrice() { return closePrice; }
    public BigDecimal getAdjustedClose() { return adjustedClose; }
    public BigDecimal getVolume() { return volume; }

    @Embeddable
    public static class StockOhlcvDailyId implements Serializable {

        @Column(name = "ticker", nullable = false, length = 16)
        private String ticker;

        @Column(name = "bucket_time", nullable = false)
        private Instant bucketTime;

        protected StockOhlcvDailyId() {
        }

        public StockOhlcvDailyId(String ticker, Instant bucketTime) {
            this.ticker = ticker;
            this.bucketTime = bucketTime;
        }

        public String getTicker() { return ticker; }
        public Instant getBucketTime() { return bucketTime; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof StockOhlcvDailyId that)) return false;
            return Objects.equals(ticker, that.ticker) && Objects.equals(bucketTime, that.bucketTime);
        }

        @Override
        public int hashCode() {
            return Objects.hash(ticker, bucketTime);
        }
    }
}
