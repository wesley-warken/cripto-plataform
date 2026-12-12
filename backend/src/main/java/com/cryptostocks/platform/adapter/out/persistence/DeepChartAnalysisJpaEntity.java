package com.cryptostocks.platform.adapter.out.persistence;

import com.cryptostocks.platform.domain.deepchart.ChartReading;
import com.cryptostocks.platform.domain.deepchart.DeepChartMarketHint;
import com.cryptostocks.platform.domain.deepchart.DeepChartStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * JPA entity mapping all 27 columns of pl_deep_chart_analysis (V073 / data-model.md).
 * Strictly zero double/float fields; JSONB arrays store exact decimal strings for BigDecimal.
 */
@Entity
@Table(name = "pl_deep_chart_analysis")
public class DeepChartAnalysisJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private UUID ownerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 36)
    private DeepChartStatus status;

    @Column(name = "sanitized_image_key", nullable = false, unique = true)
    private UUID sanitizedImageKey;

    @Column(name = "detected_original_mime", nullable = false, length = 64)
    private String detectedOriginalMime;

    @Column(name = "sanitized_mime_type", nullable = false, length = 32)
    private String sanitizedMimeType;

    @Column(name = "sanitized_size_bytes", nullable = false)
    private long sanitizedSizeBytes;

    @Column(name = "image_width", nullable = false)
    private int imageWidth;

    @Column(name = "image_height", nullable = false)
    private int imageHeight;

    @Enumerated(EnumType.STRING)
    @Column(name = "market_hint", nullable = false, length = 16)
    private DeepChartMarketHint marketHint;

    @Column(name = "detected_symbol", length = 32)
    private String detectedSymbol;

    @Column(name = "detected_timeframe", length = 24)
    private String detectedTimeframe;

    @Column(name = "price_scale_detected", nullable = false)
    private boolean priceScaleDetected;

    @Enumerated(EnumType.STRING)
    @Column(name = "predominant_trend", length = 32)
    private ChartReading.PredominantTrend predominantTrend;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "observed_patterns", nullable = false, columnDefinition = "jsonb")
    private List<ObservedPatternJson> observedPatterns = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "support_regions", nullable = false, columnDefinition = "jsonb")
    private List<PriceRegionJson> supportRegions = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "resistance_regions", nullable = false, columnDefinition = "jsonb")
    private List<PriceRegionJson> resistanceRegions = new ArrayList<>();

    @Column(name = "technical_summary", columnDefinition = "text")
    private String technicalSummary;

    @Column(name = "partial_scale_notice", length = 400)
    private String partialScaleNotice;

    @Column(name = "failure_code", length = 48)
    private String failureCode;

    @Column(name = "failure_guidance", length = 500)
    private String failureGuidance;

    @Column(name = "non_advisory_disclaimer", nullable = false, columnDefinition = "text")
    private String nonAdvisoryDisclaimer;

    @Column(name = "ai_provider_used", length = 32)
    private String aiProviderUsed;

    @Column(name = "ai_model_used", length = 80)
    private String aiModelUsed;

    @Column(name = "processing_duration_ms")
    private Integer processingDurationMs;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected DeepChartAnalysisJpaEntity() {
    }

    public DeepChartAnalysisJpaEntity(
        UUID id,
        UUID ownerId,
        DeepChartStatus status,
        UUID sanitizedImageKey,
        String detectedOriginalMime,
        String sanitizedMimeType,
        long sanitizedSizeBytes,
        int imageWidth,
        int imageHeight,
        DeepChartMarketHint marketHint,
        String detectedSymbol,
        String detectedTimeframe,
        boolean priceScaleDetected,
        ChartReading.PredominantTrend predominantTrend,
        List<ObservedPatternJson> observedPatterns,
        List<PriceRegionJson> supportRegions,
        List<PriceRegionJson> resistanceRegions,
        String technicalSummary,
        String partialScaleNotice,
        String failureCode,
        String failureGuidance,
        String nonAdvisoryDisclaimer,
        String aiProviderUsed,
        String aiModelUsed,
        Integer processingDurationMs,
        Instant createdAt,
        Instant updatedAt
    ) {
        this.id = id;
        this.ownerId = ownerId;
        this.status = status;
        this.sanitizedImageKey = sanitizedImageKey;
        this.detectedOriginalMime = detectedOriginalMime;
        this.sanitizedMimeType = sanitizedMimeType;
        this.sanitizedSizeBytes = sanitizedSizeBytes;
        this.imageWidth = imageWidth;
        this.imageHeight = imageHeight;
        this.marketHint = marketHint;
        this.detectedSymbol = detectedSymbol;
        this.detectedTimeframe = detectedTimeframe;
        this.priceScaleDetected = priceScaleDetected;
        this.predominantTrend = predominantTrend;
        this.observedPatterns = observedPatterns == null ? new ArrayList<>() : new ArrayList<>(observedPatterns);
        this.supportRegions = supportRegions == null ? new ArrayList<>() : new ArrayList<>(supportRegions);
        this.resistanceRegions = resistanceRegions == null ? new ArrayList<>() : new ArrayList<>(resistanceRegions);
        this.technicalSummary = technicalSummary;
        this.partialScaleNotice = partialScaleNotice;
        this.failureCode = failureCode;
        this.failureGuidance = failureGuidance;
        this.nonAdvisoryDisclaimer = nonAdvisoryDisclaimer;
        this.aiProviderUsed = aiProviderUsed;
        this.aiModelUsed = aiModelUsed;
        this.processingDurationMs = processingDurationMs;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public UUID getOwnerId() { return ownerId; }
    public DeepChartStatus getStatus() { return status; }
    public UUID getSanitizedImageKey() { return sanitizedImageKey; }
    public String getDetectedOriginalMime() { return detectedOriginalMime; }
    public String getSanitizedMimeType() { return sanitizedMimeType; }
    public long getSanitizedSizeBytes() { return sanitizedSizeBytes; }
    public int getImageWidth() { return imageWidth; }
    public int getImageHeight() { return imageHeight; }
    public DeepChartMarketHint getMarketHint() { return marketHint; }
    public String getDetectedSymbol() { return detectedSymbol; }
    public String getDetectedTimeframe() { return detectedTimeframe; }
    public boolean isPriceScaleDetected() { return priceScaleDetected; }
    public ChartReading.PredominantTrend getPredominantTrend() { return predominantTrend; }
    public List<ObservedPatternJson> getObservedPatterns() { return observedPatterns; }
    public List<PriceRegionJson> getSupportRegions() { return supportRegions; }
    public List<PriceRegionJson> getResistanceRegions() { return resistanceRegions; }
    public String getTechnicalSummary() { return technicalSummary; }
    public String getPartialScaleNotice() { return partialScaleNotice; }
    public String getFailureCode() { return failureCode; }
    public String getFailureGuidance() { return failureGuidance; }
    public String getNonAdvisoryDisclaimer() { return nonAdvisoryDisclaimer; }
    public String getAiProviderUsed() { return aiProviderUsed; }
    public String getAiModelUsed() { return aiModelUsed; }
    public Integer getProcessingDurationMs() { return processingDurationMs; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public record ObservedPatternJson(String name, String description, String confidenceLabel) {}

    public record PriceRegionJson(String priceLow, String priceHigh, String note) {}
}
