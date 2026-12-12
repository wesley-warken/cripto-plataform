package com.cryptostocks.platform.domain.news;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Pure domain representation of a curated market news article mapped to pl_news_item
 * and its cited assets in pl_news_asset_mention.
 */
public record MarketNewsItem(
    UUID id,
    String canonicalUrl,
    String urlHash,
    String title,
    String summary,
    String sourceName,
    String sourceHost,
    List<NewsCategory> categories,
    String language,
    Instant publishedAt,
    Instant fetchedAt,
    List<CitedAsset> citedAssets
) {
    public static final int MAX_CANONICAL_URL_LENGTH = 1000;
    public static final int MAX_TITLE_LENGTH = 300;
    public static final int MAX_SUMMARY_LENGTH = 1500;
    public static final int MAX_SOURCE_NAME_LENGTH = 100;
    public static final int MAX_SOURCE_HOST_LENGTH = 255;
    public static final int MAX_LANGUAGE_LENGTH = 10;

    public static final String NON_ADVISORY_NOTICE =
        "Conteúdo estritamente informativo e de apoio à decisão autônoma. "
            + "Notícias de mercado não constituem recomendação de compra, venda ou alocação financeira.";

    public MarketNewsItem {
        Objects.requireNonNull(id, "id must not be null");
        canonicalUrl = requireValidHttpsUrl(canonicalUrl);
        urlHash = validateUrlHash(urlHash);
        title = requireBoundedNonBlank(title, "title", MAX_TITLE_LENGTH);
        summary = normalizeBounded(summary, MAX_SUMMARY_LENGTH);
        sourceName = requireBoundedNonBlank(sourceName, "sourceName", MAX_SOURCE_NAME_LENGTH);
        sourceHost = requireBoundedNonBlank(sourceHost, "sourceHost", MAX_SOURCE_HOST_LENGTH).toLowerCase(Locale.ROOT);

        Set<NewsCategory> uniqueCategories = new LinkedHashSet<>();
        if (categories != null) {
            for (NewsCategory category : categories) {
                if (category != null) {
                    uniqueCategories.add(category);
                }
            }
        }
        if (uniqueCategories.isEmpty()) {
            uniqueCategories.add(NewsCategory.MACRO);
        }
        categories = List.copyOf(uniqueCategories);

        String lang = (language == null || language.isBlank()) ? "en" : language.trim();
        if (lang.length() > MAX_LANGUAGE_LENGTH) {
            lang = lang.substring(0, MAX_LANGUAGE_LENGTH).trim();
        }
        language = lang;

        Objects.requireNonNull(publishedAt, "publishedAt must not be null");
        Objects.requireNonNull(fetchedAt, "fetchedAt must not be null");

        Map<String, CitedAsset> uniqueMentions = new LinkedHashMap<>();
        if (citedAssets != null) {
            for (CitedAsset asset : citedAssets) {
                if (asset != null) {
                    String key = asset.assetSymbol().value() + "|" + asset.marketType().name();
                    uniqueMentions.putIfAbsent(key, asset);
                }
            }
        }
        citedAssets = List.copyOf(uniqueMentions.values());
    }

    public static MarketNewsItem create(
        String canonicalUrl,
        String title,
        String summary,
        String sourceName,
        List<NewsCategory> categories,
        String language,
        Instant publishedAt,
        Instant fetchedAt,
        List<CitedAsset> citedAssets
    ) {
        String normalizedUrl = requireValidHttpsUrl(canonicalUrl);
        String hash = computeUrlHash(normalizedUrl);
        String host = extractSourceHost(normalizedUrl);
        return new MarketNewsItem(
            UUID.randomUUID(),
            normalizedUrl,
            hash,
            title,
            summary,
            sourceName,
            host,
            categories,
            language,
            publishedAt,
            fetchedAt,
            citedAssets
        );
    }

    public static String computeUrlHash(String canonicalUrl) {
        String normalized = requireValidHttpsUrl(canonicalUrl);
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(normalized.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }

    public static String extractSourceHost(String canonicalUrl) {
        URI uri = URI.create(requireValidHttpsUrl(canonicalUrl));
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("canonicalUrl must contain a valid host");
        }
        String normalized = host.toLowerCase(Locale.ROOT);
        return normalized.length() > MAX_SOURCE_HOST_LENGTH
            ? normalized.substring(0, MAX_SOURCE_HOST_LENGTH)
            : normalized;
    }

    private static String requireValidHttpsUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new IllegalArgumentException("canonicalUrl must not be blank");
        }
        String trimmed = rawUrl.trim();
        if (!trimmed.startsWith("https://")) {
            throw new IllegalArgumentException("canonicalUrl must start with https://");
        }
        if (trimmed.length() > MAX_CANONICAL_URL_LENGTH) {
            throw new IllegalArgumentException("canonicalUrl exceeds maximum length of " + MAX_CANONICAL_URL_LENGTH);
        }
        return trimmed;
    }

    private static String validateUrlHash(String rawHash) {
        if (rawHash == null) {
            throw new IllegalArgumentException("urlHash must not be null");
        }
        String normalized = rawHash.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() != 64 || !normalized.matches("^[0-9a-f]{64}$")) {
            throw new IllegalArgumentException("urlHash must be a 64-character lowercase SHA-256 hex digest");
        }
        return normalized;
    }

    private static String requireBoundedNonBlank(String value, String fieldName, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        String trimmed = value.trim();
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength).trim() : trimmed;
    }

    private static String normalizeBounded(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength).trim() : trimmed;
    }
}
