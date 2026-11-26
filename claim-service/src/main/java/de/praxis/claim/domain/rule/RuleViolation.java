package de.praxis.claim.domain.rule;

import java.util.UUID;

/** A failed plausibility rule. {@code itemId} is null when the violation concerns the whole claim. */
public record RuleViolation(String rule, UUID itemId, String message) {
}
