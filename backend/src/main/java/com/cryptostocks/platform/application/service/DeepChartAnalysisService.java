package com.cryptostocks.platform.application.service;

import com.cryptostocks.platform.application.port.in.AnalyzeDeepChartUseCase;
import com.cryptostocks.platform.application.port.in.ManageDeepChartHistoryUseCase;
import com.cryptostocks.platform.application.port.out.ChartImageSanitizerPort;
import com.cryptostocks.platform.application.port.out.ChartImageSanitizerPort.SanitizedChartImage;
import com.cryptostocks.platform.application.port.out.ChartImageStoragePort;
import com.cryptostocks.platform.application.port.out.DeepChartRepositoryPort;
import com.cryptostocks.platform.application.port.out.DeepChartRepositoryPort.PageSlice;
import com.cryptostocks.platform.domain.deepchart.ChartReading;
import com.cryptostocks.platform.domain.deepchart.ChartReading.ConfidenceLabel;
import com.cryptostocks.platform.domain.deepchart.ChartReading.ObservedPattern;
import com.cryptostocks.platform.domain.deepchart.ChartReading.PredominantTrend;
import com.cryptostocks.platform.domain.deepchart.ChartReading.PriceRegion;
import com.cryptostocks.platform.domain.deepchart.DeepChartAnalysis;
import com.cryptostocks.platform.domain.deepchart.DeepChartMarketHint;
import com.cryptostocks.platform.domain.deepchart.NonAdvisoryPolicyGuard;
import com.cryptostocks.shared.domain.OwnerId;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import com.cryptostocks.shared.port.AiAnalysisPort;
import com.cryptostocks.shared.port.AiAnalysisPort.ChartVisionRequest;
import com.cryptostocks.shared.port.AiAnalysisPort.ChartVisionResult;
import com.cryptostocks.shared.port.OwnerContextPort;
import com.cryptostocks.shared.port.TextSanitizerPort;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Orchestrates the Deep Chart state machine using TWO short programmatic transactions:
 * - Stages 1-4 (validation, re-encoding, isolated UUID storage) execute outside any DB transaction.
 * - Tx1 persists PROCESSING state (RLS bound by RlsJpaTransactionManager).
 * - AiAnalysisPort.analyzeChartImage(...) executes STRICTLY OUTSIDE any transaction.
 * - Tx2 transitions to COMPLETED / COMPLETED_PARTIAL_NO_SCALE / FAILED_AI_QUOTA / FAILED_PROVIDER
 *   or deletes both record and file on REJECTED_NOT_CHART / REJECTED_UNREADABLE throwing 422.
 */
@Service
public class DeepChartAnalysisService implements AnalyzeDeepChartUseCase, ManageDeepChartHistoryUseCase {

    private static final String DEFAULT_LOCALE = "pt-BR";
    private static final int DEFAULT_PROVIDER_RETRY_AFTER_SECONDS = 30;
    private static final String DEFAULT_PARTIAL_SCALE_NOTICE =
        "Eixo numérico de preços não identificado com clareza na imagem; leitura parcial apresentada sem níveis exatos de preço.";

    private final OwnerContextPort ownerContextPort;
    private final ChartImageSanitizerPort imageSanitizerPort;
    private final ChartImageStoragePort imageStoragePort;
    private final DeepChartRepositoryPort repositoryPort;
    private final AiAnalysisPort aiAnalysisPort;
    private final TextSanitizerPort textSanitizerPort;
    private final TransactionTemplate writeTx;
    private final TransactionTemplate readTx;
    private final Clock clock;
    private final NonAdvisoryPolicyGuard nonAdvisoryGuard;

    public DeepChartAnalysisService(
        OwnerContextPort ownerContextPort,
        ChartImageSanitizerPort imageSanitizerPort,
        ChartImageStoragePort imageStoragePort,
        DeepChartRepositoryPort repositoryPort,
        AiAnalysisPort aiAnalysisPort,
        TextSanitizerPort textSanitizerPort,
        PlatformTransactionManager transactionManager,
        Clock clock
    ) {
        this.ownerContextPort = Objects.requireNonNull(ownerContextPort, "ownerContextPort must not be null");
        this.imageSanitizerPort = Objects.requireNonNull(imageSanitizerPort, "imageSanitizerPort must not be null");
        this.imageStoragePort = Objects.requireNonNull(imageStoragePort, "imageStoragePort must not be null");
        this.repositoryPort = Objects.requireNonNull(repositoryPort, "repositoryPort must not be null");
        this.aiAnalysisPort = Objects.requireNonNull(aiAnalysisPort, "aiAnalysisPort must not be null");
        this.textSanitizerPort = Objects.requireNonNull(textSanitizerPort, "textSanitizerPort must not be null");
        Objects.requireNonNull(transactionManager, "transactionManager must not be null");
        this.writeTx = new TransactionTemplate(transactionManager);
        this.readTx = new TransactionTemplate(transactionManager);
        this.readTx.setReadOnly(true);
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.nonAdvisoryGuard = new NonAdvisoryPolicyGuard();
    }

