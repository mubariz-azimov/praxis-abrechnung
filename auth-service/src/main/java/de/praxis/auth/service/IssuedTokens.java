package de.praxis.auth.service;

import java.time.Duration;

/** Result of login or refresh: the signed access token and the new raw refresh token (for the cookie). */
public record IssuedTokens(String accessToken, Duration accessTokenTtl, String refreshToken,
                           Duration refreshTokenTtl, String username, String role) {
}
