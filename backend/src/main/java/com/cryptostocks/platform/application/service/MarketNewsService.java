package com.cryptostocks.platform.application.service;

import com.cryptostocks.platform.application.port.in.QueryNewsUseCase;
import com.cryptostocks.platform.application.port.out.NewsFeedProviderPort;
import com.cryptostocks.platform.application.port.out.NewsFeedProviderPort.ProviderFetchResult;
import com.cryptostocks.platform.application.port.out.NewsFeedProviderPort.RawNewsArticle;
import com.cryptostocks.platform.application.port.out.NewsRepositoryPort;
import com.cryptostocks.platform.application.port.out.NewsRepositoryPort.NewsPageSlice;
import com.cryptostocks.platform.domain.news.CitedAsset;
import com.cryptostocks.platform.domain.news.MarketNewsItem;
import com.cryptostocks.platform.domain.news.NewsAssetMentionExtractor;
import com.cryptostocks.platform.domain.news.NewsAssetMentionExtractor.AssetMatch;
import com.cryptostocks.platform.domain.news.NewsCategory;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.DataFreshnessStatus;
import com.cryptostocks.shared.domain.PageResult;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import com.cryptostocks.shared.domain.QuotePairResolution;
import com.cryptostocks.shared.event.NewsCycleCompletedEvent;
import com.cryptostocks.shared.port.AssetDirectoryPort;
import com.cryptostocks.shared.port.CurrencyPreferencePort;
import com.cryptostocks.shared.port.TextSanitizerPort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Application service for the curated Market News Hub (Monitor -> Notícias).
 * Enforces strict separation between outbound HTTP collection (outside transactions)
 * and short database write transactions (persistence + Spring Modulith Outbox event).
 */
@Service
public class MarketNewsService implements QueryNewsUseCase {

    private static final Logger log = LoggerFactory.getLogger(MarketNewsService.class);
    private static final Duration STALE_THRESHOLD = Duration.ofMinutes(45);

    private final NewsRepositoryPort newsRepository;
    private final List<NewsFeedProviderPort> feedProviders;
    private final AssetDirectoryPort assetDirectory;
    private final CurrencyPreferencePort currencyPreference;
    private final TextSanitizerPort textSanitizer;
    private final ApplicationEventPublisher eventPublisher;
    private final TransactionOperations transactionOperations;
    private final Clock clock;
    private final AtomicReference<RefreshTelemetry> telemetry = new AtomicReference<>(RefreshTelemetry.INITIAL);

