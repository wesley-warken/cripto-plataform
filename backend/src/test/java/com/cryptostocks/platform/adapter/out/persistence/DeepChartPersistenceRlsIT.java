package com.cryptostocks.platform.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.cryptostocks.platform.adapter.out.storage.LocalIsolatedChartStorageAdapter;
import com.cryptostocks.platform.application.port.in.AnalyzeDeepChartUseCase;
import com.cryptostocks.platform.application.port.in.AnalyzeDeepChartUseCase.AnalyzeChartCommand;
import com.cryptostocks.platform.application.port.in.ManageDeepChartHistoryUseCase;
import com.cryptostocks.platform.domain.deepchart.DeepChartAnalysis;
import com.cryptostocks.platform.domain.deepchart.DeepChartMarketHint;
import com.cryptostocks.platform.domain.deepchart.DeepChartStatus;
import com.cryptostocks.shared.domain.OwnerId;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import com.cryptostocks.shared.port.AiAnalysisPort;
import com.cryptostocks.shared.port.AiAnalysisPort.ChartVisionResult;
import com.cryptostocks.shared.port.OwnerContextPort;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Real PostgreSQL 18 + TimescaleDB 2.31.2 + Flyway + FORCE ROW LEVEL SECURITY integration test
 * for Deep Chart executed under non-superuser app_user (NOBYPASSRLS).
 * Verifies:
 * - Cross-owner FORCE RLS isolation in pl_deep_chart_analysis
 * - AiAnalysisPort invocation strictly OUTSIDE any active @Transactional DB transaction
 * - Preserved sanitized image on FAILED_AI_QUOTA (503) followed by successful /retry
 * - Synchronous DB + disk cleanup on REJECTED_NOT_CHART (422) and DELETE
 */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class DeepChartPersistenceRlsIT {

    private static final DockerImageName TIMESCALE_IMAGE = DockerImageName
        .parse("timescale/timescaledb:2.31.2-pg18")
        .asCompatibleSubstituteFor("postgres");

    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(TIMESCALE_IMAGE)
        .withDatabaseName("cryptostocks")
        .withUsername("migrator")
        .withPassword("migrator_test_pass");

    @TempDir
    static Path tempStorageDir;

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        ensureAppUserRoleExists();
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", () -> "app_user");
        registry.add("spring.datasource.password", () -> "app_user");
        registry.add("spring.flyway.url", postgres::getJdbcUrl);
        registry.add("spring.flyway.user", postgres::getUsername);
        registry.add("spring.flyway.password", postgres::getPassword);
        registry.add("app.storage.deep-chart-dir", () -> tempStorageDir.toAbsolutePath().toString());
        registry.add("app.security.rate-limit.enabled", () -> "false");
    }

    private static void ensureAppUserRoleExists() {
        try (Connection conn = DriverManager.getConnection(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
             Statement st = conn.createStatement()) {
            st.execute("""
                DO $$
                BEGIN
                    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'app_user') THEN
                        CREATE ROLE app_user LOGIN PASSWORD 'app_user'
                            NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT NOBYPASSRLS;
                    END IF;
                END
                $$;
                """);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to pre-provision app_user role for Testcontainers", ex);
        }
    }

    @Autowired
    private AnalyzeDeepChartUseCase analyzeUseCase;

    @Autowired
    private ManageDeepChartHistoryUseCase historyUseCase;

    @Autowired
    private OwnerContextPort ownerContextPort;

    @Autowired
    private LocalIsolatedChartStorageAdapter storageAdapter;

    @MockitoBean
    private AiAnalysisPort aiAnalysisPort;

    @Test
    @DisplayName("Enforces FORCE RLS across owners, invokes AI outside @Transactional, preserves file on 503 retry, and cleans up on 422 and DELETE")
    void shouldEnforceRlsNonTransactionalAiQuotaRetryAndSyncCleanup() throws Exception {
        OwnerId ownerA = new OwnerId(UUID.fromString("00000000-0000-0000-0000-000000000011"));
        OwnerId ownerB = new OwnerId(UUID.fromString("00000000-0000-0000-0000-000000000022"));
        byte[] btcPng = loadFixture("fixtures/btc-1d-valid.png");

        // 1. Verify AI call runs STRICTLY OUTSIDE any active database transaction
        AtomicBoolean txActiveDuringAi = new AtomicBoolean(true);
        when(aiAnalysisPort.analyzeChartImage(any())).thenAnswer(_ -> {
            txActiveDuringAi.set(TransactionSynchronizationManager.isActualTransactionActive());
            return new ChartVisionResult.Success(
                "BTC/USD",
                "1D",
                "BULLISH",
                List.of(new ChartVisionResult.ObservedPattern("Canal de Alta", "Topos ascendentes", "ALTA")),
                List.of(new ChartVisionResult.PriceRegion(new BigDecimal("88000.00"), new BigDecimal("89500.00"), "Suporte")),
                List.of(new ChartVisionResult.PriceRegion(new BigDecimal("96000.00"), new BigDecimal("98000.00"), "Resistência")),
                "Leitura técnica de alta no diário.",
                "GEMINI_FREE",
                "gemini-2.5-flash"
            );
        });

        DeepChartAnalysis createdByA = ownerContextPort.runAs(ownerA, () -> analyzeUseCase.analyze(
            new AnalyzeChartCommand(btcPng, "btc-1d-valid.png", "image/png", DeepChartMarketHint.CRYPTO)
        ));

        assertThat(txActiveDuringAi.get())
            .as("AiAnalysisPort.analyzeChartImage MUST execute outside @Transactional")
            .isFalse();
        assertThat(createdByA.status()).isEqualTo(DeepChartStatus.COMPLETED);
        assertThat(createdByA.reading().supportRegions().getFirst().priceLow()).isEqualByComparingTo("88000.00");

        Path ownerAFile = storageAdapter.resolveSafePath(
            ownerA, createdByA.sanitizedImageKey(), createdByA.sanitizedMimeType()
        );
        assertThat(Files.isRegularFile(ownerAFile)).isTrue();

        // 2. Verify FORCE ROW LEVEL SECURITY under app_user: Owner B sees ZERO rows from Owner A
        var ownerBHistory = ownerContextPort.runAs(ownerB, () -> historyUseCase.listHistory(0, 25));
        assertThat(ownerBHistory.items()).isEmpty();
        assertThatThrownBy(() -> ownerContextPort.runAs(ownerB, () -> historyUseCase.getById(createdByA.id())))
            .isInstanceOf(PlatformException.class)
            .satisfies(ex -> assertThat(((PlatformException) ex).httpStatus()).isEqualTo(404));

        // 3. Verify FAILED_AI_QUOTA (503) preserves sanitized file on disk and /retry completes it
        when(aiAnalysisPort.analyzeChartImage(any())).thenReturn(
            new ChartVisionResult.QuotaExceeded("Cota temporariamente atingida.", 45, "GEMINI_FREE")
        );

        UUID[] failedIdHolder = new UUID[1];
        assertThatThrownBy(() -> ownerContextPort.runAs(ownerA, () -> analyzeUseCase.analyze(
            new AnalyzeChartCommand(btcPng, "btc-1d-valid.png", "image/png", DeepChartMarketHint.CRYPTO)
        )))
            .isInstanceOf(PlatformException.class)
            .satisfies(ex -> {
                PlatformException pe = (PlatformException) ex;
                assertThat(pe.httpStatus()).isEqualTo(503);
                assertThat(pe.errorCode()).isEqualTo(ErrorCode.AI_QUOTA_EXCEEDED);
                assertThat(pe.extensions()).containsEntry("retryable", true);
                assertThat(pe.extensions()).containsEntry("retryAfterSeconds", 45);
                failedIdHolder[0] = UUID.fromString((String) pe.extensions().get("analysisId"));
            });

        DeepChartAnalysis failedRecord = ownerContextPort.runAs(ownerA, () -> historyUseCase.getById(failedIdHolder[0]));
        assertThat(failedRecord.status()).isEqualTo(DeepChartStatus.FAILED_AI_QUOTA);
        Path preservedFile = storageAdapter.resolveSafePath(
            ownerA, failedRecord.sanitizedImageKey(), failedRecord.sanitizedMimeType()
        );
        assertThat(Files.isRegularFile(preservedFile)).isTrue();

        when(aiAnalysisPort.analyzeChartImage(any())).thenReturn(new ChartVisionResult.PartialNoPriceScale(
            "ETH",
            "4H",
            "SIDEWAYS",
            List.of(),
            "Consolidação observada sem eixo de preço.",
            "Eixo de preço ausente.",
            "OLLAMA_LOCAL",
            "qwen2.5vl:7b"
        ));
        DeepChartAnalysis retried = ownerContextPort.runAs(ownerA, () -> analyzeUseCase.retry(failedIdHolder[0]));
        assertThat(retried.status()).isEqualTo(DeepChartStatus.COMPLETED_PARTIAL_NO_SCALE);
        assertThat(retried.reading().priceScaleDetected()).isFalse();
        assertThat(retried.reading().supportRegions()).isEmpty();

        // 4. Verify REJECTED_NOT_CHART (422) deletes BOTH DB record AND sanitized file synchronously
        long countBeforeReject = ownerContextPort.runAs(ownerA, () -> historyUseCase.listHistory(0, 25)).totalElements();
        long filesBeforeReject = countFilesIn(tempStorageDir.resolve(ownerA.value().toString()));
        when(aiAnalysisPort.analyzeChartImage(any())).thenReturn(
            new ChartVisionResult.RejectedNotChart("Não é gráfico.", "Envie uma captura de gráfico financeiro.")
        );

        assertThatThrownBy(() -> ownerContextPort.runAs(ownerA, () -> analyzeUseCase.analyze(
            new AnalyzeChartCommand(btcPng, "btc-1d-valid.png", "image/png", DeepChartMarketHint.AUTO)
        )))
            .isInstanceOf(PlatformException.class)
            .satisfies(ex -> assertThat(((PlatformException) ex).httpStatus()).isEqualTo(422));

        assertThat(ownerContextPort.runAs(ownerA, () -> historyUseCase.listHistory(0, 25)).totalElements())
            .isEqualTo(countBeforeReject);
        assertThat(countFilesIn(tempStorageDir.resolve(ownerA.value().toString())))
            .isEqualTo(filesBeforeReject);

        // 5. Verify DELETE removes BOTH DB row AND file synchronously
        ownerContextPort.runAs(ownerA, () -> {
            historyUseCase.delete(createdByA.id());
            return null;
        });
        assertThat(Files.exists(ownerAFile)).isFalse();
        assertThatThrownBy(() -> ownerContextPort.runAs(ownerA, () -> historyUseCase.getById(createdByA.id())))
            .isInstanceOf(PlatformException.class)
            .satisfies(ex -> assertThat(((PlatformException) ex).httpStatus()).isEqualTo(404));
    }

    private long countFilesIn(Path dir) throws Exception {
        if (!Files.isDirectory(dir)) {
            return 0;
        }
        try (var stream = Files.list(dir)) {
            return stream.filter(Files::isRegularFile).count();
        }
    }

    private byte[] loadFixture(String resourcePath) throws Exception {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(resourcePath)) {
            assertThat(in).as("Fixture %s must exist", resourcePath).isNotNull();
            return in.readAllBytes();
        }
    }
}
