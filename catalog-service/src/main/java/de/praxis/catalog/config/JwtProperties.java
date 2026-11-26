package de.praxis.catalog.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("security.jwt")
record JwtProperties(String jwkSetUri, String issuer) {
}
