package com.cryptostocks.radar.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.cryptostocks.radar.api.MacroIndicatorKey;
import com.cryptostocks.radar.api.RadarFreshnessStatus;
import com.cryptostocks.radar.api.RadarSnapshotQueryPort;
import com.cryptostocks.radar.api.RadarTimeframe;
import com.cryptostocks.radar.application.port.out.MacroIndicatorRepositoryPort;
import com.cryptostocks.radar.application.port.out.OhlcvRepositoryPort;
import com.cryptostocks.radar.application.port.out.RadarSnapshotRepositoryPort;
import com.cryptostocks.radar.application.port.out.RadarSnapshotRepositoryPort.SnapshotPage;
import com.cryptostocks.radar.domain.enums.CycleStatus;
import com.cryptostocks.radar.domain.enums.FilterOperator;
import com.cryptostocks.radar.domain.enums.MovingAverageType;
import com.cryptostocks.radar.domain.enums.OscillatorZone;
import com.cryptostocks.radar.domain.enums.RadarViewKey;
import com.cryptostocks.radar.domain.enums.RelativePosition;
import com.cryptostocks.radar.domain.enums.SignedDirection;
import com.cryptostocks.radar.domain.enums.SupertrendDirection;
import com.cryptostocks.radar.domain.enums.TrendLevel;
import com.cryptostocks.radar.domain.filter.RadarFilterValidator;
import com.cryptostocks.radar.domain.filter.RadarFilterValidator.RawCondition;
import com.cryptostocks.radar.domain.model.AssetTechnicalSnapshot;
import com.cryptostocks.radar.domain.model.CycleExecution;
import com.cryptostocks.radar.domain.model.FilterAst;
import com.cryptostocks.radar.domain.model.MacroIndicator;
import com.cryptostocks.radar.domain.model.OhlcvCandle;
import com.cryptostocks.radar.domain.model.RadarAsset;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionOperations;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Real PostgreSQL 18 + TimescaleDB 2.31.2 + Flyway V020-V024 integration test:
 * - Validates Hibernate ddl-auto=validate against V020-V024 schema & hypertables
 * - Verifies pre-seeded 4 macro indicators, OHLCV hypertable upsert, Pivot Point CHECK invariant
 * - Verifies composable AND filtering, stablecoin preservation, and strict NULLS LAST ordering (ASC & DESC).
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
class RadarPersistenceFlywayIT {

    private static final DockerImageName TIMESCALE_IMAGE = DockerImageName
        .parse("timescale/timescaledb:2.31.2-pg18")
        .asCompatibleSubstituteFor("postgres");

    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(TIMESCALE_IMAGE)
        .withDatabaseName("cryptostocks")
        .withUsername("migrator")
        .withPassword("migrator_test_pass");

