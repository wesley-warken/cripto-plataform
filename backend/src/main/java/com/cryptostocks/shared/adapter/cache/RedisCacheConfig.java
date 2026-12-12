package com.cryptostocks.shared.adapter.cache;

import java.time.Duration;
import java.util.Map;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;

/**
 * L2 Redis CacheManager activated transparently under Spring profile 'redis'.
 */
@Configuration
@EnableCaching
@Profile("redis")
public class RedisCacheConfig {

    @Bean
    public CacheManager cacheManager(RedisConnectionFactory connectionFactory) {
        RedisCacheConfiguration baseConfig = RedisCacheConfiguration.defaultCacheConfig()
            .entryTtl(Duration.ofMinutes(15))
            .disableCachingNullValues()
            .prefixCacheNameWith("bitkryn:");

        Map<String, RedisCacheConfiguration> perCache = Map.of(
            "shared:fx-latest", baseConfig.entryTtl(Duration.ofMinutes(15)),
            "platform:navigation", baseConfig.entryTtl(Duration.ofMinutes(60)),
            "platform:coingecko-trending", baseConfig.entryTtl(Duration.ofMinutes(60)),
            "platform:social-ranking", baseConfig.entryTtl(Duration.ofMinutes(5)),
            "platform:news-feed", baseConfig.entryTtl(Duration.ofMinutes(5)),
            "shared:ai-synthesis", baseConfig.entryTtl(Duration.ofHours(12))
        );

        return RedisCacheManager.builder(connectionFactory)
            .cacheDefaults(baseConfig)
            .withInitialCacheConfigurations(perCache)
            .build();
    }
}
