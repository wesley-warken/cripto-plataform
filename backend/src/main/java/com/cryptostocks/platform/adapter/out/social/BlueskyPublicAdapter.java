package com.cryptostocks.platform.adapter.out.social;

import com.cryptostocks.platform.application.port.out.SocialFeedProviderPort;
import com.cryptostocks.platform.domain.social.SocialSourceAvailabilityStatus;
import com.cryptostocks.platform.domain.social.SocialSourceStatus;
import com.cryptostocks.platform.domain.social.SocialSourceTier;
import com.cryptostocks.shared.port.SafeHttpClientPort;
import com.cryptostocks.shared.port.TextSanitizerPort;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Free public Bluesky AppView adapter (30-minute consolidated social cadence).
 * Uses SafeHttpClientPort strictly outside @Transactional boundaries.
 */
@Component
public class BlueskyPublicAdapter implements SocialFeedProviderPort {

    public static final String SOURCE_CODE = "BLUESKY_PUBLIC";
    private static final String DISPLAY_NAME = "Bluesky (Público)";
    private static final String SEARCH_BASE_URL =
        "https://public.api.bsky.app/xrpc/app.bsky.feed.searchPosts?limit=20&sort=top&q=";
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(8);
    private static final Duration CADENCE = Duration.ofMinutes(30);
    private static final int MAX_PAYLOAD_BYTES = 1024 * 1024;

    private static final Logger log = LoggerFactory.getLogger(BlueskyPublicAdapter.class);

    private static final Map<String, String> TRACKED_ASSETS = buildTrackedAssets();

    private final SafeHttpClientPort safeHttpClient;
    private final JsonMapper jsonMapper;
    private final TextSanitizerPort textSanitizer;

    public BlueskyPublicAdapter(
        SafeHttpClientPort safeHttpClient,
        JsonMapper jsonMapper,
        TextSanitizerPort textSanitizer
    ) {
        this.safeHttpClient = Objects.requireNonNull(safeHttpClient, "safeHttpClient must not be null");
        this.jsonMapper = Objects.requireNonNull(jsonMapper, "jsonMapper must not be null");
        this.textSanitizer = Objects.requireNonNull(textSanitizer, "textSanitizer must not be null");
    }

    @Override
    public String sourceCode() {
        return SOURCE_CODE;
    }

    @Override
    public String displayName() {
        return DISPLAY_NAME;
    }

    @Override
    public SocialSourceTier sourceTier() {
        return SocialSourceTier.FREE_PUBLIC;
    }

    @Override
    public SocialFeedFetchResult fetchSnapshot(Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        List<RawAssetSocialMetrics> collected = new ArrayList<>();
        int successfulQueries = 0;
        SocialSourceAvailabilityStatus failureStatus = null;
        String failureNotice = null;

        for (Map.Entry<String, String> entry : TRACKED_ASSETS.entrySet()) {
            String symbol = entry.getKey();
            String assetName = entry.getValue();
            String query = "$" + symbol + " crypto";
            URI uri = URI.create(SEARCH_BASE_URL + URLEncoder.encode(query, StandardCharsets.UTF_8));

            try {
                SafeHttpClientPort.HttpResponsePayload response = safeHttpClient.get(
                    SOURCE_CODE,
                    uri,
                    Map.of("Accept", "application/json"),
                    READ_TIMEOUT,
                    MAX_PAYLOAD_BYTES
                );

                int status = response.statusCode();
                if (status == 403 || status == 451) {
                    failureStatus = SocialSourceAvailabilityStatus.UNAVAILABLE_REGIONAL;
                    failureNotice = "Bluesky retornou restrição regional ou acesso negado (HTTP " + status
                        + "). Tentaremos novamente no próximo ciclo.";
                    break;
                }
                if (status == 429) {
                    failureStatus = SocialSourceAvailabilityStatus.RATE_LIMITED;
                    failureNotice = "Limite temporário de requisições da API pública do Bluesky atingido. "
                        + "Os dados anteriores foram preservados até a próxima janela.";
                    break;
                }
                if (status != 200) {
                    failureStatus = SocialSourceAvailabilityStatus.DEGRADED;
                    failureNotice = "API pública do Bluesky respondeu com status HTTP " + status + ".";
                    continue;
                }

                successfulQueries++;
                RawAssetSocialMetrics metrics = parseSearchResponse(symbol, assetName, response.body());
                if (metrics != null) {
                    collected.add(metrics);
                }
            } catch (RuntimeException ex) {
                log.warn("Bluesky query failed for {}: {}",
                    textSanitizer.sanitizeForLog(symbol),
                    textSanitizer.sanitizeForLog(ex.getMessage()));
                if (failureStatus == null) {
                    failureStatus = SocialSourceAvailabilityStatus.DEGRADED;
                    failureNotice = "Não foi possível consultar a API pública do Bluesky no momento. "
                        + "Exibindo a última leitura válida quando disponível.";
                }
            }
        }

        if (successfulQueries > 0) {
            boolean partialDegradation = failureStatus != null;
            SocialSourceStatus sourceStatus = new SocialSourceStatus(
                SOURCE_CODE,
                DISPLAY_NAME,
                SocialSourceTier.FREE_PUBLIC,
                partialDegradation ? failureStatus : SocialSourceAvailabilityStatus.OPERATIONAL,
                partialDegradation,
                partialDegradation ? failureNotice : null,
                now,
                now,
                now.plus(CADENCE),
                now
            );
            return new SocialFeedFetchResult(sourceStatus, List.copyOf(collected));
        }

        SocialSourceAvailabilityStatus finalStatus =
            failureStatus != null ? failureStatus : SocialSourceAvailabilityStatus.DEGRADED;
        String finalNotice = failureNotice != null
            ? failureNotice
            : "A fonte Bluesky (Público) está temporariamente indisponível.";
        SocialSourceStatus degradedStatus = new SocialSourceStatus(
            SOURCE_CODE,
            DISPLAY_NAME,
            SocialSourceTier.FREE_PUBLIC,
            finalStatus,
            true,
            finalNotice,
            null,
            now,
            now.plus(CADENCE),
            now
        );
        return new SocialFeedFetchResult(degradedStatus, List.of());
    }

