package com.cryptostocks.platform.domain.social;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public record SocialInfluencer(
    UUID id,
    UUID signalId,
    String assetSymbol,
    String sourceNetwork,
    String profileHandle,
    String displayName,
    String profileUrl,
    long followerCount,
    long interactionTotal,
    int mentionCount,
    BigDecimal relevanceScore,
    Instant capturedAt
) {
    public SocialInfluencer {
        Objects.requireNonNull(assetSymbol, "assetSymbol must not be null");
        assetSymbol = assetSymbol.trim().toUpperCase(Locale.ROOT);
        if (assetSymbol.isBlank() || assetSymbol.length() > 24) {
            throw new IllegalArgumentException("assetSymbol must be 1..24 chars");
        }
        Objects.requireNonNull(sourceNetwork, "sourceNetwork must not be null");
        if (sourceNetwork.isBlank() || sourceNetwork.length() > 32) {
            throw new IllegalArgumentException("sourceNetwork must be 1..32 chars");
        }
        Objects.requireNonNull(profileHandle, "profileHandle must not be null");
        if (profileHandle.isBlank() || profileHandle.length() > 120) {
            throw new IllegalArgumentException("profileHandle must be 1..120 chars");
        }
        Objects.requireNonNull(displayName, "displayName must not be null");
        if (displayName.isBlank() || displayName.length() > 160) {
            throw new IllegalArgumentException("displayName must be 1..160 chars");
        }
        Objects.requireNonNull(profileUrl, "profileUrl must not be null");
        if (!profileUrl.startsWith("https://") || profileUrl.length() > 500) {
            throw new IllegalArgumentException("profileUrl must start with https:// and be <= 500 chars");
        }
        if (followerCount < 0) {
            throw new IllegalArgumentException("followerCount must be >= 0");
        }
        if (interactionTotal < 0) {
            throw new IllegalArgumentException("interactionTotal must be >= 0");
        }
        if (mentionCount < 1) {
            throw new IllegalArgumentException("mentionCount must be >= 1");
        }
        Objects.requireNonNull(relevanceScore, "relevanceScore must not be null");
        if (relevanceScore.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("relevanceScore must be >= 0");
        }
        relevanceScore = relevanceScore.setScale(4, RoundingMode.HALF_EVEN);
        Objects.requireNonNull(capturedAt, "capturedAt must not be null");
    }
}
