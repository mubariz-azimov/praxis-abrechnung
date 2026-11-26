package de.praxis.claim.domain.rule;

import de.praxis.claim.domain.TestClaims;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static de.praxis.claim.domain.TestClaims.CODE_03000;
import static de.praxis.claim.domain.TestClaims.catalog;
import static org.assertj.core.api.Assertions.assertThat;

class TreatmentDateInQuarterRuleTest {

    private final TreatmentDateInQuarterRule rule = new TreatmentDateInQuarterRule();

    @Test
    void passesForDateOnQuarterBoundary() {
        var claim = TestClaims.draftWithItem(CODE_03000, 1, LocalDate.of(2026, 12, 31));

        assertThat(rule.check(claim, catalog())).isEmpty();
    }

    @Test
    void reportsDateBeforeQuarter() {
        var claim = TestClaims.draftWithItem(CODE_03000, 1, LocalDate.of(2026, 9, 30));

        assertThat(rule.check(claim, catalog()))
                .singleElement()
                .extracting(RuleViolation::rule)
                .isEqualTo(TreatmentDateInQuarterRule.NAME);
    }
}
