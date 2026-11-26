package de.praxis.claim.adapter.in.web;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("security.jwt")
record JwtProperties(String jwkSetUri, String issuer) {
}
