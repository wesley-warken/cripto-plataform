package com.cryptostocks.platform.application.port.out;

import com.cryptostocks.platform.domain.news.MarketNewsItem;
import com.cryptostocks.platform.domain.news.NewsCategory;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface NewsRepositoryPort {

    NewsPageSlice findFiltered(
        String query,
        String symbol,
        NewsCategory category,
        int page,
        int size
    );

    Optional<MarketNewsItem> findById(UUID id);

    Set<String> findExistingUrlHashes(Collection<String> urlHashes);

    int saveAllNew(List<MarketNewsItem> items);

    long countAll();

    Optional<Instant> findLatestFetchedAt();

    record NewsPageSlice(
        List<MarketNewsItem> items,
        long totalElements,
        int totalPages
    ) {
        public NewsPageSlice {
            items = items == null ? List.of() : List.copyOf(items);
        }
    }
}
