package com.cryptostocks.platform.adapter.in.web.dto;

import com.cryptostocks.platform.domain.deepchart.ChartReading;
import com.cryptostocks.platform.domain.deepchart.DeepChartAnalysis;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record DeepChartAnalysisResponse(
    UUID id,
    String status,
    String previewImageUrl,
    String sanitizedMimeType,
    long sanitizedSizeBytes,
    int imageWidth,
    int imageHeight,
    String marketHint,
    String detectedSymbol,
    String detectedTimeframe,
    boolean priceScaleDetected,
    String predominantTrend,
    List<ObservedPatternItem> observedPatterns,
    List<PriceRegionItem> supportRegions,
    List<PriceRegionItem> resistanceRegions,
    String technicalSummary,
    String partialScaleNotice,
    boolean retryable,
    String nonAdvisoryDisclaimer,
    String aiProviderUsed,
    String aiModelUsed,
    Integer processingDurationMs,
    Instant createdAt
) {
    public static DeepChartAnalysisResponse from(DeepChartAnalysis domain) {
        ChartReading reading = domain.reading();
        return new DeepChartAnalysisResponse(
            domain.id(),
            domain.status().toApiStatus().name(),
            "/api/v1/deep-chart/analyses/" + domain.id() + "/image",
            domain.sanitizedMimeType(),
            domain.sanitizedSizeBytes(),
            domain.imageWidth(),
            domain.imageHeight(),
            domain.marketHint().name(),
            reading.detectedSymbol(),
            reading.detectedTimeframe(),
            reading.priceScaleDetected(),
            reading.predominantTrend() != null ? reading.predominantTrend().name() : null,
            reading.observedPatterns().stream().map(ObservedPatternItem::from).toList(),
            reading.supportRegions().stream().map(PriceRegionItem::from).toList(),
            reading.resistanceRegions().stream().map(PriceRegionItem::from).toList(),
            reading.technicalSummary(),
            reading.partialScaleNotice(),
            domain.isRetryable(),
            domain.nonAdvisoryDisclaimer(),
            domain.aiProviderUsed(),
            domain.aiModelUsed(),
            domain.processingDurationMs(),
            domain.createdAt()
        );
    }
}