    @Override
    public DeepChartAnalysis analyze(AnalyzeChartCommand command) {
        if (command == null || command.rawBytes() == null || command.rawBytes().length == 0) {
            throw new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                400,
                "Arquivo de Imagem Ausente",
                "Envie um arquivo de imagem válido em PNG, JPEG ou WebP de até 10 MB."
            );
        }

        OwnerId ownerId = ownerContextPort.currentOwner();
        DeepChartMarketHint marketHint = command.marketHint() != null
            ? command.marketHint()
            : DeepChartMarketHint.AUTO;

        // Stages 1-3: Security validation, anti-bomb check, clean TwelveMonkeys re-encode (outside Tx)
        SanitizedChartImage sanitized = imageSanitizerPort.sanitize(
            command.rawBytes(),
            command.originalFilename(),
            command.declaredContentType()
        );

        // Stage 4: Persist sanitized image outside webroot with server-generated UUID (outside Tx)
        UUID analysisId = UUID.randomUUID();
        UUID sanitizedImageKey = UUID.randomUUID();
        imageStoragePort.store(ownerId, sanitizedImageKey, sanitized.sanitizedMimeType(), sanitized.sanitizedBytes());

        // Short Transaction 1: Persist initial PROCESSING state
        DeepChartAnalysis processing;
        try {
            Instant now = Instant.now(clock);
            DeepChartAnalysis initial = DeepChartAnalysis.startProcessing(
                analysisId,
                ownerId,
                sanitizedImageKey,
                sanitized.detectedOriginalMime(),
                sanitized.sanitizedMimeType(),
                sanitized.sanitizedSizeBytes(),
                sanitized.imageWidth(),
                sanitized.imageHeight(),
                marketHint,
                NonAdvisoryPolicyGuard.MANDATORY_DISCLAIMER_PT_BR,
                now
            );
            processing = requireNonNullTxResult(writeTx.execute(_ -> repositoryPort.save(initial)));
        } catch (RuntimeException ex) {
            imageStoragePort.delete(ownerId, sanitizedImageKey, sanitized.sanitizedMimeType());
            throw ex;
        }

