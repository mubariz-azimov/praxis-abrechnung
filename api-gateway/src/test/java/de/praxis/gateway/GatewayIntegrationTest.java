package de.praxis.gateway;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

/** The gateway in front of WireMock "services"; JWKS is served by WireMock with a test key. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        // 2 tokens per request, 1 token per second: one request every 2 seconds per user
        "RATE_LIMIT_REPLENISH_RATE=1", "RATE_LIMIT_BURST_CAPACITY=2", "RATE_LIMIT_REQUESTED_TOKENS=2"})
@Testcontainers
class GatewayIntegrationTest {

    private static final String ISSUER = "praxis-abrechnung-auth";
    private static final WireMockServer BACKEND = new WireMockServer(wireMockConfig().dynamicPort());
    private static final RSAKey KEY = generateKey();

    @Container
    @ServiceConnection(name = "redis")
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:8-alpine").withExposedPorts(6379);

    static {
        BACKEND.start();
    }

    @DynamicPropertySource
    static void backends(DynamicPropertyRegistry registry) {
        registry.add("AUTH_SERVICE_URL", BACKEND::baseUrl);
        registry.add("CATALOG_SERVICE_URL", BACKEND::baseUrl);
        registry.add("CLAIM_SERVICE_URL", BACKEND::baseUrl);
        registry.add("AUTH_JWKS_URI", () -> BACKEND.baseUrl() + "/api/auth/jwks");
    }

    @LocalServerPort
    private int port;

    private WebTestClient client;

    @BeforeEach
    void setUp() {
        BACKEND.resetAll();
        BACKEND.stubFor(get("/api/auth/jwks").willReturn(okJson(new JWKSet(KEY.toPublicJWK()).toString())));
        BACKEND.stubFor(get("/api/catalog/items").willReturn(okJson("[]")));
        client = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
    }

    @AfterAll
    static void stop() {
        BACKEND.stop();
    }

    @Test
    void protectedRouteWithoutTokenIs401() {
        client.get().uri("/api/catalog/items").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void validTokenIsRoutedAndForwardedToTheService() {
        String token = token("praxis-" + UUID.randomUUID(), ISSUER);

        client.get().uri("/api/catalog/items").header("Authorization", "Bearer " + token)
                .exchange().expectStatus().isOk();

        BACKEND.verify(getRequestedFor(urlEqualTo("/api/catalog/items"))
                .withHeader("Authorization", equalTo("Bearer " + token)));
    }

    @Test
    void tokenFromAnotherIssuerIs401() {
        client.get().uri("/api/catalog/items")
                .header("Authorization", "Bearer " + token("praxis1", "https://evil.example"))
                .exchange().expectStatus().isUnauthorized();
    }

    @Test
    void exceedingTheRateLimitReturns429() {
        String token = token("burst-" + UUID.randomUUID(), ISSUER); // own bucket per user

        List<HttpStatusCode> statuses = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            statuses.add(client.get().uri("/api/catalog/items").header("Authorization", "Bearer " + token)
                    .exchange().returnResult(String.class).getStatus());
        }

        assertThat(statuses.getFirst()).isEqualTo(HttpStatus.OK);
        assertThat(statuses).contains(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void corsPreflightIsAllowedForTheFrontendOrigin() {
        client.options().uri("/api/claims")
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "POST")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("Access-Control-Allow-Origin", "http://localhost:5173");
    }

    @Test
    void unknownOriginIsRejected() {
        client.options().uri("/api/claims")
                .header("Origin", "https://evil.example")
                .header("Access-Control-Request-Method", "POST")
                .exchange()
                .expectStatus().isForbidden();
    }

    private static String token(String subject, String issuer) {
        try {
            var claims = new JWTClaimsSet.Builder()
                    .subject(subject)
                    .issuer(issuer)
                    .issueTime(new Date())
                    .expirationTime(Date.from(Instant.now().plusSeconds(300)))
                    .claim("roles", List.of("PRACTICE"))
                    .build();
            var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(KEY.getKeyID()).build(), claims);
            jwt.sign(new RSASSASigner(KEY));
            return jwt.serialize();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static RSAKey generateKey() {
        try {
            return new RSAKeyGenerator(2048).keyID("test-key").generate();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
