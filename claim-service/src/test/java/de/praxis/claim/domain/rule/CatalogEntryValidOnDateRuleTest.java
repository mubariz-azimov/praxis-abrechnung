package de.praxis.claim.domain.rule;

import de.praxis.claim.domain.CatalogEntry;
import de.praxis.claim.domain.Money;
import de.praxis.claim.domain.TestClaims;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static de.praxis.claim.domain.TestClaims.CODE_03000;
import static de.praxis.claim.domain.TestClaims.catalog;
import static org.assertj.core.api.Assertions.assertThat;

class CatalogEntryValidOnDateRuleTest {

    private final CatalogEntryValidOnDateRule rule = new CatalogEntryValidOnDateRule();
    private final CatalogEntry endsOctober = new CatalogEntry(CODE_03000, Money.ofCents(890),
            LocalDate.of(2026, 1, 1), LocalDate.of(2026, 10, 31), 1, 1);

    @Test
    void passesOnLastValidDay() {
        var claim = TestClaims.draftWithItem(CODE_03000, 1, LocalDate.of(2026, 10, 31));

        assertThat(rule.check(claim, catalog(endsOctober))).isEmpty();
    }

    @Test
    void reportsDateAfterValidity() {
        var claim = TestClaims.draftWithItem(CODE_03000, 1, LocalDate.of(2026, 11, 1));

        assertThat(rule.check(claim, catalog(endsOctober)))
                .singleElement()
                .extracting(RuleViolation::rule)
                .isEqualTo(CatalogEntryValidOnDateRule.NAME);
    }

    @Test
    void ignoresUnknownCodes() {
        var claim = TestClaims.draftWithItem(CODE_03000, 1, LocalDate.of(2026, 11, 1));

        assertThat(rule.check(claim, catalog())).isEmpty();
    }
}
