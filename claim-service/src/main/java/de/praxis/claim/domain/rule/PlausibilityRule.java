package de.praxis.claim.domain.rule;

import de.praxis.claim.domain.CatalogSnapshot;
import de.praxis.claim.domain.Claim;

import java.util.List;

/** One plausibility check run on submit. Stateless and side-effect free, so rules can run in parallel. */
public interface PlausibilityRule {

    List<RuleViolation> check(Claim claim, CatalogSnapshot catalog);
}
