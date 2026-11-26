package de.praxis.claim.domain.rule;

import de.praxis.claim.domain.CatalogSnapshot;
import de.praxis.claim.domain.Claim;

import java.util.List;

public final class TreatmentDateInQuarterRule implements PlausibilityRule {

    public static final String NAME = "DATE_OUTSIDE_QUARTER";

    @Override
    public List<RuleViolation> check(Claim claim, CatalogSnapshot catalog) {
        return claim.items().stream()
                .filter(item -> !claim.quarter().contains(item.treatmentDate()))
                .map(item -> new RuleViolation(NAME, item.id(),
                        "Treatment date " + item.treatmentDate() + " is outside quarter " + claim.quarter()))
                .toList();
    }
}
