package com.cryptostocks.platform.adapter.out.persistence;

import com.cryptostocks.platform.application.port.out.NewsRepositoryPort;
import com.cryptostocks.platform.domain.news.CitedAsset;
import com.cryptostocks.platform.domain.news.MarketNewsItem;
import com.cryptostocks.platform.domain.news.NewsCategory;
import com.cryptostocks.shared.domain.AssetSymbol;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class NewsPersistenceAdapter implements NewsRepositoryPort {

    private final NewsItemJpaRepository repository;

    public NewsPersistenceAdapter(NewsItemJpaRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository must not be null");
    }

    @Override
    @Transactional(readOnly = true)
    public NewsPageSlice findFiltered(
        String query,
        String symbol,
        NewsCategory category,
        int page,
        int size
    ) {
        String normalizedQuery = (query == null || query.isBlank()) ? "" : query.trim();
        String normalizedSymbol = (symbol == null || symbol.isBlank()) ? "" : symbol.trim().toUpperCase(Locale.ROOT);
        String normalizedCategory = category == null ? "" : category.name();

        Page<NewsItemJpaEntity> pageResult = repository.findFilteredPage(
            normalizedQuery,
            normalizedSymbol,
            normalizedCategory,
            PageRequest.of(page, size)
        );

        List<NewsItemJpaEntity> pageContent = pageResult.getContent();
        if (pageContent.isEmpty()) {
            return new NewsPageSlice(List.of(), pageResult.getTotalElements(), pageResult.getTotalPages());
        }

        List<UUID> orderedIds = pageContent.stream().map(NewsItemJpaEntity::getId).toList();
        Map<UUID, NewsItemJpaEntity> hydratedById = new LinkedHashMap<>();
        for (NewsItemJpaEntity hydrated : repository.findAllWithMentionsByIdIn(orderedIds)) {
            hydratedById.put(hydrated.getId(), hydrated);
        }

        List<MarketNewsItem> domainItems = new ArrayList<>(orderedIds.size());
        for (UUID id : orderedIds) {
            NewsItemJpaEntity entity = hydratedById.get(id);
            if (entity != null) {
                domainItems.add(toDomain(entity));
            }
        }
        return new NewsPageSlice(domainItems, pageResult.getTotalElements(), pageResult.getTotalPages());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<MarketNewsItem> findById(UUID id) {
        if (id == null) {
            return Optional.empty();
        }
        return repository.findByIdWithMentions(id).map(this::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Set<String> findExistingUrlHashes(Collection<String> urlHashes) {
        if (urlHashes == null || urlHashes.isEmpty()) {
            return Set.of();
        }
        Set<String> normalized = new HashSet<>();
        for (String existing : repository.findExistingUrlHashes(urlHashes)) {
            if (existing != null) {
                normalized.add(existing.trim().toLowerCase(Locale.ROOT));
            }
        }
        return Set.copyOf(normalized);
    }

    @Override
    @Transactional
    public int saveAllNew(List<MarketNewsItem> items) {
        if (items == null || items.isEmpty()) {
            return 0;
        }
        List<String> incomingHashes = items.stream()
            .map(MarketNewsItem::urlHash)
            .distinct()
            .toList();
        Set<String> existingHashes = new HashSet<>(findExistingUrlHashes(incomingHashes));

        List<NewsItemJpaEntity> toPersist = new ArrayList<>();
        for (MarketNewsItem item : items) {
            if (existingHashes.add(item.urlHash())) {
                toPersist.add(toEntity(item));
            }
        }
        if (toPersist.isEmpty()) {
            return 0;
        }
        repository.saveAllAndFlush(toPersist);
        return toPersist.size();
    }

    @Override
    @Transactional(readOnly = true)
    public long countAll() {
        return repository.count();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Instant> findLatestFetchedAt() {
        return repository.findLatestFetchedAt();
    }

    private NewsItemJpaEntity toEntity(MarketNewsItem item) {
        String[] categoryArray = item.categories().stream()
            .map(Enum::name)
            .toArray(String[]::new);

        NewsItemJpaEntity entity = new NewsItemJpaEntity(
            item.id(),
            item.canonicalUrl(),
            item.urlHash(),
            item.title(),
            item.summary(),
            item.sourceName(),
            item.sourceHost(),
            categoryArray,
            item.language(),
            item.publishedAt(),
            item.fetchedAt()
        );

        for (CitedAsset cited : item.citedAssets()) {
            entity.addAssetMention(new NewsAssetMentionJpaEntity(
                entity,
                cited.assetSymbol().value(),
                cited.marketType(),
                cited.displayLabel()
            ));
        }
        return entity;
    }

    private MarketNewsItem toDomain(NewsItemJpaEntity entity) {
        List<NewsCategory> categories = entity.getCategories() == null
            ? List.of(NewsCategory.MACRO)
            : Arrays.stream(entity.getCategories())
                .filter(Objects::nonNull)
                .map(raw -> {
                    try {
                        return NewsCategory.valueOf(raw.trim().toUpperCase(Locale.ROOT));
                    } catch (IllegalArgumentException ex) {
                        return null;
                    }
                })
                .filter(Objects::nonNull)
                .toList();

        List<CitedAsset> citedAssets = entity.getAssetMentions() == null
            ? List.of()
            : entity.getAssetMentions().stream()
                .map(m -> new CitedAsset(
                    AssetSymbol.of(m.getAssetSymbol()),
                    m.getMarketType(),
                    m.getDisplayLabel()
                ))
                .toList();

        return new MarketNewsItem(
            entity.getId(),
            entity.getCanonicalUrl(),
            entity.getUrlHash() != null ? entity.getUrlHash().trim().toLowerCase(Locale.ROOT) : "",
            entity.getTitle(),
            entity.getSummary(),
            entity.getSourceName(),
            entity.getSourceHost(),
            categories,
            entity.getLanguage(),
            entity.getPublishedAt(),
            entity.getFetchedAt(),
            citedAssets
        );
    }
}
