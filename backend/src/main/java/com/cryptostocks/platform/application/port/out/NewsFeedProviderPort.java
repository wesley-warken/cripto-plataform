package com.cryptostocks.platform.application.port.out;

import com.cryptostocks.platform.domain.news.NewsCategory;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

public interface NewsFeedProviderPort {

    String providerKey();

    ProviderFetchResult fetchLatestArticles();

    record RawNewsArticle(
        String rawUrl,
        String rawTitle,
        String rawSummary,
        String sourceName,
        String language,
        Instant publishedAt,
        List<NewsCategory> hintCategories,
        List<String> hintSymbols
    ) {
        public RawNewsArticle {
            hintCategories = hintCategories == null ? List.of() : List.copyOf(hintCategories);
            hintSymbols = hintSymbols == null ? List.of() : List.copyOf(hintSymbols);
        }
    }

    record ProviderFetchResult(
        String providerKey,
        boolean available,
        boolean notModified,
        List<RawNewsArticle> articles,
        String detailMessage
    ) {
        public ProviderFetchResult {
            Objects.requireNonNull(providerKey, "providerKey must not be null");
            articles = articles == null ? List.of() : List.copyOf(articles);
        }

        public static ProviderFetchResult success(String providerKey, List<RawNewsArticle> articles) {
            return new ProviderFetchResult(providerKey, true, false, articles, null);
        }

        public static ProviderFetchResult notModified(String providerKey) {
            return new ProviderFetchResult(
                providerKey,
                true,
                true,
                List.of(),
                "Feed sem alterações desde a última consulta (HTTP 304)."
            );
        }

        public static ProviderFetchResult unavailable(String providerKey, String detailMessage) {
            return new ProviderFetchResult(providerKey, false, false, List.of(), detailMessage);
        }
    }
}
