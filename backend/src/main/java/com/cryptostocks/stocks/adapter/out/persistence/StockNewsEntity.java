package com.cryptostocks.stocks.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "st_stock_news")
public class StockNewsEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "canonical_url_hash", nullable = false, unique = true, length = 64, columnDefinition = "char(64)")
    private String canonicalUrlHash;

    @Column(name = "title", nullable = false, length = 320)
    private String title;

    @Column(name = "summary", columnDefinition = "text")
    private String summary;

    @Column(name = "source_name", nullable = false, length = 80)
    private String sourceName;

    @Column(name = "external_url", nullable = false, columnDefinition = "text")
    private String externalUrl;

    @Column(name = "published_at", nullable = false)
    private Instant publishedAt;

    @Column(name = "ingested_at", nullable = false)
    private Instant ingestedAt;

    protected StockNewsEntity() {
    }

    public StockNewsEntity(
        UUID id,
        String canonicalUrlHash,
        String title,
        String summary,
        String sourceName,
        String externalUrl,
        Instant publishedAt,
        Instant ingestedAt
    ) {
        this.id = id != null ? id : UUID.randomUUID();
        this.canonicalUrlHash = canonicalUrlHash;
        this.title = title;
        this.summary = summary;
        this.sourceName = sourceName;
        this.externalUrl = externalUrl;
        this.publishedAt = publishedAt;
        this.ingestedAt = ingestedAt;
    }

    public UUID getId() { return id; }
    public String getCanonicalUrlHash() { return canonicalUrlHash; }
    public String getTitle() { return title; }
    public String getSummary() { return summary; }
    public String getSourceName() { return sourceName; }
    public String getExternalUrl() { return externalUrl; }
    public Instant getPublishedAt() { return publishedAt; }
    public Instant getIngestedAt() { return ingestedAt; }
}
