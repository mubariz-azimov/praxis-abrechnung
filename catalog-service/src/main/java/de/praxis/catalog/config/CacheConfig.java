package de.praxis.catalog.config;

import de.praxis.catalog.service.CatalogItemView;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.cache.RedisCacheWriter;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;
import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableCaching
public class CacheConfig {

    /**
     * Cache-aside in Redis: JSON values (readable in redis-cli, no Java serialization),
     * TTL as a safety net, and transaction-aware so evictions only happen after commit.
     * Immediate writes: Spring Data Redis 4 writes and evicts asynchronously by default, which lets a
     * read right after an update still see the old entry.
     */
    @Bean
    RedisCacheManager cacheManager(RedisConnectionFactory connectionFactory, CatalogCacheProperties properties,
                                   JsonMapper jsonMapper) {
        var serializer = new JacksonJsonRedisSerializer<>(jsonMapper, CatalogItemView.class);
        RedisCacheConfiguration config = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(properties.ttl())
                .disableCachingNullValues()
                .serializeValuesWith(SerializationPair.fromSerializer(serializer));
        RedisCacheWriter writer = RedisCacheWriter.create(connectionFactory,
                configurer -> configurer.immediateWrites(true));
        return RedisCacheManager.builder(writer)
                .cacheDefaults(config)
                .transactionAware()
                .build();
    }
}
