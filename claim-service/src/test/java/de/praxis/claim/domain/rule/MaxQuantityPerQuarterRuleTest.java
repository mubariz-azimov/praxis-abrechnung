package de.praxis.claim.domain.rule;

import de.praxis.claim.domain.TestClaims;
import org.junit.jupiter.api.Test;

import static de.praxis.claim.domain.TestClaims.CODE_03230;
import static de.praxis.claim.domain.TestClaims.IN_Q4;
import static de.praxis.claim.domain.TestClaims.catalog;
import static de.praxis.claim.domain.TestClaims.entry;
import static org.assertj.core.api.Assertions.assertThat;

class MaxQuantityPerQuarterRuleTest {

    private final MaxQuantityPerQuarterRule rule = new MaxQuantityPerQuarterRule();

    @Test
    void passesAtTheMaximum() {
        var claim = TestClaims.draftWithItem(CODE_03230, 2, IN_Q4);
        claim.addItem(CODE_03230, 2, IN_Q4.plusDays(1));

        assertThat(rule.check(claim, catalog(entry(CODE_03230, 1450, 4)))).isEmpty();
    }

    @Test
    void sumsQuantitiesOfTheSameCodeAcrossItems() {
        var claim = TestClaims.draftWithItem(CODE_03230, 3, IN_Q4);
        claim.addItem(CODE_03230, 2, IN_Q4.plusDays(1));

        assertThat(rule.check(claim, catalog(entry(CODE_03230, 1450, 4))))
                .singleElement()
                .extracting(RuleViolation::rule)
                .isEqualTo(MaxQuantityPerQuarterRule.NAME);
    }
}
