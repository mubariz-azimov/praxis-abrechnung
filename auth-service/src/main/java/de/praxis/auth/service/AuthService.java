package de.praxis.auth.service;

import de.praxis.auth.config.AuthProperties;
import de.praxis.auth.persistence.AppUser;
import de.praxis.auth.persistence.AppUserRepository;
import de.praxis.auth.persistence.RefreshToken;
import de.praxis.auth.persistence.RefreshTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/** Login, refresh-token rotation with reuse detection, logout (ADR-0006). */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final int REFRESH_TOKEN_BYTES = 32;

    private final AppUserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final AccessTokenIssuer accessTokenIssuer;
    private final AuthProperties properties;
    private final SecureRandom random = new SecureRandom();

    public AuthService(AppUserRepository users, RefreshTokenRepository refreshTokens, PasswordEncoder passwordEncoder,
                       AccessTokenIssuer accessTokenIssuer, AuthProperties properties) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.accessTokenIssuer = accessTokenIssuer;
        this.properties = properties;
    }

    @Transactional
    public IssuedTokens login(String username, String password) {
        AppUser user = users.findById(username)
                .filter(u -> passwordEncoder.matches(password, u.getPasswordHash()))
                .orElseThrow(InvalidCredentialsException::new);
        return issueTokens(user, UUID.randomUUID(), Instant.now());
    }

    /**
     * Rotation: the presented token is marked as used and a new one of the same family is issued.
     * Reuse detection: a used or revoked token means it was copied, so the whole family is revoked.
     * noRollbackFor keeps that revocation even though we answer with an error.
     */
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public IssuedTokens refresh(String rawToken) {
        Instant now = Instant.now();
        RefreshToken token = refreshTokens.findByTokenHash(hash(rawToken))
                .orElseThrow(() -> new InvalidRefreshTokenException("Unknown refresh token"));
        if (token.isSpent()) {
            refreshTokens.revokeFamily(token.getFamilyId(), now);
            log.warn("Refresh token reuse detected for user {}, token family {} revoked",
                    token.getUsername(), token.getFamilyId());
            throw new InvalidRefreshTokenException("Refresh token was already used");
        }
        if (token.isExpired(now)) {
            throw new InvalidRefreshTokenException("Refresh token expired");
        }
        token.markUsed(now);
        AppUser user = users.findById(token.getUsername())
                .orElseThrow(() -> new InvalidRefreshTokenException("User no longer exists"));
        return issueTokens(user, token.getFamilyId(), now);
    }

    @Transactional
    public void logout(String rawToken) {
        refreshTokens.findByTokenHash(hash(rawToken))
                .ifPresent(token -> refreshTokens.revokeFamily(token.getFamilyId(), Instant.now()));
    }

    private IssuedTokens issueTokens(AppUser user, UUID familyId, Instant now) {
        String rawRefreshToken = newRawToken();
        refreshTokens.save(new RefreshToken(hash(rawRefreshToken), familyId, user.getUsername(), now,
                now.plus(properties.refreshTokenTtl())));
        return new IssuedTokens(accessTokenIssuer.issue(user, now), properties.accessTokenTtl(), rawRefreshToken,
                properties.refreshTokenTtl(), user.getUsername(), user.getRole());
    }

    private String newRawToken() {
        byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