    public MarketNewsService(
        NewsRepositoryPort newsRepository,
        List<NewsFeedProviderPort> feedProviders,
        AssetDirectoryPort assetDirectory,
        CurrencyPreferencePort currencyPreference,
        TextSanitizerPort textSanitizer,
        ApplicationEventPublisher eventPublisher,
        TransactionOperations transactionOperations,
        Clock clock
    ) {
        this.newsRepository = Objects.requireNonNull(newsRepository, "newsRepository must not be null");
        this.feedProviders = feedProviders == null ? List.of() : List.copyOf(feedProviders);
        this.assetDirectory = Objects.requireNonNull(assetDirectory, "assetDirectory must not be null");
        this.currencyPreference = Objects.requireNonNull(currencyPreference, "currencyPreference must not be null");
        this.textSanitizer = Objects.requireNonNull(textSanitizer, "textSanitizer must not be null");
        this.eventPublisher = Objects.requireNonNull(eventPublisher, "eventPublisher must not be null");
        this.transactionOperations = Objects.requireNonNull(transactionOperations, "transactionOperations must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    @Override
    @Transactional(readOnly = true)
    public NewsFeedPage listNews(NewsQuery query) {
        Objects.requireNonNull(query, "query must not be null");
        CurrencyCode preferredCurrency = currencyPreference.currentPreferredCurrency();
        if (preferredCurrency == null) {
            preferredCurrency = CurrencyCode.USD;
        }

        NewsPageSlice slice = newsRepository.findFiltered(
            query.q(),
            query.symbol(),
            query.category(),
            query.page(),
            query.size()
        );

        CurrencyCode resolvedPreferred = preferredCurrency;
        List<EnrichedNewsItem> enrichedItems = slice.items().stream()
            .map(item -> enrichItem(item, resolvedPreferred))
            .toList();

        Instant now = Instant.now(clock);
        Optional<Instant> latestFetched = newsRepository.findLatestFetchedAt();
        FreshnessEvaluation freshness = evaluateFreshness(latestFetched, now);

        PageResult<EnrichedNewsItem> pageResult = new PageResult<>(
            enrichedItems,
            query.page(),
            query.size(),
            slice.totalElements(),
            slice.totalPages(),
            freshness.asOf(),
            freshness.stale(),
            freshness.dataStatus(),
            resolvedPreferred
        );

        return new NewsFeedPage(
            pageResult,
            freshness.staleNoticePtBr(),
            MarketNewsItem.NON_ADVISORY_NOTICE
        );
    }

    @Override
    @Transactional(readOnly = true)
    public EnrichedNewsItem getNewsById(UUID id) {
        Objects.requireNonNull(id, "id must not be null");
        MarketNewsItem item = newsRepository.findById(id)
            .orElseThrow(() -> new PlatformException(
                ErrorCode.RESOURCE_NOT_FOUND,
                404,
                "Notícia Não Encontrada",
                "A notícia solicitada não foi encontrada no catálogo atual."
            ));
        CurrencyCode preferredCurrency = currencyPreference.currentPreferredCurrency();
        return enrichItem(item, preferredCurrency != null ? preferredCurrency : CurrencyCode.USD);
    }

    /**
     * Fetches macro & crypto feeds strictly OUTSIDE any database transaction, then persists
     * deduplicated sanitized articles and emits NewsCycleCompletedEvent inside a short transaction.
     */
    @Override
    public NewsRefreshOutcome refreshNews() {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException(
                "MarketNewsService.refreshNews() MUST NOT execute inside an active database transaction");
        }

        Instant now = Instant.now(clock);
        List<RawNewsArticle> rawArticles = new ArrayList<>();
        int availableProviders = 0;
        int unavailableProviders = 0;

        for (NewsFeedProviderPort provider : feedProviders) {
            try {
                ProviderFetchResult result = provider.fetchLatestArticles();
                if (result != null && result.available()) {
                    availableProviders++;
                    rawArticles.addAll(result.articles());
                } else {
                    unavailableProviders++;
                    log.warn(
                        "News provider {} unavailable during refresh: {}",
                        textSanitizer.sanitizeForLog(provider.providerKey()),
                        textSanitizer.sanitizeForLog(result != null ? result.detailMessage() : "empty result")
                    );
                }
            } catch (RuntimeException ex) {
                unavailableProviders++;
                log.warn(
                    "News provider {} threw exception during refresh: {}",
                    textSanitizer.sanitizeForLog(provider.providerKey()),
                    textSanitizer.sanitizeForLog(ex.getMessage())
                );
            }
        }

        if (availableProviders == 0) {
            telemetry.set(new RefreshTelemetry(true, false, now));
            Instant preservedAsOf = newsRepository.findLatestFetchedAt().orElse(now);
            return new NewsRefreshOutcome(
                false,
                0,
                preservedAsOf,
                true,
                "Provedores de notícias temporariamente indisponíveis; as publicações previamente carregadas foram preservadas."
            );
        }

        List<MarketNewsItem> normalizedItems = sanitizeAndNormalizeArticles(rawArticles, now);

        Integer ingested = transactionOperations.execute(_ -> {
            int savedCount = newsRepository.saveAllNew(normalizedItems);
            long totalCatalog = newsRepository.countAll();
            int safeCatalogSize = (int) Math.min(totalCatalog, Integer.MAX_VALUE);
            eventPublisher.publishEvent(new NewsCycleCompletedEvent(savedCount, safeCatalogSize, now));
            return savedCount;
        });
        int newlyIngested = ingested != null ? ingested : 0;

        boolean partialFailure = unavailableProviders > 0;
        telemetry.set(new RefreshTelemetry(false, partialFailure, now));

        String messagePtBr = partialFailure
            ? "Feed atualizado parcialmente (" + newlyIngested + " nova(s) notícia(s)); algumas fontes externas seguem indisponíveis."
            : (newlyIngested > 0
                ? "Feed de notícias atualizado com " + newlyIngested + " nova(s) publicação(ões)."
                : "Feed de notícias já está atualizado com as publicações mais recentes.");

        return new NewsRefreshOutcome(
            true,
            newlyIngested,
            now,
            false,
            messagePtBr
        );
    }

    /**
     * Sanitizes raw feed articles with OWASP HTML sanitizer, enforces https:// URLs,
     * deduplicates deterministically by SHA-256 url_hash, and extracts cited assets via AssetDirectoryPort.
     */
    public List<MarketNewsItem> sanitizeAndNormalizeArticles(List<RawNewsArticle> rawArticles, Instant fetchedAt) {
        if (rawArticles == null || rawArticles.isEmpty()) {
            return List.of();
        }
        Instant effectiveFetchedAt = fetchedAt != null ? fetchedAt : Instant.now(clock);
        Set<String> seenHashes = new HashSet<>();
        Map<String, Optional<AssetMatch>> assetLookupCache = new HashMap<>();

        NewsAssetMentionExtractor.AssetLookup cachedLookup = rawToken -> {
            String key = rawToken.trim().toUpperCase(Locale.ROOT);
            return assetLookupCache.computeIfAbsent(key, k ->
                assetDirectory.findByAliasOrSymbol(k)
                    .map(desc -> new AssetMatch(desc.symbol(), desc.marketType(), desc.displayName()))
            );
        };

        List<MarketNewsItem> prepared = new ArrayList<>();
        for (RawNewsArticle raw : rawArticles) {
            if (raw == null) {
                continue;
            }
            String canonicalUrl;
            try {
                canonicalUrl = textSanitizer.sanitizeExternalHttpsUrl(raw.rawUrl());
                if (canonicalUrl.length() > MarketNewsItem.MAX_CANONICAL_URL_LENGTH) {
                    continue;
                }
            } catch (RuntimeException ex) {
                log.debug("Skipping news article with invalid/unsafe URL: {}", textSanitizer.sanitizeForLog(ex.getMessage()));
                continue;
            }

            String urlHash = MarketNewsItem.computeUrlHash(canonicalUrl);
            if (!seenHashes.add(urlHash)) {
                continue;
            }

            String cleanTitle = textSanitizer.toStrictPlainText(raw.rawTitle(), MarketNewsItem.MAX_TITLE_LENGTH);
            if (cleanTitle.isBlank()) {
                continue;
            }
            String cleanSummary = textSanitizer.toStrictPlainText(raw.rawSummary(), MarketNewsItem.MAX_SUMMARY_LENGTH);
            if (cleanSummary.isBlank()) {
                cleanSummary = cleanTitle;
            }
            String cleanSourceName = textSanitizer.toStrictPlainText(raw.sourceName(), MarketNewsItem.MAX_SOURCE_NAME_LENGTH);
            if (cleanSourceName.isBlank()) {
                cleanSourceName = MarketNewsItem.extractSourceHost(canonicalUrl);
            }

            String cleanLanguage = (raw.language() == null || raw.language().isBlank())
                ? "en"
                : textSanitizer.toStrictPlainText(raw.language(), MarketNewsItem.MAX_LANGUAGE_LENGTH);
            if (cleanLanguage.isBlank()) {
                cleanLanguage = "en";
            }

            Instant publishedAt = raw.publishedAt() != null ? raw.publishedAt() : effectiveFetchedAt;
            if (publishedAt.isAfter(effectiveFetchedAt.plus(Duration.ofMinutes(5)))) {
                publishedAt = effectiveFetchedAt;
            }

            List<CitedAsset> citedAssets = NewsAssetMentionExtractor.extractCitedAssets(
                cleanTitle,
                cleanSummary,
                raw.hintSymbols(),
                cachedLookup
            );
            List<NewsCategory> categories = NewsAssetMentionExtractor.classifyCategories(
                cleanTitle,
                cleanSummary,
                raw.hintCategories(),
                citedAssets
            );

            prepared.add(MarketNewsItem.create(
                canonicalUrl,
                cleanTitle,
                cleanSummary,
                cleanSourceName,
                categories,
                cleanLanguage,
                publishedAt,
                effectiveFetchedAt,
                citedAssets
            ));
        }
        return List.copyOf(prepared);
    }

    private EnrichedNewsItem enrichItem(MarketNewsItem item, CurrencyCode preferredCurrency) {
        List<CitedAssetNavigation> navigations = item.citedAssets().stream()
            .map(asset -> {
                QuotePairResolution resolution = currencyPreference.resolveQuotePair(
                    asset.assetSymbol(),
                    asset.marketType(),
                    preferredCurrency
                );
                return new CitedAssetNavigation(asset, resolution);
            })
            .toList();
        return new EnrichedNewsItem(item, navigations);
    }

    private FreshnessEvaluation evaluateFreshness(Optional<Instant> latestFetched, Instant now) {
        RefreshTelemetry current = telemetry.get();
        if (latestFetched.isEmpty()) {
            if (current.allProvidersUnavailable()) {
                return new FreshnessEvaluation(
                    now,
                    true,
                    DataFreshnessStatus.UNAVAILABLE,
                    "Provedores de notícias temporariamente indisponíveis. Clique em Atualizar para tentar novamente."
                );
            }
            return new FreshnessEvaluation(now, false, DataFreshnessStatus.FRESH, null);
        }

        Instant asOf = latestFetched.get();
        boolean ageStale = Duration.between(asOf, now).compareTo(STALE_THRESHOLD) > 0;

        if (current.allProvidersUnavailable()) {
            return new FreshnessEvaluation(
                asOf,
                true,
                DataFreshnessStatus.STALE,
                "Provedores de notícias temporariamente indisponíveis; exibindo as últimas publicações carregadas com opção de atualização manual."
            );
        }
        if (current.partialFailure()) {
            return new FreshnessEvaluation(
                asOf,
                ageStale,
                ageStale ? DataFreshnessStatus.STALE : DataFreshnessStatus.PARTIAL,
                "Parte das fontes de notícias está temporariamente indisponível; exibindo publicações carregadas com opção de atualização manual."
            );
        }
        if (ageStale) {
            return new FreshnessEvaluation(
                asOf,
                true,
                DataFreshnessStatus.STALE,
                "O feed de notícias pode estar defasado; utilize Atualizar para buscar novas publicações."
            );
        }
        return new FreshnessEvaluation(asOf, false, DataFreshnessStatus.FRESH, null);
    }

    private record RefreshTelemetry(
        boolean allProvidersUnavailable,
        boolean partialFailure,
        Instant lastAttemptAt
    ) {
        static final RefreshTelemetry INITIAL = new RefreshTelemetry(false, false, null);
    }

    private record FreshnessEvaluation(
        Instant asOf,
        boolean stale,
        DataFreshnessStatus dataStatus,
        String staleNoticePtBr
    ) {}
}
