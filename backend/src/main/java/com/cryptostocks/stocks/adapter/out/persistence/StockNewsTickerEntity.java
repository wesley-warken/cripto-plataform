package com.cryptostocks.stocks.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "st_stock_news_ticker")
public class StockNewsTickerEntity {

    @EmbeddedId
    private StockNewsTickerId id;

    protected StockNewsTickerEntity() {
    }

    public StockNewsTickerEntity(UUID newsId, String ticker) {
        this.id = new StockNewsTickerId(newsId, ticker);
    }

    public StockNewsTickerId getId() { return id; }

    @Embeddable
    public static class StockNewsTickerId implements Serializable {

        @Column(name = "news_id", nullable = false)
        private UUID newsId;

        @Column(name = "ticker", nullable = false, length = 16)
        private String ticker;

        protected StockNewsTickerId() {
        }

        public StockNewsTickerId(UUID newsId, String ticker) {
            this.newsId = newsId;
            this.ticker = ticker;
        }

        public UUID getNewsId() { return newsId; }
        public String getTicker() { return ticker; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof StockNewsTickerId that)) return false;
            return Objects.equals(newsId, that.newsId) && Objects.equals(ticker, that.ticker);
        }

        @Override
        public int hashCode() {
            return Objects.hash(newsId, ticker);
        }
    }
}
