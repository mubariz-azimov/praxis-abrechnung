package de.praxis.notification.messaging;

import java.util.UUID;

/** ClaimDecided as this service reads it. Tolerant reader: unknown fields are ignored. */
public record ClaimDecidedMessage(UUID eventId, String eventType, int schemaVersion, Payload payload) {

    public static final String EVENT_TYPE = "ClaimDecided";

    public record Payload(UUID claimId, String practiceId, String practiceEmail, String decision, String reason,
                          long totalAmountCents) {
    }
}
