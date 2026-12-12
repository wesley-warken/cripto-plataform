package com.cryptostocks.platform.domain.deepchart;

import com.cryptostocks.shared.domain.OwnerId;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Pure domain aggregate representing a Deep Chart analysis record (pl_deep_chart_analysis).
 * Enforces all V073 invariants and mandatory non-advisory disclaimer.
 */
public record DeepChartAnalysis(
    UUID id,
    OwnerId ownerId,
    DeepChartStatus status,
    UUID sanitizedImageKey,
    String detectedOriginalMime,
    String sanitizedMimeType,
    long sanitizedSizeBytes,
    int imageWidth,
    int imageHeight,
    DeepChartMarketHint marketHint,
    ChartReading reading,
    String failureCode,
    String failureGuidance,
    String nonAdvisoryDisclaimer,
    String aiProviderUsed,
    String aiModelUsed,
    Integer processingDurationMs,
    Instant createdAt,
    Instant updatedAt
) {
    public static final long MAX_FILE_SIZE_BYTES = 10_485_760L;
    public static final int MIN_IMAGE_DIMENSION = 100;
    public static final int MAX_SANITIZED_DIMENSION = 2048;

    public DeepChartAnalysis {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(ownerId, "ownerId must not be null");
        Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(sanitizedImageKey, "sanitizedImageKey must not be null");
        Objects.requireNonNull(detectedOriginalMime, "detectedOriginalMime must not be null");
        Objects.requireNonNull(sanitizedMimeType, "sanitizedMimeType must not be null");
        if (sanitizedSizeBytes <= 0 || sanitizedSizeBytes > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException("sanitizedSizeBytes must be between 1 and 10485760");
        }
        if (imageWidth < MIN_IMAGE_DIMENSION || imageWidth > MAX_SANITIZED_DIMENSION) {
            throw new IllegalArgumentException("imageWidth must be between 100 and 2048");
        }
        if (imageHeight < MIN_IMAGE_DIMENSION || imageHeight > MAX_SANITIZED_DIMENSION) {
            throw new IllegalArgumentException("imageHeight must be between 100 and 2048");
        }
        marketHint = marketHint == null ? DeepChartMarketHint.AUTO : marketHint;
        reading = reading == null ? ChartReading.empty() : reading;
        if (nonAdvisoryDisclaimer == null || nonAdvisoryDisclaimer.isBlank()) {
            throw new IllegalArgumentException("nonAdvisoryDisclaimer must not be blank");
        }
        if (processingDurationMs != null && processingDurationMs < 0) {
            throw new IllegalArgumentException("processingDurationMs must be >= 0");
        }
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static DeepChartAnalysis startProcessing(
        UUID id,
        OwnerId ownerId,
        UUID sanitizedImageKey,
        String detectedOriginalMime,
        String sanitizedMimeType,
        long sanitizedSizeBytes,
        int imageWidth,
        int imageHeight,
        DeepChartMarketHint marketHint,
        String nonAdvisoryDisclaimer,
        Instant now
    ) {
        return new DeepChartAnalysis(
            id,
            ownerId,
            DeepChartStatus.PROCESSING,
            sanitizedImageKey,
            detectedOriginalMime,
            sanitizedMimeType,
            sanitizedSizeBytes,
            imageWidth,
            imageHeight,
            marketHint,
            ChartReading.empty(),
            null,
            null,
            nonAdvisoryDisclaimer,
            null,
            null,
            null,
            now,
            now
        );
    }

    public DeepChartAnalysis completeWithReading(
        ChartReading completedReading,
        boolean fullPriceScale,
        String providerUsed,
        String modelUsed,
        int durationMs,
        String verifiedDisclaimer,
        Instant now
    ) {
        DeepChartStatus nextStatus = fullPriceScale
            ? DeepChartStatus.COMPLETED
            : DeepChartStatus.COMPLETED_PARTIAL_NO_SCALE;
        return new DeepChartAnalysis(
            id,
            ownerId,
            nextStatus,
            sanitizedImageKey,
            detectedOriginalMime,
            sanitizedMimeType,
            sanitizedSizeBytes,
            imageWidth,
            imageHeight,
            marketHint,
            completedReading,
            null,
            null,
            verifiedDisclaimer,
            providerUsed,
            modelUsed,
            Math.max(0, durationMs),
            createdAt,
            now
        );
    }

    public DeepChartAnalysis markFailedQuota(
        String guidancePtBr,
        String providerUsed,
        int durationMs,
        Instant now
    ) {
        return new DeepChartAnalysis(
            id,
            ownerId,
            DeepChartStatus.FAILED_AI_QUOTA,
            sanitizedImageKey,
            detectedOriginalMime,
            sanitizedMimeType,
            sanitizedSizeBytes,
            imageWidth,
            imageHeight,
            marketHint,
            ChartReading.empty(),
            "AI_QUOTA_EXCEEDED",
            guidancePtBr,
            nonAdvisoryDisclaimer,
            providerUsed,
            null,
            Math.max(0, durationMs),
            createdAt,
            now
        );
    }

    public DeepChartAnalysis markFailedProvider(
        String guidancePtBr,
        String providerUsed,
        int durationMs,
        Instant now
    ) {
        return new DeepChartAnalysis(
            id,
            ownerId,
            DeepChartStatus.FAILED_PROVIDER,
            sanitizedImageKey,
            detectedOriginalMime,
            sanitizedMimeType,
            sanitizedSizeBytes,
            imageWidth,
            imageHeight,
            marketHint,
            ChartReading.empty(),
            "AI_PROVIDER_UNAVAILABLE",
            guidancePtBr,
            nonAdvisoryDisclaimer,
            providerUsed,
            null,
            Math.max(0, durationMs),
            createdAt,
            now
        );
    }

    public DeepChartAnalysis restartForRetry(Instant now) {
        if (!status.isRetryable()) {
            throw new IllegalStateException("Analysis in status " + status + " is not retryable");
        }
        return new DeepChartAnalysis(
            id,
            ownerId,
            DeepChartStatus.PROCESSING,
            sanitizedImageKey,
            detectedOriginalMime,
            sanitizedMimeType,
            sanitizedSizeBytes,
            imageWidth,
            imageHeight,
            marketHint,
            ChartReading.empty(),
            null,
            null,
            nonAdvisoryDisclaimer,
            null,
            null,
            null,
            createdAt,
            now
        );
    }

    public boolean isRetryable() {
        return status.isRetryable();
    }
}
