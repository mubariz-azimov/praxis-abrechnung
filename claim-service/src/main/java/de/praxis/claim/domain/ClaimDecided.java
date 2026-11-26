package de.praxis.claim.domain;

import java.time.Instant;

public record ClaimDecided(ClaimId claimId, String practiceId, String practiceEmail, Decision decision,
                           String reason, Money totalAmount, Instant decidedAt) implements DomainEvent {
}
