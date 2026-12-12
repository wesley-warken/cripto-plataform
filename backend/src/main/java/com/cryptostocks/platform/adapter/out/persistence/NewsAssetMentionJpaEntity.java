package com.cryptostocks.platform.adapter.out.persistence;

import com.cryptostocks.shared.domain.MarketType;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "pl_news_asset_mention")
public class NewsAssetMentionJpaEntity implements Persistable<NewsAssetMentionJpaEntity.NewsAssetMentionId> {

    @EmbeddedId
    private NewsAssetMentionId id;

    @MapsId("newsId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "news_id", nullable = false)
    private NewsItemJpaEntity newsItem;

    @Column(name = "display_label", nullable = false, length = 80)
    private String displayLabel;

    @Transient
    private boolean newEntity = true;

    protected NewsAssetMentionJpaEntity() {
    }

    public NewsAssetMentionJpaEntity(
        NewsItemJpaEntity newsItem,
        String assetSymbol,
        MarketType marketType,
        String displayLabel
    ) {
        this.id = new NewsAssetMentionId(newsItem.getId(), assetSymbol, marketType);
        this.newsItem = newsItem;
        this.displayLabel = displayLabel;
    }

    @PostPersist
    @PostLoad
    void markNotNew() {
        this.newEntity = false;
    }

    @Override
    public NewsAssetMentionId getId() { return id; }

    @Override
    public boolean isNew() { return newEntity; }
    public NewsItemJpaEntity getNewsItem() { return newsItem; }
    public String getAssetSymbol() { return id != null ? id.getAssetSymbol() : null; }
    public MarketType getMarketType() { return id != null ? id.getMarketType() : null; }
    public String getDisplayLabel() { return displayLabel; }

    @Embeddable
    public static class NewsAssetMentionId implements Serializable {

        @Column(name = "news_id", nullable = false)
        private UUID newsId;

        @Column(name = "asset_symbol", nullable = false, length = 24)
        private String assetSymbol;

        @Enumerated(EnumType.STRING)
        @Column(name = "market_type", nullable = false, length = 16)
        private MarketType marketType;

        protected NewsAssetMentionId() {
        }

        public NewsAssetMentionId(UUID newsId, String assetSymbol, MarketType marketType) {
            this.newsId = newsId;
            this.assetSymbol = assetSymbol;
            this.marketType = marketType;
        }

        public UUID getNewsId() { return newsId; }
        public String getAssetSymbol() { return assetSymbol; }
        public MarketType getMarketType() { return marketType; }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof NewsAssetMentionId that)) {
                return false;
            }
            return Objects.equals(newsId, that.newsId)
                && Objects.equals(assetSymbol, that.assetSymbol)
                && marketType == that.marketType;
        }

        @Override
        public int hashCode() {
            return Objects.hash(newsId, assetSymbol, marketType);
        }
    }
}
