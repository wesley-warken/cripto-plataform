package com.cryptostocks.platform.adapter.in.web.dto;

import com.cryptostocks.platform.domain.social.SocialSourceAvailabilityStatus;
import com.cryptostocks.platform.domain.social.SocialSourceStatus;
import com.cryptostocks.platform.domain.social.SocialSourceTier;
import java.time.Instant;

public record SocialSourceStatusItem(
    String sourceCode,
    String displayName,
    SocialSourceTier sourceTier,
    SocialSourceAvailabilityStatus availabilityStatus,
    boolean degraded,
    String userNoticePtBr,
    Instant lastSuccessAt,
    Instant lastAttemptAt,
    Instant nextRetryAt
) {
    public static SocialSourceStatusItem from(SocialSourceStatus status) {
        return new SocialSourceStatusItem(
            status.sourceCode(),
            status.displayName(),
            status.sourceTier(),
            status.availabilityStatus(),
            status.degraded(),
            status.userNoticePtBr(),
            status.lastSuccessAt(),
            status.lastAttemptAt(),
            status.nextRetryAt()
        );
    }
}