    private RawAssetSocialMetrics parseSearchResponse(String symbol, String assetName, byte[] body) {
        if (body == null || body.length == 0) {
            return null;
        }
        JsonNode root = jsonMapper.readTree(new String(body, StandardCharsets.UTF_8));
        JsonNode posts = root.get("posts");
        if (posts == null || !posts.isArray() || posts.isEmpty()) {
            return null;
        }

        int mentionCount = 0;
        long totalInteractions = 0L;
        Map<String, MutableInfluencer> influencersByHandle = new LinkedHashMap<>();

        for (JsonNode post : posts) {
            mentionCount++;
            long likes = readNonNegativeLong(post, "likeCount");
            long reposts = readNonNegativeLong(post, "repostCount");
            long replies = readNonNegativeLong(post, "replyCount");
            long quotes = readNonNegativeLong(post, "quoteCount");
            long postInteractions = likes + reposts + replies + quotes;
            totalInteractions += postInteractions;

            JsonNode author = post.get("author");
            if (author != null) {
                String rawHandle = readText(author, "handle");
                if (rawHandle != null) {
                    String cleanHandle = textSanitizer.toStrictPlainText(rawHandle, 118);
                    if (!cleanHandle.isBlank()) {
                        String handleKey = cleanHandle.startsWith("@") ? cleanHandle.substring(1) : cleanHandle;
                        String formattedHandle = "@" + handleKey;
                        String rawDisplay = readText(author, "displayName");
                        String cleanDisplay = rawDisplay != null
                            ? textSanitizer.toStrictPlainText(rawDisplay, 160)
                            : formattedHandle;
                        if (cleanDisplay.isBlank()) {
                            cleanDisplay = formattedHandle;
                        }
                        long followers = readNonNegativeLong(author, "followersCount");
                        String candidateUrl = "https://bsky.app/profile/"
                            + URLEncoder.encode(handleKey, StandardCharsets.UTF_8);

                        try {
                            String validatedUrl = textSanitizer.sanitizeExternalHttpsUrl(candidateUrl);
                            MutableInfluencer existing = influencersByHandle.get(formattedHandle);
                            if (existing == null) {
                                influencersByHandle.put(
                                    formattedHandle,
                                    new MutableInfluencer(
                                        formattedHandle,
                                        cleanDisplay,
                                        validatedUrl,
                                        followers,
                                        postInteractions,
                                        1
                                    )
                                );
                            } else {
                                existing.followerCount = Math.max(existing.followerCount, followers);
                                existing.interactionTotal += postInteractions;
                                existing.mentionCount += 1;
                            }
                        } catch (RuntimeException ex) {
                            log.debug("Skipping invalid Bluesky profile URL for handle={}",
                                textSanitizer.sanitizeForLog(formattedHandle));
                        }
                    }
                }
            }
        }

        if (mentionCount == 0) {
            return null;
        }

        List<RawInfluencerProfile> influencerProfiles = influencersByHandle.values().stream()
            .map(m -> new RawInfluencerProfile(
                m.handle,
                m.displayName,
                m.profileUrl,
                m.followerCount,
                m.interactionTotal,
                m.mentionCount
            ))
            .toList();

        return new RawAssetSocialMetrics(
            symbol,
            assetName,
            mentionCount,
            totalInteractions,
            null,
            influencerProfiles
        );
    }

    private static Map<String, String> buildTrackedAssets() {
        Map<String, String> assets = new LinkedHashMap<>();
        assets.put("BTC", "Bitcoin");
        assets.put("ETH", "Ethereum");
        assets.put("SOL", "Solana");
        assets.put("DOGE", "Dogecoin");
        assets.put("SUI", "Sui");
        assets.put("PEPE", "Pepe");
        assets.put("TON", "Toncoin");
        assets.put("POPCAT", "Popcat");
        assets.put("XRP", "XRP");
        assets.put("LINK", "Chainlink");
        return Map.copyOf(assets);
    }

    private static String readText(JsonNode parent, String field) {
        if (parent == null || !parent.has(field)) {
            return null;
        }
        JsonNode node = parent.get(field);
        if (node == null || node.isNull() || !node.isValueNode()) {
            return null;
        }
        String value = node.asString();
        return value == null || value.isBlank() ? null : value;
    }

    private static long readNonNegativeLong(JsonNode parent, String field) {
        if (parent == null || !parent.has(field)) {
            return 0L;
        }
        JsonNode node = parent.get(field);
        if (node == null || node.isNull() || !node.isValueNode()) {
            return 0L;
        }
        try {
            return Math.max(0L, node.asLong(0L));
        } catch (RuntimeException ex) {
            return 0L;
        }
    }

    private static final class MutableInfluencer {
        final String handle;
        final String displayName;
        final String profileUrl;
        long followerCount;
        long interactionTotal;
        int mentionCount;

        MutableInfluencer(
            String handle,
            String displayName,
            String profileUrl,
            long followerCount,
            long interactionTotal,
            int mentionCount
        ) {
            this.handle = handle;
            this.displayName = displayName;
            this.profileUrl = profileUrl;
            this.followerCount = followerCount;
            this.interactionTotal = interactionTotal;
            this.mentionCount = mentionCount;
        }
    }
}
