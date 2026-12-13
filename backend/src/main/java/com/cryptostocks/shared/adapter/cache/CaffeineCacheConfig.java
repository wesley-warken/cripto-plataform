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
        Map<String, CacheSpec> specs = Map.ofEntries(
            Map.entry("shared:fx-latest", new CacheSpec(64, Duration.ofMinutes(15))),
            Map.entry("shared:ai-synthesis", new CacheSpec(256, Duration.ofHours(12))),
            Map.entry("platform:navigation", new CacheSpec(16, Duration.ofMinutes(60))),
            Map.entry("platform:coingecko-trending", new CacheSpec(16, Duration.ofMinutes(60))),
            Map.entry("platform:social-ranking", new CacheSpec(128, Duration.ofMinutes(5))),
            Map.entry("platform:news-feed", new CacheSpec(128, Duration.ofMinutes(5))),
            // 002 Radar Crypto
            Map.entry("radar:macro", new CacheSpec(16, Duration.ofMinutes(15))),
            Map.entry("radar:query", new CacheSpec(256, Duration.ofMinutes(5))),
            Map.entry("radar:inline-chart", new CacheSpec(512, Duration.ofMinutes(5))),
            Map.entry("radar:quotes", new CacheSpec(512, Duration.ofSeconds(60))),
            // 004 Stocks Intelligence
            Map.entry("stocks:overview", new CacheSpec(32, Duration.ofMinutes(15))),
            Map.entry("stocks:market", new CacheSpec(256, Duration.ofMinutes(15))),
            Map.entry("stocks:ticker-detail", new CacheSpec(512, Duration.ofMinutes(15))),
            Map.entry("stocks:on-demand-quote", new CacheSpec(512, Duration.ofMinutes(15))),
            Map.entry("stocks:funds", new CacheSpec(128, Duration.ofHours(6))),
            Map.entry("stocks:etfs", new CacheSpec(128, Duration.ofHours(6))),
            Map.entry("stocks:dividends", new CacheSpec(256, Duration.ofHours(6))),
            Map.entry("stocks:reports", new CacheSpec(128, Duration.ofHours(6)))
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
