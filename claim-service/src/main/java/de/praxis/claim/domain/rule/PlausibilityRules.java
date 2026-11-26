package de.praxis.claim.domain.rule;

import java.util.List;

public final class PlausibilityRules {

    private PlausibilityRules() {
    }

    public static List<PlausibilityRule> all() {
        return List.of(
                new CodeExistsRule(),
                new TreatmentDateInQuarterRule(),
                new CatalogEntryValidOnDateRule(),
                new MaxQuantityPerQuarterRule());
    }
}
