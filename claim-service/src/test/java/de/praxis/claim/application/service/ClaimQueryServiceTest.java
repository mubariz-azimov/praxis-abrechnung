package de.praxis.claim.application.service;

import de.praxis.claim.application.port.in.Actor;
import de.praxis.claim.application.port.in.ActorRole;
import de.praxis.claim.domain.Claim;
import de.praxis.claim.domain.ClaimStatus;
import de.praxis.claim.domain.DomainValidationException;
import de.praxis.claim.domain.TestClaims;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClaimQueryServiceTest {

    private final Fakes.InMemoryClaimRepository repository = new Fakes.InMemoryClaimRepository();
    private final ClaimQueryService service = new ClaimQueryService(repository, new ClaimLoader(repository));

    @Test
    void practiceSeesOnlyOwnClaims() {
        repository.save(TestClaims.draft());
        Claim foreign = Claim.create("praxis2", "p2@example.invalid", TestClaims.draft().patient(),
                TestClaims.Q4_2026, TestClaims.NOW);
        repository.save(foreign);

        var page = service.list(new Actor("praxis1", "x", ActorRole.PRACTICE), null, 0, 20);

        assertThat(page.content()).extracting(Claim::practiceId).containsOnly("praxis1");
    }

    @Test
    void reviewerSeesSubmittedByDefault() {
        repository.save(TestClaims.draft());
        repository.save(TestClaims.submitted());

        var page = service.list(new Actor("pruefer1", "x", ActorRole.REVIEWER), null, 0, 20);

        assertThat(page.content()).extracting(Claim::status).containsOnly(ClaimStatus.SUBMITTED);
    }

    @Test
    void reviewerCannotListDrafts() {
        assertThatThrownBy(() -> service.list(new Actor("pruefer1", "x", ActorRole.REVIEWER), ClaimStatus.DRAFT, 0, 20))
                .isInstanceOf(DomainValidationException.class);
    }
}
