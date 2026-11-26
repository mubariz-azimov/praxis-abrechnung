package de.praxis.claim.adapter.out.catalog;

import com.github.tomakehurst.wiremock.WireMockServer;
import de.praxis.claim.application.port.CatalogUnavailableException;
import de.praxis.claim.application.port.out.CatalogRemotePort;
import de.praxis.claim.domain.ServiceCode;
import de.praxis.claim.support.IntegrationTestcontainers;
import de.praxis.claim.support.TestJwts;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import de.praxis.claim.application.port.in.Actor;
import de.praxis.claim.application.port.in.ActorRole;
import de.praxis.claim.application.port.in.CreateClaimUseCase;
import de.praxis.claim.application.port.in.CreateClaimUseCase.CreateClaimCommand;
import de.praxis.claim.application.port.in.ManageItemsUseCase;
import de.praxis.claim.application.port.in.ManageItemsUseCase.AddItemCommand;
import de.praxis.claim.domain.Claim;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.UUID;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.cloud.openfeign.client.config.catalog-service.read-timeout=300",
        "resilience4j.retry.instances.catalog.wait-duration=20ms"})
@Import(IntegrationTestcontainers.class)
@AutoConfigureMockMvc
class CatalogFeignAdapterIntegrationTest {

    private static final WireMockServer CATALOG = new WireMockServer(wireMockConfig().dynamicPort());
    private static final ServiceCode CODE = new ServiceCode("03000");

    static {
        CATALOG.start();
    }

    @DynamicPropertySource
    static void catalogUrl(DynamicPropertyRegistry registry) {
        registry.add("claim.catalog.base-url", CATALOG::baseUrl);
    }

    @Autowired
    private CatalogRemotePort catalog;
    @Autowired
    private CircuitBreakerRegistry circuitBreakers;
    @Autowired
    private CreateClaimUseCase createClaim;
    @Autowired
    private ManageItemsUseCase manageItems;
    @Autowired
    private MockMvc mvc;

    @BeforeEach
    void reset() {
        CATALOG.resetAll();
        circuitBreaker().reset();
    }

    @AfterAll
    static void stop() {
        CATALOG.stop();
    }

    @Test
    void returnsEntryFromCatalogueService() {
        CATALOG.stubFor(get(urlPathMatching("/api/catalog/items/03000")).willReturn(okJson("""
                {"code": "03000", "description": "x", "priceCents": 1234, "validFrom": "2026-01-01",
                 "validTo": null, "maxPerQuarter": 1, "version": 7}
                """)));

        assertThat(catalog.findByCode(CODE)).hasValueSatisfying(e -> assertThat(e.version()).isEqualTo(7));
    }

    @Test
    void notFoundIsAnAnswerNotAFailure() {
        CATALOG.stubFor(get(urlPathMatching("/api/catalog/items/.*")).willReturn(aResponse().withStatus(404)));

        assertThat(catalog.findByCode(CODE)).isEmpty();
        assertThat(circuitBreaker().getMetrics().getNumberOfFailedCalls()).isZero();
    }

    @Test
    void serverErrorIsRetriedThreeTimesThenReportedAsUnavailable() {
        CATALOG.stubFor(get(urlPathMatching("/api/catalog/items/.*")).willReturn(aResponse().withStatus(500)));

        assertThatThrownBy(() -> catalog.findByCode(CODE)).isInstanceOf(CatalogUnavailableException.class);
        CATALOG.verify(3, getRequestedFor(urlPathMatching("/api/catalog/items/03000")));
    }

    @Test
    void slowResponseHitsTheTimeout() {
        CATALOG.stubFor(get(urlPathMatching("/api/catalog/items/.*"))
                .willReturn(okJson("{}").withFixedDelay(1000)));

        assertThatThrownBy(() -> catalog.findByCode(CODE)).isInstanceOf(CatalogUnavailableException.class);
    }

    @Test
    void openCircuitFailsFastWithoutCallingTheCatalogue() {
        CATALOG.stubFor(get(urlPathMatching("/api/catalog/items/.*")).willReturn(aResponse().withStatus(500)));
        for (int i = 0; i < 2; i++) { // 2 calls x 3 attempts = 6 failures > minimum of 5 calls, 100 % failure
            assertThatThrownBy(() -> catalog.findByCode(CODE)).isInstanceOf(CatalogUnavailableException.class);
        }
        assertThat(circuitBreaker().getState()).isEqualTo(CircuitBreaker.State.OPEN);
        CATALOG.resetRequests();

        assertThatThrownBy(() -> catalog.findByCode(CODE)).isInstanceOf(CatalogUnavailableException.class);
        CATALOG.verify(0, getRequestedFor(urlPathMatching(".*")));
    }

    @Test
    void submitAnswers503WithRetryAfterWhileTheCircuitIsOpen() throws Exception {
        Actor practice = new Actor("praxis-" + UUID.randomUUID(), "p@example.invalid", ActorRole.PRACTICE);
        Claim claim = createClaim.create(new CreateClaimCommand(practice, "2026-Q4", "PSN-4711-AB"));
        manageItems.addItem(new AddItemCommand(practice, claim.id(), "71000", 1, LocalDate.of(2026, 11, 10)));
        circuitBreaker().transitionToOpenState();

        mvc.perform(post("/api/claims/{id}/submit", claim.id().value())
                        .header("Idempotency-Key", "key-" + UUID.randomUUID())
                        .with(TestJwts.as(practice.id(), "PRACTICE")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("Retry-After", "30"));
    }

    private CircuitBreaker circuitBreaker() {
        return circuitBreakers.circuitBreaker(CatalogFeignAdapter.RESILIENCE_INSTANCE);
    }
}
