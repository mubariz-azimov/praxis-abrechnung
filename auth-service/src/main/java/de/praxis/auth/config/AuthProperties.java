package de.praxis.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * @param privateKeyPem RSA private key (PKCS#8 PEM) from the environment; if empty, a key pair is
 *                      generated at startup (local demo only, tokens become invalid on restart)
 */
@ConfigurationProperties("auth")
public record AuthProperties(String issuer, Duration accessTokenTtl, Duration refreshTokenTtl, Cookie cookie,
                             String privateKeyPem, String publicKeyPem) {

    public record Cookie(String name, String path, boolean secure) {
    }
}
