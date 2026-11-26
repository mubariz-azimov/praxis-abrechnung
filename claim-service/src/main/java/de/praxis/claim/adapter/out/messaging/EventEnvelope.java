package de.praxis.claim.adapter.out.messaging;

import java.time.Instant;
import java.util.UUID;

/** Envelope of every published event. Consumers read it as tolerant readers. */
record EventEnvelope(UUID eventId, String eventType, int schemaVersion, Instant occurredAt, Object payload) {
}
