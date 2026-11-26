package de.praxis.claim.application.port.out;

import de.praxis.claim.domain.ClaimStatus;

/** Both fields are optional (null = no restriction). */
public record ClaimFilter(String practiceId, ClaimStatus status) {
}
