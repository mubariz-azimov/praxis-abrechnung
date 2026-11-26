package de.praxis.auth.web;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import de.praxis.auth.config.AuthProperties;
import de.praxis.auth.service.AuthService;
import de.praxis.auth.service.InvalidRefreshTokenException;
import de.praxis.auth.service.IssuedTokens;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthProperties properties;
    private final RSAKey signingKey;

    public AuthController(AuthService authService, AuthProperties properties, RSAKey signingKey) {
        this.authService = authService;
        this.properties = properties;
        this.signingKey = signingKey;
    }

    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return withTokens(authService.login(request.username(), request.password()));
    }

    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(@CookieValue(name = "${auth.cookie.name}", required = false)
                                                 String refreshToken) {
        if (refreshToken == null) {
            throw new InvalidRefreshTokenException("Refresh token cookie missing");
        }
        return withTokens(authService.refresh(refreshToken));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@CookieValue(name = "${auth.cookie.name}", required = false)
                                       String refreshToken) {
        if (refreshToken != null) {
            authService.logout(refreshToken);
        }
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString())
                .build();
    }

    /** Public key set for gateway and services to verify token signatures. */
    @GetMapping("/jwks")
    public Map<String, Object> jwks() {
        return new JWKSet(signingKey.toPublicJWK()).toJSONObject();
    }

    private ResponseEntity<TokenResponse> withTokens(IssuedTokens tokens) {
        var body = new TokenResponse(tokens.accessToken(), "Bearer", tokens.accessTokenTtl().toSeconds(),
                tokens.username(), tokens.role());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie(tokens.refreshToken(), tokens.refreshTokenTtl()).toString())
                .body(body);
    }

    /** HttpOnly: not readable by JavaScript. SameSite=Strict: not sent on cross-site requests. */
    private ResponseCookie cookie(String value, Duration maxAge) {
        return ResponseCookie.from(properties.cookie().name(), value)
                .httpOnly(true)
                .secure(properties.cookie().secure())
                .sameSite("Strict")
                .path(properties.cookie().path())
                .maxAge(maxAge)
                .build();
    }
}
