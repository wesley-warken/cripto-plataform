package com.cryptostocks.shared.adapter.cache;

import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.util.Map;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Bounded L1 Caffeine CacheManager behind Spring Cache abstraction (active by default when 'redis' profile is off).
 * Namespaced per module with TTLs aligned to each module's free-tier data cadence.
 */
@Configuration
@EnableCaching
@Profile("!redis")
public class CaffeineCacheConfig {

    @Bean
    public CacheManager cacheManager() {
        Map<String, CacheSpec> specs = Map.of(
            "shared:fx-latest", new CacheSpec(64, Duration.ofMinutes(15)),
            "platform:navigation", new CacheSpec(16, Duration.ofMinutes(60)),
            "platform:coingecko-trending", new CacheSpec(16, Duration.ofMinutes(60)),
            "platform:social-ranking", new CacheSpec(128, Duration.ofMinutes(5)),
            "platform:news-feed", new CacheSpec(128, Duration.ofMinutes(5)),
            "shared:ai-synthesis", new CacheSpec(256, Duration.ofHours(12))
        );

        SimpleCacheManager manager = new SimpleCacheManager();
        manager.setCaches(specs.entrySet().stream()
            .map(entry -> new CaffeineCache(
                entry.getKey(),
                Caffeine.newBuilder()
                    .maximumSize(entry.getValue().maxSize())
                    .expireAfterWrite(entry.getValue().ttl())
                    .recordStats()
                    .build()
            ))
            .toList());
        return manager;
    }

    private record CacheSpec(long maxSize, Duration ttl) {}
}
