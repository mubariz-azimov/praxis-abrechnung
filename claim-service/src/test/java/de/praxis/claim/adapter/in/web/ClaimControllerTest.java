package de.praxis.claim.adapter.in.web;

import de.praxis.claim.application.port.CatalogUnavailableException;
import de.praxis.claim.application.port.PlausibilityViolationException;
import de.praxis.claim.application.port.in.ClaimQueryUseCase;
import de.praxis.claim.application.port.in.CreateClaimUseCase;
import de.praxis.claim.application.port.in.DecideClaimUseCase;
import de.praxis.claim.application.port.in.ManageItemsUseCase;
import de.praxis.claim.application.port.in.SubmitClaimUseCase;
import de.praxis.claim.domain.Claim;
import de.praxis.claim.domain.InvalidStatusTransitionException;
import de.praxis.claim.domain.TestClaims;
import de.praxis.claim.domain.rule.RuleViolation;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static de.praxis.claim.support.TestJwts.admin;
import static de.praxis.claim.support.TestJwts.practice;
import static de.praxis.claim.support.TestJwts.reviewer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ClaimController.class)
@Import({CurrentActorResolver.class, SecurityConfig.class})
class ClaimControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private CreateClaimUseCase createClaim;
    @MockitoBean
    private ManageItemsUseCase manageItems;
    @MockitoBean
    private SubmitClaimUseCase submitClaim;
    @MockitoBean
    private DecideClaimUseCase decideClaim;
    @MockitoBean
    private ClaimQueryUseCase queries;
    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void createReturns201WithLocation() throws Exception {
        Claim claim = TestClaims.draft();
        given(createClaim.create(any())).willReturn(claim);

        mvc.perform(asPractice(post("/api/claims"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quarter": "2026-Q4", "patientPseudonym": "PSN-4711-AB"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/claims/" + claim.id()))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void invalidRequestReturns400ProblemDetail() throws Exception {
        mvc.perform(asPractice(post("/api/claims"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quarter": "2026-Q9", "patientPseudonym": "x"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", "application/problem+json"));
    }

    @Test
    void submitWithoutIdempotencyKeyReturns400() throws Exception {
        mvc.perform(asPractice(post("/api/claims/{id}/submit", UUID.randomUUID())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void plausibilityViolationsReturn422WithDetails() throws Exception {
        UUID itemId = UUID.randomUUID();
        given(submitClaim.submit(any())).willThrow(new PlausibilityViolationException(
                List.of(new RuleViolation("DATE_OUTSIDE_QUARTER", itemId, "outside"))));

        mvc.perform(asPractice(post("/api/claims/{id}/submit", UUID.randomUUID()))
                        .header("Idempotency-Key", "key-12345"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.type").value("https://praxis-abrechnung.example/problems/plausibility-failed"))
                .andExpect(jsonPath("$.violations[0].rule").value("DATE_OUTSIDE_QUARTER"))
                .andExpect(jsonPath("$.violations[0].itemId").value(itemId.toString()));
    }

    @Test
    void catalogueOutageReturns503WithRetryAfter() throws Exception {
        given(submitClaim.submit(any())).willThrow(new CatalogUnavailableException("down", null));

        mvc.perform(asPractice(post("/api/claims/{id}/submit", UUID.randomUUID()))
                        .header("Idempotency-Key", "key-12345"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("Retry-After", "30"));
    }

    @Test
    void invalidTransitionReturns409() throws Exception {
        given(decideClaim.decide(any())).willThrow(new InvalidStatusTransitionException("already decided"));

        mvc.perform(post("/api/claims/{id}/decision", UUID.randomUUID()).with(reviewer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"decision": "APPROVED"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("https://praxis-abrechnung.example/problems/invalid-state"));
    }

    @Test
    void requestWithoutTokenIs401() throws Exception {
        mvc.perform(get("/api/claims"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Content-Type", "application/problem+json"));
    }

    @Test
    void practiceCannotDecide() throws Exception {
        mvc.perform(post("/api/claims/{id}/decision", UUID.randomUUID()).with(practice())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\": \"APPROVED\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void reviewerCannotCreateOrSubmit() throws Exception {
        mvc.perform(post("/api/claims").with(reviewer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quarter\": \"2026-Q4\", \"patientPseudonym\": \"PSN-4711-AB\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/claims/{id}/submit", UUID.randomUUID()).with(reviewer())
                        .header("Idempotency-Key", "key-12345"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminHasNoAccessToClaims() throws Exception {
        mvc.perform(get("/api/claims").with(admin())).andExpect(status().isForbidden());
    }

    private static MockHttpServletRequestBuilder asPractice(MockHttpServletRequestBuilder request) {
        return request.with(practice());
    }
}
