package de.praxis.catalog.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("catalog.cache")
public record CatalogCacheProperties(Duration ttl) {
}
