package de.praxis.claim.domain;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class ClaimStatusTest {

    @ParameterizedTest
    @CsvSource({
            "DRAFT, SUBMITTED, true",
            "SUBMITTED, APPROVED, true",
            "SUBMITTED, REJECTED, true",
            "DRAFT, APPROVED, false",
            "DRAFT, REJECTED, false",
            "SUBMITTED, DRAFT, false",
            "APPROVED, REJECTED, false",
            "REJECTED, APPROVED, false",
            "APPROVED, SUBMITTED, false"
    })
    void allowsOnlyDefinedTransitions(ClaimStatus from, ClaimStatus to, boolean allowed) {
        assertThat(from.canTransitionTo(to)).isEqualTo(allowed);
    }
}
