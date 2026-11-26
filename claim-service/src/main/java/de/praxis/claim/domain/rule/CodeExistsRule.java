package de.praxis.claim.domain.rule;

import de.praxis.claim.domain.CatalogSnapshot;
import de.praxis.claim.domain.Claim;

import java.util.List;

public final class CodeExistsRule implements PlausibilityRule {

    public static final String NAME = "UNKNOWN_CODE";

    @Override
    public List<RuleViolation> check(Claim claim, CatalogSnapshot catalog) {
        return claim.items().stream()
                .filter(item -> catalog.find(item.code()).isEmpty())
                .map(item -> new RuleViolation(NAME, item.id(), "Service code " + item.code() + " does not exist"))
                .toList();
    }
}