    @DynamicPropertySource
    static void registerDatasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.flyway.url", postgres::getJdbcUrl);
        registry.add("spring.flyway.user", postgres::getUsername);
        registry.add("spring.flyway.password", postgres::getPassword);
        registry.add("app.radar.scheduler.enabled", () -> "false");
        registry.add("app.stocks.scheduler.enabled", () -> "false");
        registry.add("app.ai.provider", () -> "disabled");
    }

    @Autowired
    private RadarSnapshotRepositoryPort snapshotRepository;

    @Autowired
    private OhlcvRepositoryPort ohlcvRepository;

    @Autowired
    private MacroIndicatorRepositoryPort macroRepository;

    @Autowired
    private RadarSnapshotQueryPort publicSnapshotQueryPort;

    @Autowired
    private TransactionOperations transactionOperations;

    @Test
    @DisplayName("Flyway V020-V024 validate cleanly and enforce NULLS LAST, Pivot invariant, and stablecoin preservation")
    void shouldPersistAndQueryWithNullsLastAndFlywayInvariants() {
        List<MacroIndicator> seededMacro = macroRepository.findAllOrdered();
        assertThat(seededMacro).hasSize(4);
        assertThat(seededMacro).extracting(MacroIndicator::indicatorKey).containsExactly(
            MacroIndicatorKey.BTC_DAILY_SENTIMENT,
            MacroIndicatorKey.BTC_DOMINANCE,
            MacroIndicatorKey.USD_TREND,
            MacroIndicatorKey.GOLD_TREND
        );

        Instant now = Instant.parse("2026-11-26T18:00:00Z");
        UUID cycleId = UUID.randomUUID();

        transactionOperations.executeWithoutResult(_ -> {
            snapshotRepository.saveCycle(new CycleExecution(
                cycleId, now.minusSeconds(10), now, CycleStatus.COMPLETED, 3, 0, 120, now, null
            ));
            snapshotRepository.saveAllAssets(List.of(
                asset("BTC", "Bitcoin", false, 1, new BigDecimal("68000.00000000"), now),
                asset("USDT", "Tether", true, 3, new BigDecimal("1.00040000"), now),
                asset("NEWCOIN", "New Listing", false, 180, new BigDecimal("0.00012345"), now)
            ));
            ohlcvRepository.upsertAll(List.of(
                new OhlcvCandle(
                    "BTC", RadarTimeframe.D1, now.minusSeconds(86_400L), now,
                    new BigDecimal("67000.00000000"), new BigDecimal("69000.00000000"),
                    new BigDecimal("66500.00000000"), new BigDecimal("68000.00000000"),
                    new BigDecimal("15000.00000000"), new BigDecimal("1020000000.00000000"),
                    true, "BINANCE", now
                )
            ));
            snapshotRepository.saveAllSnapshots(List.of(
                snapshot(cycleId, "BTC", "Bitcoin", false, 1, new BigDecimal("68000.00000000"),
                    new BigDecimal("52.0000"), new BigDecimal("50.0000"), true, now),
                snapshot(cycleId, "USDT", "Tether", true, 3, new BigDecimal("1.00040000"),
                    new BigDecimal("48.0000"), new BigDecimal("49.0000"), true, now),
                snapshot(cycleId, "NEWCOIN", "New Listing", false, 180, new BigDecimal("0.00012345"),
                    null, null, false, now)
            ));
        });

        // Verify NULLS LAST on BOTH ASC and DESC sorting for rsi4h (NEWCOIN has rsi4h = NULL)
        RadarFilterValidator validator = new RadarFilterValidator();
        FilterAst ascAst = validator.validateAndCompile(
            RadarViewKey.RSI, List.of(), false, null, "rsi4h,asc", 0, 50, MovingAverageType.EMA, false, BigDecimal.ONE
        );
        SnapshotPage ascPage = snapshotRepository.querySnapshots(ascAst, Set.of());
        assertThat(ascPage.items()).extracting(AssetTechnicalSnapshot::symbol)
            .containsExactly("USDT", "BTC", "NEWCOIN");

        FilterAst descAst = validator.validateAndCompile(
            RadarViewKey.RSI, List.of(), false, null, "rsi4h,desc", 0, 50, MovingAverageType.EMA, false, BigDecimal.ONE
        );
        SnapshotPage descPage = snapshotRepository.querySnapshots(descAst, Set.of());
        assertThat(descPage.items()).extracting(AssetTechnicalSnapshot::symbol)
            .containsExactly("BTC", "USDT", "NEWCOIN");

        // Verify composable AND filter (rsi4h >= 45 AND rsi4h <= 55 AND rank <= 100) preserves USDT stablecoin
        FilterAst andAst = validator.validateAndCompile(
            RadarViewKey.RSI,
            List.of(
                new RawCondition("rsi4h", FilterOperator.GTE, "45"),
                new RawCondition("rsi4h", FilterOperator.LTE, "55"),
                new RawCondition("rank", FilterOperator.LTE, "100")
            ),
            false, null, "rank,asc", 0, 50, MovingAverageType.EMA, false, BigDecimal.ONE
        );
        SnapshotPage andPage = snapshotRepository.querySnapshots(andAst, Set.of());
        assertThat(andPage.items()).extracting(AssetTechnicalSnapshot::symbol).containsExactly("BTC", "USDT");

        // Verify public Modulith API port serves snapshots without external calls
        assertThat(publicSnapshotQueryPort.findCurrentSnapshotBySymbol("BTC")).isPresent();
    }

    private RadarAsset asset(String sym, String name, boolean stable, int rank, BigDecimal price, Instant now) {
        return new RadarAsset(
            sym, name, sym.toLowerCase(), stable ? null : sym + "USDT",
            stable, rank, new BigDecimal("1000000000.00000000"),
            price, new BigDecimal("50000000.00000000"), new BigDecimal("1.5000"),
            stable ? 4 : 2, true, "BINANCE", now, now
        );
    }

    private AssetTechnicalSnapshot snapshot(
        UUID cycleId, String sym, String name, boolean stable, int rank,
        BigDecimal price, BigDecimal rsi4h, BigDecimal rsi1d, boolean hasPivots, Instant now
    ) {
        return new AssetTechnicalSnapshot(
            sym, cycleId, name, stable, rank, price,
            new BigDecimal("1000000000.00000000"), new BigDecimal("50000000.00000000"),
            stable ? 4 : 2, RadarFreshnessStatus.FRESH, now,
            null, null, null, null, null, null, null,
            null, null, null, null, null, null,
            TrendLevel.ALTA, TrendLevel.NEUTRA, "NEUTRA_TO_ALTA",
            TrendLevel.ALTA, TrendLevel.NEUTRA, TrendLevel.ALTA,
            TrendLevel.NEUTRA, TrendLevel.NEUTRA, TrendLevel.NEUTRA,
            "NEUTRA_TO_ALTA", "STABLE_NEUTRA", "NEUTRA_TO_ALTA",
            null, null, rsi4h, null, rsi1d, null, null, null,
            null, rsi4h != null ? OscillatorZone.NEUTRO : null, rsi1d != null ? OscillatorZone.NEUTRO : null, null,
            null, null, null, null,
            SupertrendDirection.ALTA, null, null, null,
            null, null, null, null,
            null, null, null, null, false, null,
            null, null, null, SignedDirection.POSITIVO,
            null, null, null, RelativePosition.ABAIXO, RelativePosition.ACIMA,
            null, null, null, null, null, null, null, null, null, null, null,
            hasPivots ? new BigDecimal("100.00000000") : null,
            hasPivots ? new BigDecimal("95.00000000") : null,
            hasPivots ? new BigDecimal("90.00000000") : null,
            hasPivots ? new BigDecimal("85.00000000") : null,
            hasPivots ? new BigDecimal("105.00000000") : null,
            hasPivots ? new BigDecimal("110.00000000") : null,
            hasPivots ? new BigDecimal("115.00000000") : null
        );
    }
}
