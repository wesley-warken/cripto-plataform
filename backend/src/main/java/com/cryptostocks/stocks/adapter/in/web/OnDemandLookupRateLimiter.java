package com.cryptostocks.stocks.adapter.in.web;

import com.cryptostocks.stocks.domain.model.StocksDomainException;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Local Bucket4j 8.22.0 per-IP limiter strictly guarding cold on-demand external ticker lookups
 * (3 req/min AND 15 req/hour per IP -> HTTP 429 + Retry-After + RFC 9457 ProblemDetail).
 */
@Component
public class OnDemandLookupRateLimiter {

    private final boolean enabled;
    private final long perMinute;
    private final long perHour;

    private final Cache<String, Bucket> buckets = Caffeine.newBuilder()
        .maximumSize(10_000)
        .expireAfterAccess(2, TimeUnit.HOURS)
        .build();

    public OnDemandLookupRateLimiter(
        @Value("${app.security.rate-limit.enabled:true}") boolean enabled,
        @Value("${app.security.rate-limit.ai-per-minute:3}") long perMinute,
        @Value("${app.security.rate-limit.ai-per-hour:15}") long perHour
    ) {
        this.enabled = enabled;
        this.perMinute = perMinute;
        this.perHour = perHour;
    }

    public void checkOrThrow(HttpServletRequest request) {
        if (!enabled) {
            return;
        }
        String ip = (request != null && request.getRemoteAddr() != null && !request.getRemoteAddr().isBlank())
            ? request.getRemoteAddr()
            : "unknown";
        Bucket bucket = buckets.get("ondemand:" + ip, _ -> Bucket.builder()
            .addLimit(Bandwidth.builder()
                .capacity(perMinute)
                .refillIntervally(perMinute, Duration.ofMinutes(1))
                .build())
            .addLimit(Bandwidth.builder()
                .capacity(perHour)
                .refillIntervally(perHour, Duration.ofHours(1))
                .build())
            .build());
        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
        if (!probe.isConsumed()) {
            long waitSeconds = Math.max(1L, TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill()) + 1L);
            throw StocksDomainException.rateLimitExceeded(waitSeconds);
        }
    }

    public void resetBuckets() {
        buckets.invalidateAll();
    }
}
