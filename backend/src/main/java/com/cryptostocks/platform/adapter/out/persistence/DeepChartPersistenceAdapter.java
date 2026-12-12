package com.cryptostocks.platform.adapter.out.persistence;

import com.cryptostocks.platform.adapter.out.persistence.DeepChartAnalysisJpaEntity.ObservedPatternJson;
import com.cryptostocks.platform.adapter.out.persistence.DeepChartAnalysisJpaEntity.PriceRegionJson;
import com.cryptostocks.platform.application.port.out.DeepChartRepositoryPort;
import com.cryptostocks.platform.domain.deepchart.ChartReading;
import com.cryptostocks.platform.domain.deepchart.DeepChartAnalysis;
import com.cryptostocks.shared.domain.OwnerId;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

@Repository
public class DeepChartPersistenceAdapter implements DeepChartRepositoryPort {

    private final DeepChartAnalysisJpaRepository repository;

    public DeepChartPersistenceAdapter(DeepChartAnalysisJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public DeepChartAnalysis save(DeepChartAnalysis analysis) {
        DeepChartAnalysisJpaEntity saved = repository.saveAndFlush(toEntity(analysis));
        return toDomain(saved);
    }

    @Override
    public Optional<DeepChartAnalysis> findByIdAndOwner(UUID id, OwnerId ownerId) {
        return repository.findByIdAndOwnerId(id, ownerId.value()).map(this::toDomain);
    }

    @Override
    public PageSlice<DeepChartAnalysis> findAllByOwnerOrderByCreatedAtDesc(OwnerId ownerId, int page, int size) {
        Page<DeepChartAnalysisJpaEntity> result = repository.findByOwnerIdOrderByCreatedAtDesc(
            ownerId.value(),
            PageRequest.of(page, size)
        );
        List<DeepChartAnalysis> items = result.getContent().stream()
            .map(this::toDomain)
            .toList();
        return new PageSlice<>(
            items,
            result.getNumber(),
            result.getSize(),
            result.getTotalElements(),
            result.getTotalPages()
        );
    }

    @Override
    public boolean deleteByIdAndOwner(UUID id, OwnerId ownerId) {
        long deleted = repository.deleteByIdAndOwnerId(id, ownerId.value());
        repository.flush();
        return deleted > 0;
    }

    private DeepChartAnalysisJpaEntity toEntity(DeepChartAnalysis domain) {
        ChartReading reading = domain.reading();
        List<ObservedPatternJson> patterns = reading.observedPatterns().stream()
            .map(p -> new ObservedPatternJson(p.name(), p.description(), p.confidenceLabel().name()))
            .toList();
        List<PriceRegionJson> supports = reading.supportRegions().stream()
            .map(r -> new PriceRegionJson(r.priceLow().toPlainString(), r.priceHigh().toPlainString(), r.note()))
            .toList();
        List<PriceRegionJson> resistances = reading.resistanceRegions().stream()
            .map(r -> new PriceRegionJson(r.priceLow().toPlainString(), r.priceHigh().toPlainString(), r.note()))
            .toList();

        return new DeepChartAnalysisJpaEntity(
            domain.id(),
            domain.ownerId().value(),
            domain.status(),
            domain.sanitizedImageKey(),
            domain.detectedOriginalMime(),
            domain.sanitizedMimeType(),
            domain.sanitizedSizeBytes(),
            domain.imageWidth(),
            domain.imageHeight(),
            domain.marketHint(),
            reading.detectedSymbol(),
            reading.detectedTimeframe(),
            reading.priceScaleDetected(),
            reading.predominantTrend(),
            patterns,
            supports,
            resistances,
            reading.technicalSummary(),
            reading.partialScaleNotice(),
            domain.failureCode(),
            domain.failureGuidance(),
            domain.nonAdvisoryDisclaimer(),
            domain.aiProviderUsed(),
            domain.aiModelUsed(),
            domain.processingDurationMs(),
            domain.createdAt(),
            domain.updatedAt()
        );
    }

    private DeepChartAnalysis toDomain(DeepChartAnalysisJpaEntity entity) {
        List<ChartReading.ObservedPattern> patterns = entity.getObservedPatterns() == null
            ? List.of()
            : entity.getObservedPatterns().stream()
                .filter(p -> p != null && p.name() != null && !p.name().isBlank())
                .map(p -> new ChartReading.ObservedPattern(
                    p.name(),
                    p.description(),
                    ChartReading.ConfidenceLabel.fromNullable(p.confidenceLabel())
                ))
                .toList();

        List<ChartReading.PriceRegion> supports = mapRegionsFromJson(entity.getSupportRegions());
        List<ChartReading.PriceRegion> resistances = mapRegionsFromJson(entity.getResistanceRegions());

        ChartReading reading = new ChartReading(
            entity.getDetectedSymbol(),
            entity.getDetectedTimeframe(),
            entity.isPriceScaleDetected(),
            entity.getPredominantTrend(),
            patterns,
            supports,
            resistances,
            entity.getTechnicalSummary(),
            entity.getPartialScaleNotice()
        );

        return new DeepChartAnalysis(
            entity.getId(),
            new OwnerId(entity.getOwnerId()),
            entity.getStatus(),
            entity.getSanitizedImageKey(),
            entity.getDetectedOriginalMime(),
            entity.getSanitizedMimeType(),
            entity.getSanitizedSizeBytes(),
            entity.getImageWidth(),
            entity.getImageHeight(),
            entity.getMarketHint(),
            reading,
            entity.getFailureCode(),
            entity.getFailureGuidance(),
            entity.getNonAdvisoryDisclaimer(),
            entity.getAiProviderUsed(),
            entity.getAiModelUsed(),
            entity.getProcessingDurationMs(),
            entity.getCreatedAt(),
            entity.getUpdatedAt()
        );
    }

    private List<ChartReading.PriceRegion> mapRegionsFromJson(List<PriceRegionJson> jsonList) {
        if (jsonList == null || jsonList.isEmpty()) {
            return List.of();
        }
        return jsonList.stream()
            .filter(r -> r != null && r.priceLow() != null && r.priceHigh() != null)
            .map(r -> new ChartReading.PriceRegion(
                new BigDecimal(r.priceLow()),
                new BigDecimal(r.priceHigh()),
                r.note()
            ))
            .toList();
    }
}