        // Multimodal AI inference STRICTLY OUTSIDE any database transaction
        return invokeAiAndFinalize(processing, sanitized.sanitizedBytes());
    }

    @Override
    public DeepChartAnalysis retry(UUID analysisId) {
        Objects.requireNonNull(analysisId, "analysisId must not be null");
        OwnerId ownerId = ownerContextPort.currentOwner();

        // Short Transaction 1: Verify ownership + retryable state and transition back to PROCESSING
        DeepChartAnalysis processing = requireNonNullTxResult(writeTx.execute(_ -> {
            DeepChartAnalysis existing = repositoryPort.findByIdAndOwner(analysisId, ownerId)
                .orElseThrow(() -> resourceNotFound(analysisId));
            if (!existing.isRetryable()) {
                throw new PlatformException(
                    ErrorCode.BUSINESS_RULE_VIOLATION,
                    409,
                    "Análise Não Elegível para Nova Tentativa",
                    "Somente análises interrompidas por limite temporário de cota ou indisponibilidade da IA podem ser reexecutadas."
                );
            }
            DeepChartAnalysis restarted = existing.restartForRetry(Instant.now(clock));
            return repositoryPort.save(restarted);
        }));

        // Load preserved sanitized image outside DB transaction
        byte[] preservedBytes = imageStoragePort
            .load(ownerId, processing.sanitizedImageKey(), processing.sanitizedMimeType())
            .orElseThrow(() -> new PlatformException(
                ErrorCode.RESOURCE_NOT_FOUND,
                404,
                "Imagem Preservada Não Encontrada",
                "A imagem sanitizada associada a esta análise não está mais disponível. Envie a captura novamente."
            ));

        // Multimodal AI inference STRICTLY OUTSIDE any database transaction
        return invokeAiAndFinalize(processing, preservedBytes);
    }

    @Override
    public DeepChartHistoryPage listHistory(int page, int size) {
        if (page < 0 || size < 1 || size > 250) {
            throw new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                400,
                "Parâmetros de Paginação Inválidos",
                "Informe page >= 0 e size entre 1 e 250."
            );
        }
        OwnerId ownerId = ownerContextPort.currentOwner();
        PageSlice<DeepChartAnalysis> slice = requireNonNullTxResult(
            readTx.execute(_ -> repositoryPort.findAllByOwnerOrderByCreatedAtDesc(ownerId, page, size))
        );
        return new DeepChartHistoryPage(
            slice.items(),
            slice.page(),
            slice.size(),
            slice.totalElements(),
            slice.totalPages()
        );
    }

    @Override
    public DeepChartAnalysis getById(UUID analysisId) {
        Objects.requireNonNull(analysisId, "analysisId must not be null");
        OwnerId ownerId = ownerContextPort.currentOwner();
        return requireNonNullTxResult(
            readTx.execute(_ -> repositoryPort.findByIdAndOwner(analysisId, ownerId)
                .orElseThrow(() -> resourceNotFound(analysisId)))
        );
    }

    @Override
    public SanitizedImageContent loadSanitizedImage(UUID analysisId) {
        DeepChartAnalysis analysis = getById(analysisId);
        byte[] bytes = imageStoragePort
            .load(analysis.ownerId(), analysis.sanitizedImageKey(), analysis.sanitizedMimeType())
            .orElseThrow(() -> resourceNotFound(analysisId));
        return new SanitizedImageContent(bytes, analysis.sanitizedMimeType());
    }

    @Override
    public void delete(UUID analysisId) {
        Objects.requireNonNull(analysisId, "analysisId must not be null");
        OwnerId ownerId = ownerContextPort.currentOwner();

        DeepChartAnalysis existing = requireNonNullTxResult(writeTx.execute(_ -> {
            DeepChartAnalysis found = repositoryPort.findByIdAndOwner(analysisId, ownerId)
                .orElseThrow(() -> resourceNotFound(analysisId));
            repositoryPort.deleteByIdAndOwner(analysisId, ownerId);
            return found;
        }));

        // Synchronous physical removal of the sanitized file outside DB transaction
        imageStoragePort.delete(ownerId, existing.sanitizedImageKey(), existing.sanitizedMimeType());
    }

    private DeepChartAnalysis invokeAiAndFinalize(DeepChartAnalysis processing, byte[] sanitizedImageBytes) {
        long startNanos = System.nanoTime();
        ChartVisionResult aiResult = aiAnalysisPort.analyzeChartImage(new ChartVisionRequest(
            sanitizedImageBytes,
            processing.sanitizedMimeType(),
            processing.marketHint().name(),
            DEFAULT_LOCALE
        ));
        int durationMs = (int) Math.min(
            Integer.MAX_VALUE,
            Math.max(0L, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos))
        );

        return applyAiResultInTx2(processing, aiResult, durationMs);
    }

    private DeepChartAnalysis applyAiResultInTx2(
        DeepChartAnalysis processing,
        ChartVisionResult aiResult,
        int durationMs
    ) {
        Instant now = Instant.now(clock);

        return switch (aiResult) {
            case ChartVisionResult.Success success -> {
                ChartReading reading = buildSanitizedReading(
                    success.detectedSymbol(),
                    success.detectedTimeframe(),
                    true,
                    success.predominantTrend(),
                    success.patterns(),
                    success.supportRegions(),
                    success.resistanceRegions(),
                    success.technicalSummary(),
                    null
                );
                DeepChartAnalysis completed = processing.completeWithReading(
                    reading,
                    true,
                    normalizeProviderForDb(success.providerName()),
                    sanitizeOptional(success.modelName(), 80),
                    durationMs,
                    nonAdvisoryGuard.ensureDisclaimer(processing.nonAdvisoryDisclaimer()),
                    now
                );
                yield requireNonNullTxResult(writeTx.execute(_ -> repositoryPort.save(completed)));
            }

            case ChartVisionResult.PartialNoPriceScale partial -> {
                String notice = sanitizeOptional(partial.partialScaleNotice(), 400);
                ChartReading reading = buildSanitizedReading(
                    partial.detectedSymbol(),
                    partial.detectedTimeframe(),
                    false,
                    partial.predominantTrend(),
                    partial.patterns(),
                    List.of(),
                    List.of(),
                    partial.technicalSummary(),
                    notice != null ? notice : DEFAULT_PARTIAL_SCALE_NOTICE
                );
                DeepChartAnalysis completedPartial = processing.completeWithReading(
                    reading,
                    false,
                    normalizeProviderForDb(partial.providerName()),
                    sanitizeOptional(partial.modelName(), 80),
                    durationMs,
                    nonAdvisoryGuard.ensureDisclaimer(processing.nonAdvisoryDisclaimer()),
                    now
                );
                yield requireNonNullTxResult(writeTx.execute(_ -> repositoryPort.save(completedPartial)));
            }

            case ChartVisionResult.RejectedNotChart rejected -> {
                cleanupRejectedAnalysis(processing);
                String detail = formatRejectionDetail(
                    rejected.reasonPtBr(),
                    rejected.guidancePtBr(),
                    "A imagem enviada não apresenta um gráfico de mercado legível. "
                        + "Capture novamente a tela inteira do gráfico de velas com boa nitidez e eixo de preços visível."
                );
                throw new PlatformException(
                    ErrorCode.INVALID_IMAGE_CONTENT,
                    422,
                    "Imagem Inadequada para Leitura Gráfica",
                    detail
                );
            }

            case ChartVisionResult.RejectedUnreadable rejected -> {
                cleanupRejectedAnalysis(processing);
                String detail = formatRejectionDetail(
                    rejected.reasonPtBr(),
                    rejected.guidancePtBr(),
                    "A captura enviada está borrada, cortada ou sem legibilidade suficiente. "
                        + "Refaça a captura em tela inteira com boa nitidez."
                );
                throw new PlatformException(
                    ErrorCode.INVALID_IMAGE_CONTENT,
                    422,
                    "Imagem Inadequada para Leitura Gráfica",
                    detail
                );
            }

            case ChartVisionResult.QuotaExceeded quota -> {
                int retryAfter = Math.max(1, quota.retryAfterSeconds());
                String guidance = sanitizeOptional(quota.messagePtBr(), 500);
                if (guidance == null) {
                    guidance = "A cota gratuita de análise de imagens foi temporariamente atingida. "
                        + "Sua imagem permanece salva na pré-visualização — clique em Tentar novamente em instantes ou alterne para o provedor local Ollama.";
                }
                DeepChartAnalysis failedQuota = processing.markFailedQuota(
                    guidance,
                    normalizeProviderForDb(quota.providerName()),
                    durationMs,
                    now
                );
                writeTx.executeWithoutResult(_ -> repositoryPort.save(failedQuota));

                Map<String, Object> extensions = new LinkedHashMap<>();
                extensions.put("analysisId", processing.id().toString());
                extensions.put("retryable", true);
                extensions.put("retryAfterSeconds", retryAfter);

                throw new PlatformException(
                    ErrorCode.AI_QUOTA_EXCEEDED,
                    503,
                    "Limite Temporário da IA Gratuita Atingido",
                    guidance,
                    extensions
                );
            }

            case ChartVisionResult.ProviderUnavailable unavailable -> {
                String guidance = sanitizeOptional(unavailable.messagePtBr(), 500);
                if (guidance == null) {
                    guidance = "O provedor de análise visual por IA está temporariamente indisponível. "
                        + "Sua imagem permanece preservada na pré-visualização para nova tentativa.";
                }
                DeepChartAnalysis failedProvider = processing.markFailedProvider(
                    guidance,
                    normalizeProviderForDb(unavailable.providerName()),
                    durationMs,
                    now
                );
                writeTx.executeWithoutResult(_ -> repositoryPort.save(failedProvider));

                Map<String, Object> extensions = new LinkedHashMap<>();
                extensions.put("analysisId", processing.id().toString());
                extensions.put("retryable", true);
                extensions.put("retryAfterSeconds", DEFAULT_PROVIDER_RETRY_AFTER_SECONDS);

                throw new PlatformException(
                    ErrorCode.UPSTREAM_UNAVAILABLE,
                    503,
                    "Serviço de IA Temporariamente Indisponível",
                    guidance,
                    extensions
                );
            }
        };
    }

    private void cleanupRejectedAnalysis(DeepChartAnalysis processing) {
        writeTx.executeWithoutResult(
            _ -> repositoryPort.deleteByIdAndOwner(processing.id(), processing.ownerId())
        );
        imageStoragePort.delete(
            processing.ownerId(),
            processing.sanitizedImageKey(),
            processing.sanitizedMimeType()
        );
    }

    private ChartReading buildSanitizedReading(
        String rawSymbol,
        String rawTimeframe,
        boolean priceScaleDetected,
        String rawTrend,
        List<ChartVisionResult.ObservedPattern> rawPatterns,
        List<ChartVisionResult.PriceRegion> rawSupports,
        List<ChartVisionResult.PriceRegion> rawResistances,
        String rawSummary,
        String rawPartialNotice
    ) {
        String symbol = sanitizeOptional(rawSymbol, 32);
        String timeframe = sanitizeOptional(rawTimeframe, 24);
        PredominantTrend trend = PredominantTrend.fromNullable(rawTrend);

        List<ObservedPattern> patterns = rawPatterns == null
            ? List.of()
            : rawPatterns.stream()
                .filter(Objects::nonNull)
                .filter(p -> p.name() != null && !p.name().isBlank())
                .map(p -> new ObservedPattern(
                    textSanitizerPort.toStrictPlainText(p.name(), 120),
                    textSanitizerPort.enforceNonAdvisoryTone(p.description()),
                    ConfidenceLabel.fromNullable(p.confidenceLabel())
                ))
                .toList();

        List<PriceRegion> supports = priceScaleDetected ? mapPriceRegions(rawSupports) : List.of();
        List<PriceRegion> resistances = priceScaleDetected ? mapPriceRegions(rawResistances) : List.of();

        String summary = rawSummary == null || rawSummary.isBlank()
            ? "Leitura visual concluída com base nos elementos técnicos visíveis na captura."
            : textSanitizerPort.enforceNonAdvisoryTone(rawSummary);

        String partialNotice = rawPartialNotice == null
            ? null
            : textSanitizerPort.toStrictPlainText(rawPartialNotice, 400);

        ChartReading reading = new ChartReading(
            symbol,
            timeframe,
            priceScaleDetected,
            trend,
            patterns,
            supports,
            resistances,
            summary,
            partialNotice
        );
        return nonAdvisoryGuard.sanitizeReading(reading);
    }

    private List<PriceRegion> mapPriceRegions(List<ChartVisionResult.PriceRegion> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        return raw.stream()
            .filter(r -> r != null && r.priceLow() != null && r.priceHigh() != null
                && r.priceLow().signum() > 0 && r.priceHigh().signum() > 0)
            .map(r -> new PriceRegion(
                r.priceLow(),
                r.priceHigh(),
                textSanitizerPort.enforceNonAdvisoryTone(
                    r.note() != null ? r.note() : "Região observada no eixo de preços visível"
                )
            ))
            .toList();
    }

    private String formatRejectionDetail(String reason, String guidance, String fallback) {
        String cleanReason = sanitizeOptional(reason, 220);
        String cleanGuidance = sanitizeOptional(guidance, 260);
        if (cleanReason != null && cleanGuidance != null) {
            return cleanReason + " " + cleanGuidance;
        }
        if (cleanGuidance != null) {
            return cleanGuidance;
        }
        if (cleanReason != null) {
            return cleanReason;
        }
        return fallback;
    }

    private String sanitizeOptional(String raw, int maxLen) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String cleaned = textSanitizerPort.toStrictPlainText(raw, maxLen);
        return cleaned.isBlank() ? null : cleaned;
    }

    /**
     * Normalizes provider labels to V073 CHECK constraint values: NULL, 'GEMINI_FREE', or 'OLLAMA_LOCAL'.
     */
    private String normalizeProviderForDb(String rawProvider) {
        if (rawProvider == null || rawProvider.isBlank()) {
            return null;
        }
        String upper = rawProvider.trim().toUpperCase(Locale.ROOT);
        if (upper.contains("GEMINI")) {
            return "GEMINI_FREE";
        }
        if (upper.contains("OLLAMA")) {
            return "OLLAMA_LOCAL";
        }
        return null;
    }

    private PlatformException resourceNotFound(UUID analysisId) {
        return new PlatformException(
            ErrorCode.RESOURCE_NOT_FOUND,
            404,
            "Análise Deep Chart Não Encontrada",
            "Nenhuma análise Deep Chart foi encontrada com o identificador informado."
        );
    }

    private <T> T requireNonNullTxResult(T value) {
        if (value == null) {
            throw new IllegalStateException("Transaction unexpectedly returned null");
        }
        return value;
    }
}
