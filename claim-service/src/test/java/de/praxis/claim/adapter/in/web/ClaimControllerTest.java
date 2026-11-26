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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ClaimController.class)
@Import(CurrentActorResolver.class)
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

        mvc.perform(post("/api/claims/{id}/decision", UUID.randomUUID())
                        .header("X-User-Id", "pruefer1").header("X-User-Role", "REVIEWER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"decision": "APPROVED"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("https://praxis-abrechnung.example/problems/invalid-state"));
    }

    private static MockHttpServletRequestBuilder asPractice(MockHttpServletRequestBuilder request) {
        return request.header("X-User-Id", "praxis1").header("X-User-Role", "PRACTICE");
    }
}
