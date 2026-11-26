package de.praxis.claim.adapter.out.messaging;

import java.time.Instant;
import java.util.UUID;

/** Published language of the claim context, schema version 1. */
record ClaimDecidedPayload(UUID claimId, String practiceId, String practiceEmail, String decision, String reason,
                           long totalAmountCents, Instant decidedAt) {

    static final String EVENT_TYPE = "ClaimDecided";
    static final int SCHEMA_VERSION = 1;
}
