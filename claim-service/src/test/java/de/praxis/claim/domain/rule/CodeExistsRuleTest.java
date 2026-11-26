package de.praxis.claim.domain.rule;

import de.praxis.claim.domain.Claim;
import de.praxis.claim.domain.TestClaims;
import org.junit.jupiter.api.Test;

import static de.praxis.claim.domain.TestClaims.CODE_03000;
import static de.praxis.claim.domain.TestClaims.IN_Q4;
import static de.praxis.claim.domain.TestClaims.catalog;
import static de.praxis.claim.domain.TestClaims.entry;
import static org.assertj.core.api.Assertions.assertThat;

class CodeExistsRuleTest {

    private final CodeExistsRule rule = new CodeExistsRule();

    @Test
    void passesForKnownCode() {
        Claim claim = TestClaims.draftWithItem(CODE_03000, 1, IN_Q4);

        assertThat(rule.check(claim, catalog(entry(CODE_03000, 1234, 1)))).isEmpty();
    }

    @Test
    void reportsUnknownCode() {
        Claim claim = TestClaims.draftWithItem(CODE_03000, 1, IN_Q4);

        assertThat(rule.check(claim, catalog()))
                .singleElement()
                .satisfies(v -> {
                    assertThat(v.rule()).isEqualTo(CodeExistsRule.NAME);
                    assertThat(v.itemId()).isEqualTo(claim.items().getFirst().id());
                });
    }
}
