package de.praxis.claim.domain;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static de.praxis.claim.domain.TestClaims.CODE_03000;
import static de.praxis.claim.domain.TestClaims.CODE_03230;
import static de.praxis.claim.domain.TestClaims.IN_Q4;
import static de.praxis.claim.domain.TestClaims.NOW;
import static de.praxis.claim.domain.TestClaims.catalog;
import static de.praxis.claim.domain.TestClaims.entry;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClaimTest {

    @Test
    void newClaimIsDraftWithCreationInHistory() {
        Claim claim = TestClaims.draft();

        assertThat(claim.status()).isEqualTo(ClaimStatus.DRAFT);
        assertThat(claim.history()).containsExactly(
                new StatusChange(null, ClaimStatus.DRAFT, "praxis1", NOW, null));
    }

    @Test
    void addsAndRemovesItemsInDraft() {
        Claim claim = TestClaims.draft();
        ClaimItem item = claim.addItem(CODE_03000, 2, IN_Q4);

        claim.removeItem(item.id());

        assertThat(claim.items()).isEmpty();
    }

    @Test
    void removingUnknownItemFails() {
        Claim claim = TestClaims.draft();

        assertThatThrownBy(() -> claim.removeItem(UUID.randomUUID())).isInstanceOf(DomainValidationException.class);
    }

    @Test
    void quantityMustBeAtLeastOne() {
        Claim claim = TestClaims.draft();

        assertThatThrownBy(() -> claim.addItem(CODE_03000, 0, IN_Q4)).isInstanceOf(DomainValidationException.class);
    }

    @Test
    void submitFreezesPricesAndComputesTotal() {
        Claim claim = TestClaims.draftWithItem(CODE_03000, 1, IN_Q4);
        claim.addItem(CODE_03230, 2, IN_Q4);

        claim.submit(catalog(entry(CODE_03000, 1234, 1), entry(CODE_03230, 1450, 4)), "praxis1", NOW);

        assertThat(claim.status()).isEqualTo(ClaimStatus.SUBMITTED);
        assertThat(claim.items()).extracting(ClaimItem::frozenPrice)
                .containsExactly(Money.ofCents(1234), Money.ofCents(1450));
        assertThat(claim.totalAmount()).isEqualTo(Money.ofCents(1234 + 2 * 1450));
        assertThat(claim.history()).last()
                .isEqualTo(new StatusChange(ClaimStatus.DRAFT, ClaimStatus.SUBMITTED, "praxis1", NOW, null));
    }

    @Test
    void submitWithoutItemsFails() {
        Claim claim = TestClaims.draft();

        assertThatThrownBy(() -> claim.submit(catalog(), "praxis1", NOW))
                .isInstanceOf(DomainValidationException.class);
        assertThat(claim.status()).isEqualTo(ClaimStatus.DRAFT);
    }

    @Test
    void submitWithoutValidCatalogEntryFails() {
        Claim claim = TestClaims.draftWithItem(CODE_03000, 1, IN_Q4);

        assertThatThrownBy(() -> claim.submit(catalog(), "praxis1", NOW))
                .isInstanceOf(DomainValidationException.class);
    }

    @Test
    void itemsCannotChangeAfterSubmit() {
        Claim claim = TestClaims.submitted();
        UUID itemId = claim.items().getFirst().id();

        assertThatThrownBy(() -> claim.addItem(CODE_03000, 1, IN_Q4))
                .isInstanceOf(InvalidStatusTransitionException.class);
        assertThatThrownBy(() -> claim.removeItem(itemId))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }

    @Test
    void submittedClaimCannotBeSubmittedAgain() {
        Claim claim = TestClaims.submitted();

        assertThatThrownBy(() -> claim.submit(catalog(entry(CODE_03000, 1234, 1)), "praxis1", NOW))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }

    @Test
    void approveRecordsHistoryAndRaisesEvent() {
        Claim claim = TestClaims.submitted();

        claim.approve("pruefer1", NOW);

        assertThat(claim.status()).isEqualTo(ClaimStatus.APPROVED);
        assertThat(claim.history()).last()
                .isEqualTo(new StatusChange(ClaimStatus.SUBMITTED, ClaimStatus.APPROVED, "pruefer1", NOW, null));
        assertThat(claim.pullEvents()).containsExactly(new ClaimDecided(claim.id(), "praxis1",
                "praxis1@example.invalid", Decision.APPROVED, null, Money.ofCents(1234), NOW));
        assertThat(claim.pullEvents()).isEmpty();
    }

    @Test
    void rejectRequiresReason() {
        Claim claim = TestClaims.submitted();

        assertThatThrownBy(() -> claim.reject("pruefer1", "  ", NOW)).isInstanceOf(DomainValidationException.class);
        assertThat(claim.status()).isEqualTo(ClaimStatus.SUBMITTED);
    }

    @Test
    void rejectStoresReason() {
        Claim claim = TestClaims.submitted();

        claim.reject("pruefer1", "Diagnose fehlt", NOW);

        assertThat(claim.status()).isEqualTo(ClaimStatus.REJECTED);
        assertThat(claim.history()).last().extracting(StatusChange::reason).isEqualTo("Diagnose fehlt");
    }

    @Test
    void draftCannotBeDecided() {
        Claim claim = TestClaims.draftWithItem(CODE_03000, 1, IN_Q4);

        assertThatThrownBy(() -> claim.approve("pruefer1", NOW)).isInstanceOf(InvalidStatusTransitionException.class);
    }

    @Test
    void decidedClaimCannotBeDecidedAgain() {
        Claim claim = TestClaims.submitted();
        claim.approve("pruefer1", NOW);

        assertThatThrownBy(() -> claim.reject("pruefer2", "zu spät", NOW))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }
}
