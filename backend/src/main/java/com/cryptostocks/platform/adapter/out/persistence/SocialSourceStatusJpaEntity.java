package com.cryptostocks.platform.adapter.out.persistence;

import com.cryptostocks.platform.domain.social.SocialSourceAvailabilityStatus;
import com.cryptostocks.platform.domain.social.SocialSourceTier;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "pl_social_source_status")
public class SocialSourceStatusJpaEntity {

    @Id
    @Column(name = "source_code", nullable = false, length = 32)
    private String sourceCode;

    @Column(name = "display_name", nullable = false, length = 80)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_tier", nullable = false, length = 24)
    private SocialSourceTier sourceTier;

    @Enumerated(EnumType.STRING)
    @Column(name = "availability_status", nullable = false, length = 32)
    private SocialSourceAvailabilityStatus availabilityStatus;

    @Column(name = "is_degraded", nullable = false)
    private boolean degraded;

    @Column(name = "user_notice_pt_br", length = 400)
    private String userNoticePtBr;

    @Column(name = "last_success_at")
    private Instant lastSuccessAt;

    @Column(name = "last_attempt_at")
    private Instant lastAttemptAt;

    @Column(name = "next_retry_at")
    private Instant nextRetryAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected SocialSourceStatusJpaEntity() {
    }

    public SocialSourceStatusJpaEntity(
        String sourceCode,
        String displayName,
        SocialSourceTier sourceTier,
        SocialSourceAvailabilityStatus availabilityStatus,
        boolean degraded,
        String userNoticePtBr,
        Instant lastSuccessAt,
        Instant lastAttemptAt,
        Instant nextRetryAt,
        Instant updatedAt
    ) {
        this.sourceCode = sourceCode;
        this.displayName = displayName;
        this.sourceTier = sourceTier;
        this.availabilityStatus = availabilityStatus;
        this.degraded = degraded;
        this.userNoticePtBr = userNoticePtBr;
        this.lastSuccessAt = lastSuccessAt;
        this.lastAttemptAt = lastAttemptAt;
        this.nextRetryAt = nextRetryAt;
        this.updatedAt = updatedAt;
    }

    public void updateFrom(
        String displayName,
        SocialSourceTier sourceTier,
        SocialSourceAvailabilityStatus availabilityStatus,
        boolean degraded,
        String userNoticePtBr,
        Instant lastSuccessAt,
        Instant lastAttemptAt,
        Instant nextRetryAt,
        Instant updatedAt
    ) {
        this.displayName = displayName;
        this.sourceTier = sourceTier;
        this.availabilityStatus = availabilityStatus;
        this.degraded = degraded;
        this.userNoticePtBr = userNoticePtBr;
        this.lastSuccessAt = lastSuccessAt;
        this.lastAttemptAt = lastAttemptAt;
        this.nextRetryAt = nextRetryAt;
        this.updatedAt = updatedAt;
    }

    public String getSourceCode() { return sourceCode; }
    public String getDisplayName() { return displayName; }
    public SocialSourceTier getSourceTier() { return sourceTier; }
    public SocialSourceAvailabilityStatus getAvailabilityStatus() { return availabilityStatus; }
    public boolean isDegraded() { return degraded; }
    public String getUserNoticePtBr() { return userNoticePtBr; }
    public Instant getLastSuccessAt() { return lastSuccessAt; }
    public Instant getLastAttemptAt() { return lastAttemptAt; }
    public Instant getNextRetryAt() { return nextRetryAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
