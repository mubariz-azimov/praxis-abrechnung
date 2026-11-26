package de.praxis.claim.adapter.out.catalog;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("claim.catalog")
record CatalogClientProperties(String baseUrl) {
}
