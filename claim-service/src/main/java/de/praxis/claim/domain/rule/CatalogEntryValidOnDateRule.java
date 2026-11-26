package de.praxis.claim.domain.rule;

import de.praxis.claim.domain.CatalogSnapshot;
import de.praxis.claim.domain.Claim;

import java.util.List;

/** Unknown codes are reported by {@link CodeExistsRule}; this rule only checks existing entries. */
public final class CatalogEntryValidOnDateRule implements PlausibilityRule {

    public static final String NAME = "CODE_NOT_VALID_ON_DATE";

    @Override
    public List<RuleViolation> check(Claim claim, CatalogSnapshot catalog) {
        return claim.items().stream()
                .filter(item -> catalog.find(item.code())
                        .map(entry -> !entry.isValidOn(item.treatmentDate()))
                        .orElse(false))
                .map(item -> new RuleViolation(NAME, item.id(),
                        "Service code " + item.code() + " is not valid on " + item.treatmentDate()))
                .toList();
    }
}
