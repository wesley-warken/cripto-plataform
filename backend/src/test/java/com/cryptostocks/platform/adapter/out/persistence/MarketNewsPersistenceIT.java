package com.cryptostocks.platform.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.cryptostocks.platform.application.port.in.QueryNewsUseCase.NewsFeedPage;
import com.cryptostocks.platform.application.port.in.QueryNewsUseCase.NewsQuery;
import com.cryptostocks.platform.application.port.in.QueryNewsUseCase.NewsRefreshOutcome;
import com.cryptostocks.platform.application.port.out.NewsFeedProviderPort;
import com.cryptostocks.platform.application.port.out.NewsFeedProviderPort.ProviderFetchResult;
import com.cryptostocks.platform.application.port.out.NewsFeedProviderPort.RawNewsArticle;
import com.cryptostocks.platform.application.port.out.NewsRepositoryPort;
import com.cryptostocks.platform.application.service.MarketNewsService;
import com.cryptostocks.platform.domain.news.NewsCategory;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.DataFreshnessStatus;
import com.cryptostocks.shared.event.NewsCycleCompletedEvent;
import com.cryptostocks.shared.port.AssetDirectoryPort;
import com.cryptostocks.shared.port.CurrencyPreferencePort;
import com.cryptostocks.shared.port.TextSanitizerPort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.support.TransactionOperations;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Real PostgreSQL 18 + TimescaleDB 2.31.2 + Flyway V072 integration test (T051):
 * - SHA-256 url_hash deduplication on pl_news_item
 * - Indexed query by cited asset (idx_pl_news_mention_symbol) and category (GIN idx_pl_news_item_categories) <= 2s
 * - Preservation of prior news (stale-while-revalidate + asOf) on provider outage
 * - NewsCycleCompletedEvent publication inside persistence transaction.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@RecordApplicationEvents
