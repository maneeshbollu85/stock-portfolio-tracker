package com.stocktracker.config;

import java.time.Duration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;

/**
 * Cache configuration for Phase 4.
 *
 * <p>Beginner note: we support two cache modes:
 * <ul>
 *   <li><b>redis</b> (recommended): shared cache with per-cache TTLs</li>
 *   <li><b>simple</b>: in-memory cache (works without Redis, but has no TTL)</li>
 * </ul>
 */
@Configuration
@EnableCaching
public class CacheConfig {

    /**
     * Redis-backed cache manager with per-cache TTLs.
     *
     * <p>TTL goals:
     * - stockPrices: 5 minutes (fast-changing)
     * - stockSearch: 1 hour (autocomplete can be cached longer)
     * - companyInfo: 24 hours (rarely changes)
     * - priceHistory: 24 hours (daily candles)
     */
    @Bean
    @ConditionalOnProperty(name = "spring.cache.type", havingValue = "redis")
    public CacheManager redisCacheManager(RedisConnectionFactory connectionFactory) {
        GenericJackson2JsonRedisSerializer serializer = new GenericJackson2JsonRedisSerializer();

        RedisCacheConfiguration defaultConfig = RedisCacheConfiguration.defaultCacheConfig()
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(serializer))
                // Default TTL (safest default for "stock prices" style caches)
                .entryTtl(Duration.ofMinutes(5));

        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(defaultConfig)
                .withCacheConfiguration("stockPrices", defaultConfig.entryTtl(Duration.ofMinutes(5)))
                .withCacheConfiguration("stockSearch", defaultConfig.entryTtl(Duration.ofHours(1)))
                .withCacheConfiguration("companyInfo", defaultConfig.entryTtl(Duration.ofHours(24)))
                .withCacheConfiguration("priceHistory", defaultConfig.entryTtl(Duration.ofHours(24)))
                .build();
    }

    /**
     * In-memory cache manager fallback.
     *
     * <p>Beginner note: "simple" cache does not support TTL out of the box.
     * It's meant for local development when Redis isn't installed yet.
     */
    @Bean
    @ConditionalOnProperty(name = "spring.cache.type", havingValue = "simple", matchIfMissing = true)
    public CacheManager simpleCacheManager() {
        return new ConcurrentMapCacheManager("stockPrices", "stockSearch", "companyInfo", "priceHistory");
    }
}

