package com.cryptostocks.shared.adapter.security;

import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

/**
 * Bucket4j 8.22.0 rate-limiting filter backed by bounded Caffeine cache.
 * Tiers:
 * - READ (GET /api/v1/**): 120 req/min (burst 40)
 * - WRITE (POST/PUT/PATCH/DELETE /api/v1/**): 30 req/min (burst 10)
 * - AI_HEAVY (Deep Chart analyses/retry, manual /refresh, AI comments): 3 req/min AND 15 req/hour
 * Writes RFC 9457 application/problem+json directly (filters bypass @RestControllerAdvice) with Retry-After.
 */
@Component
public class Bucket4jRateLimitFilter extends OncePerRequestFilter {

    private final boolean enabled;
    private final long readPerMinute;
    private final long readBurst;
    private final long writePerMinute;
    private final long writeBurst;
    private final long aiPerMinute;
    private final long aiPerHour;
    private final Clock clock;
    private final JsonMapper jsonMapper;

    private final Cache<String, Bucket> buckets = Caffeine.newBuilder()
        .maximumSize(10_000)
        .expireAfterAccess(2, TimeUnit.HOURS)
        .build();

    public Bucket4jRateLimitFilter(
        @Value("${app.security.rate-limit.enabled:true}") boolean enabled,
        @Value("${app.security.rate-limit.read-per-minute:120}") long readPerMinute,
        @Value("${app.security.rate-limit.read-burst:40}") long readBurst,
        @Value("${app.security.rate-limit.write-per-minute:30}") long writePerMinute,
        @Value("${app.security.rate-limit.write-burst:10}") long writeBurst,
        @Value("${app.security.rate-limit.ai-per-minute:3}") long aiPerMinute,
        @Value("${app.security.rate-limit.ai-per-hour:15}") long aiPerHour,
        Clock clock,
        JsonMapper jsonMapper
    ) {
        this.enabled = enabled;
        this.readPerMinute = readPerMinute;
        this.readBurst = readBurst;
        this.writePerMinute = writePerMinute;
        this.writeBurst = writeBurst;
        this.aiPerMinute = aiPerMinute;
        this.aiPerHour = aiPerHour;
        this.clock = clock;
        this.jsonMapper = jsonMapper;
    }

    public void resetBuckets() {
        buckets.invalidateAll();
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!enabled) {
            return true;
        }
        String path = request.getRequestURI();
        if (path == null || !path.startsWith("/api/v1/")) {
            return true;
        }
        return HttpMethod.OPTIONS.matches(request.getMethod());
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        Tier tier = classifyTier(request.getMethod(), request.getRequestURI());
        String clientKey = resolveClientKey(request);
        String bucketKey = tier.name() + ":" + clientKey;

        Bucket bucket = buckets.get(bucketKey, _ -> buildBucket(tier));
        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
        if (probe.isConsumed()) {
            filterChain.doFilter(request, response);
            return;
        }

        long waitSeconds = Math.max(1L, TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill()) + 1L);
        writeRateLimitProblemDetail(request, response, waitSeconds);
    }

    private Tier classifyTier(String method, String path) {
        if (HttpMethod.POST.matches(method)) {
            if (path.startsWith("/api/v1/deep-chart/analyses")
                || path.endsWith("/refresh")
                || path.contains("/ai-comment")
                || path.contains("/ai-synthesis")) {
                return Tier.AI_HEAVY;
            }
            if (path.endsWith("/query")) {
                return Tier.READ;
            }
            return Tier.WRITE;
        }
        if (HttpMethod.GET.matches(method) || HttpMethod.HEAD.matches(method)) {
            return Tier.READ;
        }
        return Tier.WRITE;
    }

    private Bucket buildBucket(Tier tier) {
        return switch (tier) {
            case READ -> Bucket.builder()
                .addLimit(Bandwidth.builder()
                    .capacity(readBurst)
                    .refillGreedy(readPerMinute, Duration.ofMinutes(1))
                    .build())
                .build();
            case WRITE -> Bucket.builder()
                .addLimit(Bandwidth.builder()
                    .capacity(writeBurst)
                    .refillGreedy(writePerMinute, Duration.ofMinutes(1))
                    .build())
                .build();
            case AI_HEAVY -> Bucket.builder()
                .addLimit(Bandwidth.builder()
                    .capacity(aiPerMinute)
                    .refillIntervally(aiPerMinute, Duration.ofMinutes(1))
                    .build())
                .addLimit(Bandwidth.builder()
                    .capacity(aiPerHour)
                    .refillIntervally(aiPerHour, Duration.ofHours(1))
                    .build())
                .build();
        };
    }

    private String resolveClientKey(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();
        return remoteAddr != null && !remoteAddr.isBlank() ? remoteAddr : "unknown";
    }

    private void writeRateLimitProblemDetail(
        HttpServletRequest request,
        HttpServletResponse response,
        long retryAfterSeconds
    ) throws IOException {
        String traceId = MDC.get("traceId");
        if (traceId == null || traceId.isBlank()) {
            traceId = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", ErrorCode.RATE_LIMIT_EXCEEDED.typeUri());
        body.put("title", "Muitas Requisições");
        body.put("status", HttpStatus.TOO_MANY_REQUESTS.value());
        body.put("detail", "Limite temporário de requisições atingido. Aguarde alguns segundos antes de tentar novamente.");
        body.put("instance", request.getRequestURI());
        body.put("code", ErrorCode.RATE_LIMIT_EXCEEDED.name());
        body.put("timestamp", Instant.now(clock).toString());
        body.put("traceId", traceId);
        body.put("retryAfterSeconds", retryAfterSeconds);

        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(jsonMapper.writeValueAsString(body));
        response.getWriter().flush();
    }

    private enum Tier {
        READ,
        WRITE,
        AI_HEAVY
    }
}
