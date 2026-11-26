package de.praxis.claim.application.service;

import de.praxis.claim.application.port.CatalogUnavailableException;
import de.praxis.claim.application.port.IdempotencyKeyConflictException;
import de.praxis.claim.application.port.PlausibilityViolationException;
import de.praxis.claim.application.port.in.Actor;
import de.praxis.claim.application.port.in.ActorRole;
import de.praxis.claim.application.port.in.SubmitClaimUseCase.SubmitClaimCommand;
import de.praxis.claim.domain.Claim;
import de.praxis.claim.domain.ClaimStatus;
import de.praxis.claim.domain.Money;
import de.praxis.claim.domain.TestClaims;
import de.praxis.claim.domain.rule.PlausibilityRules;
import de.praxis.claim.domain.rule.RuleViolation;
import de.praxis.claim.domain.rule.TreatmentDateInQuarterRule;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static de.praxis.claim.domain.TestClaims.CODE_03000;
import static de.praxis.claim.domain.TestClaims.CODE_03230;
import static de.praxis.claim.domain.TestClaims.IN_Q4;
import static de.praxis.claim.domain.TestClaims.entry;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SubmitClaimServiceTest {

    private static final Actor PRACTICE = new Actor("praxis1", "praxis1@example.invalid", ActorRole.PRACTICE);

    private final Fakes.InMemoryClaimRepository repository = new Fakes.InMemoryClaimRepository();
    private final Fakes.FakeCatalog catalog = new Fakes.FakeCatalog()
            .with(entry(CODE_03000, 1234, 1))
            .with(entry(CODE_03230, 1450, 4));
    private final Fakes.InMemoryIdempotencyStore idempotencyStore = new Fakes.InMemoryIdempotencyStore();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private SubmitClaimService service;

    @BeforeEach
    void setUp() {
        var lookup = new CatalogLookupService(new Fakes.InMemoryCatalogReplica(), catalog);
        var plausibility = new PlausibilityCheckService(lookup, PlausibilityRules.all(), executor);
        service = new SubmitClaimService(repository, new ClaimLoader(repository), idempotencyStore, plausibility,
                Clock.fixed(TestClaims.NOW, ZoneOffset.UTC));
    }

    @Test
    void submitsPlausibleClaimAndFreezesPrices() {
        Claim draft = stored(TestClaims.draftWithItem(CODE_03000, 1, IN_Q4));
        draft.addItem(CODE_03230, 2, IN_Q4);
        repository.save(draft);

        Claim submitted = service.submit(new SubmitClaimCommand(PRACTICE, draft.id(), "key-0001"));

        assertThat(submitted.status()).isEqualTo(ClaimStatus.SUBMITTED);
        assertThat(submitted.totalAmount()).isEqualTo(Money.ofCents(1234 + 2 * 1450));
    }

    @Test
    void reportsAllViolationsAndKeepsDraft() {
        Claim draft = stored(TestClaims.draftWithItem(CODE_03000, 2, LocalDate.of(2026, 9, 30)));

        assertThatThrownBy(() -> service.submit(new SubmitClaimCommand(PRACTICE, draft.id(), "key-0002")))
                .isInstanceOfSatisfying(PlausibilityViolationException.class, ex ->
                        assertThat(ex.violations()).extracting(RuleViolation::rule)
                                .containsExactlyInAnyOrder(TreatmentDateInQuarterRule.NAME, "MAX_QUANTITY_EXCEEDED"));
        assertThat(repository.findById(draft.id()).orElseThrow().status()).isEqualTo(ClaimStatus.DRAFT);
    }

    @Test
    void repeatedRequestWithSameKeyDoesNotRunAgain() {
        Claim draft = stored(TestClaims.draftWithItem(CODE_03000, 1, IN_Q4));
        service.submit(new SubmitClaimCommand(PRACTICE, draft.id(), "key-0003"));
        int savesAfterFirst = repository.saves;
        int lookupsAfterFirst = catalog.calls.get();

        Claim replay = service.submit(new SubmitClaimCommand(PRACTICE, draft.id(), "key-0003"));

        assertThat(replay.status()).isEqualTo(ClaimStatus.SUBMITTED);
        assertThat(replay.history()).hasSize(2);
        assertThat(repository.saves).isEqualTo(savesAfterFirst);
        assertThat(catalog.calls.get()).isEqualTo(lookupsAfterFirst);
    }

    @Test
    void keyUsedForAnotherClaimIsRejected() {
        Claim first = stored(TestClaims.draftWithItem(CODE_03000, 1, IN_Q4));
        Claim second = stored(TestClaims.draftWithItem(CODE_03000, 1, IN_Q4));
        service.submit(new SubmitClaimCommand(PRACTICE, first.id(), "key-0004"));

        assertThatThrownBy(() -> service.submit(new SubmitClaimCommand(PRACTICE, second.id(), "key-0004")))
                .isInstanceOf(IdempotencyKeyConflictException.class);
    }

    @Test
    void catalogueOutagePropagatesFromVirtualThread() {
        Claim draft = stored(TestClaims.draftWithItem(CODE_03000, 1, IN_Q4));
        catalog.failure = new CatalogUnavailableException("down", null);

        assertThatThrownBy(() -> service.submit(new SubmitClaimCommand(PRACTICE, draft.id(), "key-0005")))
                .isInstanceOf(CatalogUnavailableException.class);
    }

    @AfterEach
    void tearDown() {
        executor.close();
    }

    private Claim stored(Claim claim) {
        return repository.save(claim);
    }
}
