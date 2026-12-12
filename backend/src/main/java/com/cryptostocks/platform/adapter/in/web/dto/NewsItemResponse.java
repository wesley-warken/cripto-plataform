package com.cryptostocks.platform.adapter.in.web.dto;

import com.cryptostocks.platform.application.port.in.QueryNewsUseCase.EnrichedNewsItem;
import com.cryptostocks.platform.domain.news.MarketNewsItem;
import com.cryptostocks.platform.domain.news.NewsCategory;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record NewsItemResponse(
    UUID id,
    String title,
    String summary,
    String sourceName,
    String sourceHost,
    String canonicalUrl,
    boolean externalSource,
    Instant publishedAt,
    List<NewsCategory> categories,
    List<NewsAssetMention> citedAssets
) {
    public static NewsItemResponse from(EnrichedNewsItem enriched) {
        MarketNewsItem item = enriched.item();
        List<NewsAssetMention> mentions = enriched.citedAssets().stream()
            .map(NewsAssetMention::from)
            .toList();
        return new NewsItemResponse(
            item.id(),
            item.title(),
            item.summary(),
            item.sourceName(),
            item.sourceHost(),
            item.canonicalUrl(),
            true,
            item.publishedAt(),
            item.categories(),
            mentions
        );
    }
}
