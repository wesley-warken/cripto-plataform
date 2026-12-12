package com.cryptostocks.platform.application.port.in;

import com.cryptostocks.platform.domain.news.CitedAsset;
import com.cryptostocks.platform.domain.news.MarketNewsItem;
import com.cryptostocks.platform.domain.news.NewsCategory;
import com.cryptostocks.shared.domain.PageResult;
import com.cryptostocks.shared.domain.QuotePairResolution;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public interface QueryNewsUseCase {

    NewsFeedPage listNews(NewsQuery query);

    EnrichedNewsItem getNewsById(UUID id);

    NewsRefreshOutcome refreshNews();

    record NewsQuery(
        String q,
        String symbol,
        NewsCategory category,
        int page,
        int size
    ) {
        public NewsQuery {
            if (page < 0) {
                throw new IllegalArgumentException("page must be >= 0");
            }
            if (size < 1 || size > 250) {
                throw new IllegalArgumentException("size must be between 1 and 250");
            }
        }
    }

    record CitedAssetNavigation(
        CitedAsset asset,
        QuotePairResolution quoteResolution
    ) {
        public CitedAssetNavigation {
            Objects.requireNonNull(asset, "asset must not be null");
            Objects.requireNonNull(quoteResolution, "quoteResolution must not be null");
        }
    }

    record EnrichedNewsItem(
        MarketNewsItem item,
        List<CitedAssetNavigation> citedAssets
    ) {
        public EnrichedNewsItem {
            Objects.requireNonNull(item, "item must not be null");
            citedAssets = citedAssets == null ? List.of() : List.copyOf(citedAssets);
        }
    }

    record NewsFeedPage(
        PageResult<EnrichedNewsItem> pageResult,
        String staleNoticePtBr,
        String nonAdvisoryNotice
    ) {
        public NewsFeedPage {
            Objects.requireNonNull(pageResult, "pageResult must not be null");
            Objects.requireNonNull(nonAdvisoryNotice, "nonAdvisoryNotice must not be null");
        }
    }

    record NewsRefreshOutcome(
        boolean refreshed,
        int newlyIngestedCount,
        Instant asOf,
        boolean stale,
        String messagePtBr
    ) {
        public NewsRefreshOutcome {
            if (newlyIngestedCount < 0) {
                throw new IllegalArgumentException("newlyIngestedCount must be >= 0");
            }
            Objects.requireNonNull(asOf, "asOf must not be null");
            Objects.requireNonNull(messagePtBr, "messagePtBr must not be null");
        }
    }
}
