package de.praxis.claim.application.service;

import de.praxis.claim.application.port.ClaimNotFoundException;
import de.praxis.claim.application.port.in.Actor;
import de.praxis.claim.application.port.in.ActorRole;
import de.praxis.claim.application.port.in.CreateClaimUseCase.CreateClaimCommand;
import de.praxis.claim.application.port.in.DecideClaimUseCase.DecideClaimCommand;
import de.praxis.claim.application.port.in.ManageItemsUseCase.AddItemCommand;
import de.praxis.claim.application.port.in.ManageItemsUseCase.RemoveItemCommand;
import de.praxis.claim.domain.Claim;
import de.praxis.claim.domain.ClaimDecided;
import de.praxis.claim.domain.ClaimStatus;
import de.praxis.claim.domain.Decision;
import de.praxis.claim.domain.DomainValidationException;
import de.praxis.claim.domain.TestClaims;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.ZoneOffset;

import static de.praxis.claim.domain.TestClaims.IN_Q4;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClaimCommandServiceTest {

    private static final Actor PRACTICE = new Actor("praxis1", "praxis1@example.invalid", ActorRole.PRACTICE);
    private static final Actor OTHER_PRACTICE = new Actor("praxis2", "praxis2@example.invalid", ActorRole.PRACTICE);
    private static final Actor REVIEWER = new Actor("pruefer1", "pruefer1@example.invalid", ActorRole.REVIEWER);

    private final Fakes.InMemoryClaimRepository repository = new Fakes.InMemoryClaimRepository();
    private final Fakes.RecordingEventPublisher events = new Fakes.RecordingEventPublisher();
    private final ClaimCommandService service = new ClaimCommandService(repository, new ClaimLoader(repository),
            events, Clock.fixed(TestClaims.NOW, ZoneOffset.UTC));

    @Test
    void createsDraftForThePractice() {
        Claim claim = service.create(new CreateClaimCommand(PRACTICE, "2026-Q4", "PSN-4711-AB"));

        assertThat(claim.status()).isEqualTo(ClaimStatus.DRAFT);
        assertThat(claim.practiceId()).isEqualTo("praxis1");
        assertThat(claim.practiceEmail()).isEqualTo("praxis1@example.invalid");
    }

    @Test
    void addsAndRemovesItems() {
        Claim claim = service.create(new CreateClaimCommand(PRACTICE, "2026-Q4", "PSN-4711-AB"));

        Claim withItem = service.addItem(new AddItemCommand(PRACTICE, claim.id(), "03000", 1, IN_Q4));
        Claim withoutItem = service.removeItem(
                new RemoveItemCommand(PRACTICE, claim.id(), withItem.items().getFirst().id()));

        assertThat(withItem.items()).hasSize(1);
        assertThat(withoutItem.items()).isEmpty();
    }

    @Test
    void otherPracticeCannotSeeTheClaim() {
        Claim claim = service.create(new CreateClaimCommand(PRACTICE, "2026-Q4", "PSN-4711-AB"));

        assertThatThrownBy(() -> service.addItem(new AddItemCommand(OTHER_PRACTICE, claim.id(), "03000", 1, IN_Q4)))
                .isInstanceOf(ClaimNotFoundException.class);
    }

    @Test
    void reviewerCannotSeeDrafts() {
        Claim claim = service.create(new CreateClaimCommand(PRACTICE, "2026-Q4", "PSN-4711-AB"));

        assertThatThrownBy(() -> service.decide(new DecideClaimCommand(REVIEWER, claim.id(), Decision.APPROVED, null)))
                .isInstanceOf(ClaimNotFoundException.class);
    }

    @Test
    void decisionPublishesEvent() {
        Claim submitted = repository.save(TestClaims.submitted());

        Claim decided = service.decide(new DecideClaimCommand(REVIEWER, submitted.id(), Decision.REJECTED, "Doppelt"));

        assertThat(decided.status()).isEqualTo(ClaimStatus.REJECTED);
        assertThat(events.published).singleElement().isInstanceOfSatisfying(ClaimDecided.class, event -> {
            assertThat(event.decision()).isEqualTo(Decision.REJECTED);
            assertThat(event.reason()).isEqualTo("Doppelt");
        });
    }

    @Test
    void rejectionWithoutReasonPublishesNothing() {
        Claim submitted = repository.save(TestClaims.submitted());

        assertThatThrownBy(() -> service.decide(
                new DecideClaimCommand(REVIEWER, submitted.id(), Decision.REJECTED, null)))
                .isInstanceOf(DomainValidationException.class);
        assertThat(events.published).isEmpty();
    }
}
