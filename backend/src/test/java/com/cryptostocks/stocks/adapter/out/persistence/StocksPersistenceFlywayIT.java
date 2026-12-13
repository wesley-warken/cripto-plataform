package com.cryptostocks.stocks.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.cryptostocks.stocks.adapter.out.persistence.MarketScreenerQueryRepository.MarketScreenerCriteria;
import com.cryptostocks.stocks.api.StocksQuotePort;
import com.cryptostocks.stocks.api.UsMarketSessionStatusDto;
import com.cryptostocks.stocks.api.UsStocksMarketDataPort;
import com.cryptostocks.stocks.domain.model.StockOhlcvBar;
import com.cryptostocks.stocks.domain.model.StocksEnums.LiquidityTier;
import com.cryptostocks.stocks.domain.model.StocksEnums.MarketSessionState;
import com.cryptostocks.stocks.domain.model.StocksEnums.PriceDirection;
import com.cryptostocks.stocks.domain.model.StocksEnums.SectorCode;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Real PostgreSQL 18 + TimescaleDB 2.31.2 + Flyway V040-V046 integration test:
 * - Validates Hibernate ddl-auto=validate across all 21 st_* tables
 * - Verifies seeded st_us_market_holiday (2026-2027) and 15 st_subview_freshness rows
 * - Verifies TimescaleDB hypertable batch upsert on st_stock_ohlcv_daily
 * - Verifies MarketScreenerQueryRepository NULLS LAST ordering (peRatio ASC NULLS LAST)
 * - Verifies StocksQuotePort & UsStocksMarketDataPort zero-duplication local reads.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
class StocksPersistenceFlywayIT {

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
        registry.add("app.stocks.scheduler.enabled", () -> "false");
        registry.add("app.ai.provider", () -> "disabled");
    }

    @Autowired
    private StockInstrumentRepository instrumentRepository;

    @Autowired
    private StockQuoteSnapshotRepository quoteRepository;

    @Autowired
    private SubviewFreshnessRepository freshnessRepository;

    @Autowired
    private UsMarketHolidayRepository holidayRepository;

    @Autowired
    private StockOhlcvBatchWriter ohlcvBatchWriter;

    @Autowired
    private MarketScreenerQueryRepository screenerQueryRepository;

    @Autowired
    private StocksQuotePort stocksQuotePort;

    @Autowired
    private UsStocksMarketDataPort marketDataPort;

    @Test
    @DisplayName("Flyway V040-V046 seeds holidays/freshness, hypertable batch upsert works, and Market Screener orders NULLS LAST")
    void shouldValidateFlywaySeedsHypertableNullsLastAndPublicPorts() {
        assertThat(freshnessRepository.count()).isGreaterThanOrEqualTo(15L);
        assertThat(holidayRepository.count()).isGreaterThanOrEqualTo(24L);

        // Verify Single Source of Truth NYSE holiday status via UsStocksMarketDataPort
        UsMarketSessionStatusDto thanksgivingStatus = marketDataPort.getUsMarketSessionStatus(
            Instant.parse("2026-11-26T16:00:00Z")
        );
        assertThat(thanksgivingStatus.tradingDay()).isFalse();
        assertThat(thanksgivingStatus.sessionState()).isEqualTo("CLOSED");
        assertThat(thanksgivingStatus.holidayName()).isEqualTo("Thanksgiving Day");

        Instant now = Instant.parse("2026-12-01T15:00:00Z");
        instrumentRepository.save(new StockInstrumentEntity(
            "AAPL", "Apple Inc.", "0000320193", "NASDAQ",
            SectorCode.INFORMATION_TECHNOLOGY, "Tecnologia da Informação", "Consumer Electronics",
            LocalDate.of(1980, 12, 12), true, 1, true, null, now, now
        ));
        instrumentRepository.save(new StockInstrumentEntity(
            "RIVN", "Rivian Automotive", "0001874178", "NASDAQ",
            SectorCode.CONSUMER_DISCRETIONARY, "Consumo Discricionário", "Automobiles",
            LocalDate.of(2021, 11, 10), true, 180, true, null, now, now
        ));

        quoteRepository.save(new StockQuoteSnapshotEntity(
            "AAPL", new BigDecimal("235.00"), new BigDecimal("232.00"), new BigDecimal("1.2931"),
            PriceDirection.UP, new BigDecimal("45000000"), new BigDecimal("40000000"), new BigDecimal("10575000000"),
            new BigDecimal("3500000000000"), LiquidityTier.MEGA, false,
            null, null, null, new BigDecimal("24.50"),
            new BigDecimal("32.4000"), new BigDecimal("145.2000"), new BigDecimal("240.00"), new BigDecimal("165.00"),
            new BigDecimal("45.45"), new BigDecimal("-2.08"), new BigDecimal("58.30"), new BigDecimal("230.00"), new BigDecimal("224.00"),
            22, LocalDate.of(2026, 12, 23), new BigDecimal("0.85"), new BigDecimal("1.50"), new BigDecimal("0.44"),
            MarketSessionState.OPEN, now, now, now
        ));
        quoteRepository.save(new StockQuoteSnapshotEntity(
            "RIVN", new BigDecimal("12.50"), new BigDecimal("12.00"), new BigDecimal("4.1667"),
            PriceDirection.UP, new BigDecimal("35000000"), new BigDecimal("30000000"), new BigDecimal("437500000"),
            new BigDecimal("12500000000"), LiquidityTier.LARGE, false,
            null, null, null, new BigDecimal("-18.20"),
            null, null, new BigDecimal("20.00"), new BigDecimal("9.50"),
            new BigDecimal("110.52"), new BigDecimal("-37.50"), new BigDecimal("44.10"), new BigDecimal("11.90"), new BigDecimal("11.50"),
            null, null, new BigDecimal("14.20"), new BigDecimal("4.10"), null,
            MarketSessionState.OPEN, now, now, now
        ));

        // Verify NULLS LAST on peRatio ASC: AAPL (32.4) MUST come BEFORE RIVN (NULL)
        var page = screenerQueryRepository.search(new MarketScreenerCriteria(
            null, null, null, null, null, null, null, null, null, null, null, null, null,
            "q.peRatio", true, 0, 10
        ));
        assertThat(page.rows()).hasSizeGreaterThanOrEqualTo(2);
        List<String> orderedTickers = page.rows().stream().map(r -> r.instrument().getTicker()).toList();
        assertThat(orderedTickers.indexOf("AAPL")).isLessThan(orderedTickers.indexOf("RIVN"));

        // Verify TimescaleDB hypertable batch upsert & public UsStocksMarketDataPort read
        LocalDate d1 = LocalDate.of(2026, 11, 30);
        int upserted = ohlcvBatchWriter.upsertAll(List.of(new StockOhlcvBar(
            "AAPL", d1.atStartOfDay(ZoneOffset.UTC).toInstant(), d1,
            new BigDecimal("231.00"), new BigDecimal("236.00"), new BigDecimal("230.50"),
            new BigDecimal("235.00"), new BigDecimal("235.00"), new BigDecimal("45000000")
        )));
        assertThat(upserted).isEqualTo(1);
        assertThat(marketDataPort.getDailyOhlcvHistory("AAPL", d1.minusDays(5), d1)).hasSize(1);
        assertThat(stocksQuotePort.getLatestQuotes(List.of("AAPL"))).containsKey("AAPL");
    }
}
