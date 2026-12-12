package com.cryptostocks.platform.adapter.out.news;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cryptostocks.platform.application.port.out.NewsFeedProviderPort;
import com.cryptostocks.platform.application.port.out.NewsFeedProviderPort.ProviderFetchResult;
import com.cryptostocks.platform.application.port.out.NewsFeedProviderPort.RawNewsArticle;
import com.cryptostocks.platform.application.port.out.NewsRepositoryPort;
import com.cryptostocks.platform.application.service.MarketNewsService;
import com.cryptostocks.platform.domain.news.CitedAsset;
import com.cryptostocks.platform.domain.news.MarketNewsItem;
import com.cryptostocks.platform.domain.news.NewsCategory;
import com.cryptostocks.shared.adapter.security.OutboundUrlValidator;
import com.cryptostocks.shared.adapter.security.OwaspTextSanitizerAdapter;
import com.cryptostocks.shared.domain.AssetSymbol;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.MarketType;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.QuotePairResolution;
import com.cryptostocks.shared.port.AssetDirectoryPort;
import com.cryptostocks.shared.port.CurrencyPreferencePort;
import com.cryptostocks.shared.port.SafeHttpClientPort;
import java.net.InetAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionOperations;
import tools.jackson.databind.json.JsonMapper;

/**
 * Security & domain unit tests (T049):
 * - XXE & Billion Laughs XML bomb blocking in XxeHardenedRssAtomAdapter
 * - Valid RSS 2.0 / Atom 1.0 parsing + ETag / If-Modified-Since HTTP 304 conditional GET
 * - Finnhub strict boundary (/news?category=general,crypto only — NEVER /company-news)
 * - SHA-256 url_hash deduplication, OWASP XSS sanitization, javascript:/data: URL rejection,
 *   and deterministic AssetDirectoryPort cited asset extraction.
 */
class XxeHardenedRssAndNewsExtractionTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-01T15:00:00Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);

    private final OutboundUrlValidator urlValidator = new OutboundUrlValidator(
        List.of("finnhub.io", "www.coindesk.com", "cointelegraph.com"),
        _ -> new InetAddress[0]
    );
    private final OwaspTextSanitizerAdapter sanitizer = new OwaspTextSanitizerAdapter(urlValidator);

    @Test
    @DisplayName("Blocks XXE DOCTYPE external entity payload completely")
    void shouldBlockXxeDoctypeEntityPayload() {
        XxeHardenedRssAtomAdapter adapter = new XxeHardenedRssAtomAdapter(
            noOpHttpClient(),
            sanitizer,
            FIXED_CLOCK
        );

        String xxePayload = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE foo [
              <!ELEMENT foo ANY >
              <!ENTITY xxe SYSTEM "file:///etc/passwd" >
            ]>
            <rss version="2.0">
              <channel>
                <item>
                  <title>&xxe;</title>
                  <link>https://www.coindesk.com/markets/xxe</link>
                  <description>Attempted XXE read</description>
                </item>
              </channel>
            </rss>
            """;

        assertThatThrownBy(() -> adapter.parseFeedXml(
            xxePayload.getBytes(StandardCharsets.UTF_8),
            "CoinDesk",
            "en",
            List.of(NewsCategory.CRYPTO)
        ))
            .isInstanceOf(PlatformException.class)
            .satisfies(ex -> assertThat(((PlatformException) ex).errorCode())
                .isEqualTo(PlatformException.ErrorCode.VALIDATION_ERROR));
    }

    @Test
    @DisplayName("Blocks Billion Laughs XML entity expansion bomb completely")
    void shouldBlockBillionLaughsXmlBomb() {
        XxeHardenedRssAtomAdapter adapter = new XxeHardenedRssAtomAdapter(
            noOpHttpClient(),
            sanitizer,
            FIXED_CLOCK
        );

        String billionLaughs = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE lolz [
              <!ENTITY lol "lol">
              <!ENTITY lol2 "&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;">
              <!ENTITY lol3 "&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;">
              <!ENTITY lol4 "&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;">
            ]>
            <rss version="2.0">
              <channel>
                <item>
                  <title>&lol4;</title>
                  <link>https://www.coindesk.com/markets/bomb</link>
                  <description>XML bomb</description>
                </item>
              </channel>
            </rss>
            """;

        assertThatThrownBy(() -> adapter.parseFeedXml(
            billionLaughs.getBytes(StandardCharsets.UTF_8),
            "CoinDesk",
            "en",
            List.of(NewsCategory.CRYPTO)
        ))
            .isInstanceOf(PlatformException.class)
            .satisfies(ex -> assertThat(((PlatformException) ex).errorCode())
                .isEqualTo(PlatformException.ErrorCode.VALIDATION_ERROR));
    }

    @Test
    @DisplayName("Parses valid RSS 2.0 & Atom 1.0 feeds and sends ETag/If-Modified-Since handling HTTP 304")
    void shouldParseValidRssAndAtomAndSupportConditionalGet304() {
        String validRss = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0">
              <channel>
                <item>
                  <title>Bitcoin rallies above key resistance</title>
                  <link>https://www.coindesk.com/markets/bitcoin-rallies</link>
                  <description>Institutional inflows boost BTC and ETH liquidity.</description>
                  <pubDate>Tue, 01 Dec 2026 14:30:00 GMT</pubDate>
                </item>
              </channel>
            </rss>
            """;

        String validAtom = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <title>Macro Feed</title>
              <entry>
                <title>Nvidia reports record data center demand</title>
                <link rel="alternate" href="https://search.cnbc.com/articles/nvidia-demand"/>
                <summary>Semiconductor growth lifts NVDA across US equities.</summary>
                <published>2026-12-01T14:45:00Z</published>
              </entry>
            </feed>
            """;

        AtomicInteger calls = new AtomicInteger();
        List<Map<String, String>> capturedHeaders = new ArrayList<>();
        SafeHttpClientPort stubHttp = new SafeHttpClientPort() {
            @Override
            public HttpResponsePayload get(
                String sourceKey,
                URI targetUri,
                Map<String, String> headers,
                Duration readTimeout,
                int maxPayloadBytes
            ) {
                capturedHeaders.add(headers);
                if (calls.incrementAndGet() == 1) {
                    return new HttpResponsePayload(
                        200,
                        validRss.getBytes(StandardCharsets.UTF_8),
                        Map.of(),
                        "\"etag-v1\"",
                        "Tue, 01 Dec 2026 14:30:00 GMT"
                    );
                }
                return new HttpResponsePayload(304, new byte[0], Map.of(), "\"etag-v1\"", null);
            }

            @Override
            public void assertAllowedExternalLink(String candidateUrl) {
                urlValidator.validateExternalLink(candidateUrl);
            }
        };

        XxeHardenedRssAtomAdapter adapter = new XxeHardenedRssAtomAdapter(
            stubHttp,
            sanitizer,
            FIXED_CLOCK,
            List.of(new XxeHardenedRssAtomAdapter.FeedSource(
                "CoinDesk",
                URI.create("https://www.coindesk.com/arc/outboundfeeds/rss/"),
                "en",
                List.of(NewsCategory.CRYPTO)
            ))
        );

        ProviderFetchResult firstFetch = adapter.fetchLatestArticles();
        assertThat(firstFetch.available()).isTrue();
        assertThat(firstFetch.notModified()).isFalse();
        assertThat(firstFetch.articles()).hasSize(1);
        assertThat(firstFetch.articles().getFirst().rawTitle()).isEqualTo("Bitcoin rallies above key resistance");
        assertThat(firstFetch.articles().getFirst().publishedAt()).isEqualTo(Instant.parse("2026-12-01T14:30:00Z"));

        ProviderFetchResult secondFetch = adapter.fetchLatestArticles();
        assertThat(secondFetch.available()).isTrue();
        assertThat(secondFetch.notModified()).isTrue();
        assertThat(secondFetch.articles()).isEmpty();
        assertThat(capturedHeaders.get(1))
            .containsEntry("If-None-Match", "\"etag-v1\"")
            .containsEntry("If-Modified-Since", "Tue, 01 Dec 2026 14:30:00 GMT");

        List<RawNewsArticle> atomArticles = adapter.parseFeedXml(
            validAtom.getBytes(StandardCharsets.UTF_8),
            "CNBC",
            "en",
            List.of(NewsCategory.MACRO)
        );
        assertThat(atomArticles).hasSize(1);
        assertThat(atomArticles.getFirst().rawUrl()).isEqualTo("https://search.cnbc.com/articles/nvidia-demand");
        assertThat(atomArticles.getFirst().publishedAt()).isEqualTo(Instant.parse("2026-12-01T14:45:00Z"));
    }

    @Test
    @DisplayName("FinnhubNewsAdapter queries strictly /news?category=general and crypto (NEVER /company-news)")
    void shouldFetchFinnhubOnlyGeneralAndCryptoNeverCompanyNews() {
        List<URI> requestedUris = new ArrayList<>();
        String finnhubJson = """
            [
              {
                "category": "crypto",
                "datetime": 1796136000,
                "headline": "Bitcoin institutional volume rises",
                "id": 98765,
                "related": "BTC,ETH",
                "source": "Finnhub",
                "summary": "Market liquidity expands across spot desks.",
                "url": "https://finnhub.io/news/btc-volume"
              }
            ]
            """;

        SafeHttpClientPort stubHttp = new SafeHttpClientPort() {
            @Override
            public HttpResponsePayload get(
                String sourceKey,
                URI targetUri,
                Map<String, String> headers,
                Duration readTimeout,
                int maxPayloadBytes
            ) {
                requestedUris.add(targetUri);
                assertThat(headers).containsEntry("X-Finnhub-Token", "demo-key-123");
                return new HttpResponsePayload(
                    200,
                    finnhubJson.getBytes(StandardCharsets.UTF_8),
                    Map.of(),
                    null,
                    null
                );
            }

            @Override
            public void assertAllowedExternalLink(String candidateUrl) {
                urlValidator.validateExternalLink(candidateUrl);
            }
        };

        FinnhubNewsAdapter adapter = new FinnhubNewsAdapter(
            stubHttp,
            JsonMapper.builder().build(),
            sanitizer,
            FIXED_CLOCK,
            "demo-key-123"
        );

        ProviderFetchResult result = adapter.fetchLatestArticles();
        assertThat(result.available()).isTrue();
        assertThat(requestedUris)
            .containsExactly(
                URI.create("https://finnhub.io/api/v1/news?category=general"),
                URI.create("https://finnhub.io/api/v1/news?category=crypto")
            )
            .noneMatch(uri -> uri.toString().contains("/company-news"));
        assertThat(result.articles()).hasSize(2);
        assertThat(result.articles().getFirst().hintSymbols()).containsExactly("BTC", "ETH");
    }

    @Test
    @DisplayName("Deduplicates by SHA-256 url_hash, strips XSS via OWASP sanitizer, rejects javascript:/data: URLs, and extracts cited assets via AssetDirectoryPort")
    void shouldDeduplicateBySha256SanitizeXssRejectDangerousUrlsAndExtractCitedAssets() {
        AssetDirectoryPort stubDirectory = stubAssetDirectory();
        MarketNewsService service = new MarketNewsService(
            noOpRepository(),
            List.of(),
            stubDirectory,
            stubCurrencyPreference(),
            sanitizer,
            _ -> {},
            TransactionOperations.withoutTransaction(),
            FIXED_CLOCK
        );

        String canonicalUrl = "https://www.coindesk.com/markets/btc-nvda-petr4-update";
        List<RawNewsArticle> rawBatch = List.of(
            new RawNewsArticle(
                canonicalUrl,
                "<script>alert('xss')</script><img src=x onerror=alert(1)>Bitcoin e Nvidia lideram fluxo com $POPCAT",
                "<b>Petrobras</b> também ganha destaque na B3 diante de inflação global.<svg onload=alert(2)>",
                "CoinDesk <em>Global</em>",
                "pt-BR",
                FIXED_NOW.minusSeconds(600),
                List.of(NewsCategory.CRYPTO),
                List.of("BTC")
            ),
            // Exact duplicate URL must be dropped by SHA-256 url_hash
            new RawNewsArticle(
                canonicalUrl,
                "Duplicate headline for same canonical URL",
                "Should be deduplicated deterministically.",
                "CoinDesk",
                "en",
                FIXED_NOW.minusSeconds(300),
                List.of(NewsCategory.CRYPTO),
                List.of()
            ),
            // Dangerous URL schemes must be rejected
            new RawNewsArticle(
                "javascript:alert(1)",
                "Malicious javascript link",
                "Must be dropped.",
                "Evil",
                "en",
                FIXED_NOW,
                List.of(NewsCategory.CRYPTO),
                List.of()
            ),
            new RawNewsArticle(
                "data:text/html,<script>alert(1)</script>",
                "Malicious data URI",
                "Must be dropped.",
                "Evil",
                "en",
                FIXED_NOW,
                List.of(NewsCategory.CRYPTO),
                List.of()
            ),
            new RawNewsArticle(
                "http://insecure.example.com/news",
                "Insecure HTTP link",
                "Must be dropped.",
                "Insecure",
                "en",
                FIXED_NOW,
                List.of(NewsCategory.MACRO),
                List.of()
            )
        );

        List<MarketNewsItem> sanitized = service.sanitizeAndNormalizeArticles(rawBatch, FIXED_NOW);

        assertThat(sanitized).hasSize(1);
        MarketNewsItem item = sanitized.getFirst();
        assertThat(item.canonicalUrl()).isEqualTo(canonicalUrl);
        assertThat(item.urlHash())
            .hasSize(64)
            .isEqualTo(MarketNewsItem.computeUrlHash(canonicalUrl))
            .matches("^[0-9a-f]{64}$");
        assertThat(item.sourceHost()).isEqualTo("www.coindesk.com");
        assertThat(item.title())
            .doesNotContain("<script>", "alert(", "onerror", "<img")
            .contains("Bitcoin", "Nvidia", "$POPCAT");
        assertThat(item.summary())
            .doesNotContain("<b>", "<svg", "onload", "alert(")
            .contains("Petrobras", "inflação");
        assertThat(item.sourceName()).isEqualTo("CoinDesk Global");

        List<String> extractedSymbols = item.citedAssets().stream()
            .map(a -> a.assetSymbol().value())
            .toList();
        assertThat(extractedSymbols).containsExactlyInAnyOrder("BTC", "NVDA", "POPCAT", "PETR4");
        assertThat(item.categories())
            .contains(NewsCategory.CRYPTO, NewsCategory.STOCKS, NewsCategory.B3, NewsCategory.MACRO);
    }

    private SafeHttpClientPort noOpHttpClient() {
        return new SafeHttpClientPort() {
            @Override
            public HttpResponsePayload get(
                String sourceKey,
                URI targetUri,
                Map<String, String> headers,
                Duration readTimeout,
                int maxPayloadBytes
            ) {
                throw new UnsupportedOperationException("No HTTP call expected");
            }

            @Override
            public void assertAllowedExternalLink(String candidateUrl) {
                urlValidator.validateExternalLink(candidateUrl);
            }
        };
    }

    private AssetDirectoryPort stubAssetDirectory() {
        Map<String, AssetDirectoryPort.AssetDescriptor> catalog = Map.of(
            "BTC", new AssetDirectoryPort.AssetDescriptor(
                UUID.randomUUID(), AssetSymbol.of("BTC"), MarketType.CRYPTO, "Bitcoin",
                CurrencyCode.USD, Set.of(CurrencyCode.USD, CurrencyCode.BRL)
            ),
            "POPCAT", new AssetDirectoryPort.AssetDescriptor(
                UUID.randomUUID(), AssetSymbol.of("POPCAT"), MarketType.CRYPTO, "Popcat",
                CurrencyCode.USD, Set.of(CurrencyCode.USD)
            ),
            "NVDA", new AssetDirectoryPort.AssetDescriptor(
                UUID.randomUUID(), AssetSymbol.of("NVDA"), MarketType.US_STOCK, "NVIDIA Corp.",
                CurrencyCode.USD, Set.of(CurrencyCode.USD)
            ),
            "PETR4", new AssetDirectoryPort.AssetDescriptor(
                UUID.randomUUID(), AssetSymbol.of("PETR4"), MarketType.B3_STOCK, "Petrobras PN",
                CurrencyCode.BRL, Set.of(CurrencyCode.BRL)
            )
        );
        return new AssetDirectoryPort() {
            @Override
            public Optional<AssetDescriptor> findById(UUID assetId) {
                return Optional.empty();
            }

            @Override
            public Map<UUID, AssetDescriptor> findAllByIds(Collection<UUID> assetIds) {
                return Map.of();
            }

            @Override
            public Optional<AssetDescriptor> findBySymbolAndMarket(AssetSymbol symbol, MarketType marketType) {
                return Optional.ofNullable(catalog.get(symbol.value()))
                    .filter(d -> d.marketType() == marketType);
            }

            @Override
            public Optional<AssetDescriptor> findByAliasOrSymbol(String rawToken) {
                if (rawToken == null) {
                    return Optional.empty();
                }
                return Optional.ofNullable(catalog.get(rawToken.trim().toUpperCase(Locale.ROOT)));
            }

            @Override
            public AssetDescriptor findOrRegisterAsset(
                MarketType marketType,
                String symbol,
                String name,
                String externalProviderId
            ) {
                throw new UnsupportedOperationException();
            }
        };
    }

    private CurrencyPreferencePort stubCurrencyPreference() {
        return new CurrencyPreferencePort() {
            @Override
            public CurrencyCode currentPreferredCurrency() {
                return CurrencyCode.USD;
            }

            @Override
            public ZoneId currentDisplayZoneId() {
                return ZoneOffset.UTC;
            }

            @Override
            public void updatePreferredCurrency(CurrencyCode currency) {
            }

            @Override
            public QuotePairResolution resolveQuotePair(AssetSymbol symbol, MarketType marketType) {
                return resolveQuotePair(symbol, marketType, CurrencyCode.USD);
            }

            @Override
            public QuotePairResolution resolveQuotePair(
                AssetSymbol symbol,
                MarketType marketType,
                CurrencyCode requestedCurrency
            ) {
                CurrencyCode resolved = marketType == MarketType.B3_STOCK ? CurrencyCode.BRL : CurrencyCode.USD;
                return new QuotePairResolution(
                    symbol, marketType, requestedCurrency, resolved, symbol.value() + "/" + resolved.name(), false, null
                );
            }
        };
    }

    private NewsRepositoryPort noOpRepository() {
        return new NewsRepositoryPort() {
            @Override
            public NewsPageSlice findFiltered(String query, String symbol, NewsCategory category, int page, int size) {
                return new NewsPageSlice(List.of(), 0, 0);
            }

            @Override
            public Optional<MarketNewsItem> findById(UUID id) {
                return Optional.empty();
            }

            @Override
            public Set<String> findExistingUrlHashes(Collection<String> urlHashes) {
                return Set.of();
            }

            @Override
            public int saveAllNew(List<MarketNewsItem> items) {
                return 0;
            }

            @Override
            public long countAll() {
                return 0;
            }

            @Override
            public Optional<Instant> findLatestFetchedAt() {
                return Optional.empty();
            }
        };
    }
}
