package de.praxis.claim.domain.rule;

import de.praxis.claim.domain.CatalogEntry;
import de.praxis.claim.domain.CatalogSnapshot;
import de.praxis.claim.domain.Claim;
import de.praxis.claim.domain.ClaimItem;
import de.praxis.claim.domain.ServiceCode;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public final class MaxQuantityPerQuarterRule implements PlausibilityRule {

    public static final String NAME = "MAX_QUANTITY_EXCEEDED";

    @Override
    public List<RuleViolation> check(Claim claim, CatalogSnapshot catalog) {
        Map<ServiceCode, Integer> totals = claim.items().stream()
                .collect(Collectors.groupingBy(ClaimItem::code, Collectors.summingInt(ClaimItem::quantity)));
        return totals.entrySet().stream()
                .flatMap(total -> violation(total.getKey(), total.getValue(), catalog.find(total.getKey())).stream())
                .toList();
    }

    private static Optional<RuleViolation> violation(ServiceCode code, int quantity, Optional<CatalogEntry> entry) {
        return entry
                .filter(e -> quantity > e.maxPerQuarter())
                .map(e -> new RuleViolation(NAME, null,
                        "Service code " + code + " billed " + quantity + " times, maximum is " + e.maxPerQuarter()));
    }
}
