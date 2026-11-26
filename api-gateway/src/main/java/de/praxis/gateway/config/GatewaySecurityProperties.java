package de.praxis.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties("gateway.security")
public record GatewaySecurityProperties(String jwkSetUri, String issuer, List<String> corsAllowedOrigins) {
}
