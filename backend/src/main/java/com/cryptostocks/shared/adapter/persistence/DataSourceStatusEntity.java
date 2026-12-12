package com.cryptostocks.shared.adapter.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "sh_data_source_status")
public class DataSourceStatusEntity {

    @Id
    @Column(name = "source_key", nullable = false, length = 48)
    private String sourceKey;

    @Column(name = "domain_owner", nullable = false, length = 32)
    private String domainOwner;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "last_success_at")
    private Instant lastSuccessAt;

    @Column(name = "last_attempt_at")
    private Instant lastAttemptAt;

    @Column(name = "next_retry_at")
    private Instant nextRetryAt;

    @Column(name = "consecutive_failures", nullable = false)
    private int consecutiveFailures;

    @Column(name = "detail_message", length = 400)
    private String detailMessage;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected DataSourceStatusEntity() {
    }

    public DataSourceStatusEntity(
        String sourceKey,
        String domainOwner,
        String status,
        Instant lastSuccessAt,
        Instant lastAttemptAt,
        Instant nextRetryAt,
        int consecutiveFailures,
        String detailMessage,
        Instant updatedAt
    ) {
        this.sourceKey = sourceKey;
        this.domainOwner = domainOwner;
        this.status = status;
        this.lastSuccessAt = lastSuccessAt;
        this.lastAttemptAt = lastAttemptAt;
        this.nextRetryAt = nextRetryAt;
        this.consecutiveFailures = consecutiveFailures;
        this.detailMessage = detailMessage;
        this.updatedAt = updatedAt;
    }

    public String getSourceKey() { return sourceKey; }
    public String getDomainOwner() { return domainOwner; }
    public String getStatus() { return status; }
    public Instant getLastSuccessAt() { return lastSuccessAt; }
    public Instant getLastAttemptAt() { return lastAttemptAt; }
    public Instant getNextRetryAt() { return nextRetryAt; }
    public int getConsecutiveFailures() { return consecutiveFailures; }
    public String getDetailMessage() { return detailMessage; }
    public Instant getUpdatedAt() { return updatedAt; }
}
