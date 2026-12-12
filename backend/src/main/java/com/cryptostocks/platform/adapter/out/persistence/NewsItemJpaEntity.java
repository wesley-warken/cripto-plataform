package com.cryptostocks.platform.adapter.out.persistence;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "pl_news_item")
public class NewsItemJpaEntity implements Persistable<UUID> {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "canonical_url", nullable = false, length = 1000)
    private String canonicalUrl;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "url_hash", nullable = false, unique = true, length = 64, columnDefinition = "char(64)")
    private String urlHash;

    @Column(name = "title", nullable = false, length = 300)
    private String title;

    @Column(name = "summary", nullable = false, length = 1500)
    private String summary;

    @Column(name = "source_name", nullable = false, length = 100)
    private String sourceName;

    @Column(name = "source_host", nullable = false, length = 255)
    private String sourceHost;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "categories", nullable = false, columnDefinition = "text[]")
    private String[] categories;

    @Column(name = "language", nullable = false, length = 10)
    private String language;

    @Column(name = "published_at", nullable = false)
    private Instant publishedAt;

    @Column(name = "fetched_at", nullable = false)
    private Instant fetchedAt;

    @OneToMany(mappedBy = "newsItem", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("id.assetSymbol ASC")
    private List<NewsAssetMentionJpaEntity> assetMentions = new ArrayList<>();

    @Transient
    private boolean newEntity = true;

    protected NewsItemJpaEntity() {
    }

    public NewsItemJpaEntity(
        UUID id,
        String canonicalUrl,
        String urlHash,
        String title,
        String summary,
        String sourceName,
        String sourceHost,
        String[] categories,
        String language,
        Instant publishedAt,
        Instant fetchedAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.canonicalUrl = canonicalUrl;
        this.urlHash = urlHash;
        this.title = title;
        this.summary = summary;
        this.sourceName = sourceName;
        this.sourceHost = sourceHost;
        this.categories = categories;
        this.language = language;
        this.publishedAt = publishedAt;
        this.fetchedAt = fetchedAt;
    }

    public void addAssetMention(NewsAssetMentionJpaEntity mention) {
        this.assetMentions.add(mention);
    }

    @PostPersist
    @PostLoad
    void markNotNew() {
        this.newEntity = false;
    }

    @Override
    public UUID getId() { return id; }

    @Override
    public boolean isNew() { return newEntity; }
    public String getCanonicalUrl() { return canonicalUrl; }
    public String getUrlHash() { return urlHash; }
    public String getTitle() { return title; }
    public String getSummary() { return summary; }
    public String getSourceName() { return sourceName; }
    public String getSourceHost() { return sourceHost; }
    public String[] getCategories() { return categories; }
    public String getLanguage() { return language; }
    public Instant getPublishedAt() { return publishedAt; }
    public Instant getFetchedAt() { return fetchedAt; }
    public List<NewsAssetMentionJpaEntity> getAssetMentions() { return assetMentions; }
}
