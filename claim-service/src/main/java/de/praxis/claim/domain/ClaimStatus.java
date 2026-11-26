package de.praxis.claim.domain;

import java.util.Set;

/** State machine of a claim: DRAFT → SUBMITTED → APPROVED | REJECTED. */
public enum ClaimStatus {
    DRAFT,
    SUBMITTED,
    APPROVED,
    REJECTED;

    public boolean canTransitionTo(ClaimStatus target) {
        return allowedNext().contains(target);
    }

    private Set<ClaimStatus> allowedNext() {
        return switch (this) {
            case DRAFT -> Set.of(SUBMITTED);
            case SUBMITTED -> Set.of(APPROVED, REJECTED);
            case APPROVED, REJECTED -> Set.of();
        };
    }
}