class MarketNewsPersistenceIT {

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
        registry.add("app.news.scheduler.enabled", () -> "false");
        registry.add("app.ai.provider", () -> "disabled");
    }

    @Autowired
    private NewsRepositoryPort newsRepository;

    @Autowired
    private AssetDirectoryPort assetDirectory;

    @Autowired
    private CurrencyPreferencePort currencyPreference;

    @Autowired
    private TextSanitizerPort textSanitizer;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private TransactionOperations transactionOperations;

    @Autowired
    private Clock clock;

    @Autowired
    private ApplicationEvents applicationEvents;

    @Test
    @DisplayName("Deduplicates by url_hash, queries indexed symbol & GIN category <= 2s, preserves stale news on outage, and publishes NewsCycleCompletedEvent")
    void shouldPersistDeduplicateQueryFastPreserveStaleAndPublishEvent() {
        AtomicBoolean providerAvailable = new AtomicBoolean(true);
        Instant baseTime = Instant.now(clock).minusSeconds(120);

        List<RawNewsArticle> articles = List.of(
            new RawNewsArticle(
                "https://www.coindesk.com/markets/btc-popcat-institutional-inflow",
                "Bitcoin e $POPCAT registram aumento de liquidez global",
                "Fluxo spot em dólar reforça interesse institucional em Bitcoin.",
                "CoinDesk",
                "pt-BR",
                baseTime.plusSeconds(30),
                List.of(NewsCategory.CRYPTO),
                List.of("BTC")
            ),
            new RawNewsArticle(
                "https://search.cnbc.com/articles/nvda-macro-inflation-update",
                "Nvidia avança enquanto inflação nos EUA desacelera",
                "Demanda por aceleradores de IA mantém NVDA em foco nos mercados globais.",
                "CNBC",
                "pt-BR",
                baseTime.plusSeconds(10),
                List.of(NewsCategory.MACRO),
                List.of("NVDA")
            ),
            new RawNewsArticle(
                "https://www.infomoney.com.br/mercados/petrobras-ibovespa-destaque",
                "Petrobras movimenta pregão da B3 com avanço do petróleo",
                "Investidores acompanham resultados operacionais da PETR4 e decisões da Selic.",
                "InfoMoney",
                "pt-BR",
                baseTime,
                List.of(NewsCategory.B3),
                List.of("PETR4")
            )
        );

        NewsFeedProviderPort controlledProvider = new NewsFeedProviderPort() {
            @Override
            public String providerKey() {
                return "TEST_MACRO_CRYPTO_FEED";
            }

            @Override
            public ProviderFetchResult fetchLatestArticles() {
                if (!providerAvailable.get()) {
                    return ProviderFetchResult.unavailable(providerKey(), "Simulated upstream outage");
                }
                return ProviderFetchResult.success(providerKey(), articles);
            }
        };

        MarketNewsService service = new MarketNewsService(
            newsRepository,
            List.of(controlledProvider),
            assetDirectory,
            currencyPreference,
            textSanitizer,
            eventPublisher,
            transactionOperations,
            clock
        );

        // 1. First ingestion persists 3 unique articles and publishes NewsCycleCompletedEvent
        NewsRefreshOutcome firstRefresh = service.refreshNews();
        assertThat(firstRefresh.refreshed()).isTrue();
        assertThat(firstRefresh.newlyIngestedCount()).isEqualTo(3);
        assertThat(firstRefresh.stale()).isFalse();

        List<NewsCycleCompletedEvent> publishedEvents = applicationEvents.stream(NewsCycleCompletedEvent.class).toList();
        assertThat(publishedEvents).isNotEmpty();
        assertThat(publishedEvents.getLast().ingestedItemsCount()).isEqualTo(3);
        assertThat(publishedEvents.getLast().totalCatalogSize()).isGreaterThanOrEqualTo(3);

        // 2. Repeated ingestion of identical URLs must deduplicate via SHA-256 url_hash (0 new rows)
        NewsRefreshOutcome duplicateRefresh = service.refreshNews();
        assertThat(duplicateRefresh.refreshed()).isTrue();
        assertThat(duplicateRefresh.newlyIngestedCount()).isZero();

        // 3. Indexed queries by symbol (idx_pl_news_mention_symbol) and GIN category (idx_pl_news_item_categories) <= 2s
        long startedNanos = System.nanoTime();
        NewsFeedPage cryptoBtcPage = service.listNews(new NewsQuery("Bitcoin", "BTC", NewsCategory.CRYPTO, 0, 25));
        NewsFeedPage nvdaStocksPage = service.listNews(new NewsQuery("inflação", "NVDA", NewsCategory.STOCKS, 0, 25));
        NewsFeedPage b3Page = service.listNews(new NewsQuery(null, "PETR4", NewsCategory.B3, 0, 25));
        Duration elapsed = Duration.ofNanos(System.nanoTime() - startedNanos);

        assertThat(elapsed).isLessThan(Duration.ofSeconds(2));
        assertThat(cryptoBtcPage.pageResult().items()).hasSize(1);
        assertThat(cryptoBtcPage.pageResult().currency()).isEqualTo(CurrencyCode.USD);
        assertThat(cryptoBtcPage.pageResult().items().getFirst().citedAssets())
            .anySatisfy(nav -> {
                assertThat(nav.asset().assetSymbol().value()).isEqualTo("POPCAT");
                assertThat(nav.quoteResolution().resolvedCurrency()).isEqualTo(CurrencyCode.USD);
                assertThat(nav.quoteResolution().fallbackToUsdApplied()).isFalse();
            });
        assertThat(nvdaStocksPage.pageResult().items()).hasSize(1);
        assertThat(b3Page.pageResult().items()).hasSize(1);

        // 4. Provider outage preserves previously persisted news and marks stale=true with preserved asOf
        providerAvailable.set(false);
        NewsRefreshOutcome failedRefresh = service.refreshNews();
        assertThat(failedRefresh.refreshed()).isFalse();
        assertThat(failedRefresh.newlyIngestedCount()).isZero();
        assertThat(failedRefresh.stale()).isTrue();

        NewsFeedPage staleFeed = service.listNews(new NewsQuery(null, null, null, 0, 25));
        assertThat(staleFeed.pageResult().totalElements()).isGreaterThanOrEqualTo(3);
        assertThat(staleFeed.pageResult().stale()).isTrue();
        assertThat(staleFeed.pageResult().dataStatus()).isEqualTo(DataFreshnessStatus.STALE);
        assertThat(staleFeed.staleNoticePtBr()).isNotBlank();
    }
}
