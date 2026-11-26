package de.praxis.claim.domain;

import java.time.Instant;

/** One entry of the audit trail. {@code from} is null for the creation entry. */
public record StatusChange(ClaimStatus from, ClaimStatus to, String changedBy, Instant changedAt, String reason) {
}
