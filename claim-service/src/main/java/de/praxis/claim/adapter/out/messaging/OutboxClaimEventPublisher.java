package de.praxis.claim.adapter.out.messaging;

import de.praxis.claim.application.port.out.ClaimEventPublisher;
import de.praxis.claim.domain.ClaimDecided;
import de.praxis.claim.domain.DomainEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

/** Writes events into the outbox table inside the caller's transaction instead of sending them (ADR-0003). */
@Component
class OutboxClaimEventPublisher implements ClaimEventPublisher {

    private final OutboxEventJpaRepository outbox;
    private final JsonMapper jsonMapper;
    private final MessagingProperties properties;

    OutboxClaimEventPublisher(OutboxEventJpaRepository outbox, JsonMapper jsonMapper,
                              MessagingProperties properties) {
        this.outbox = outbox;
        this.jsonMapper = jsonMapper;
        this.properties = properties;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void publish(DomainEvent event) {
        switch (event) {
            case ClaimDecided decided -> write(decided);
        }
    }

    private void write(ClaimDecided event) {
        var payload = new ClaimDecidedPayload(event.claimId().value(), event.practiceId(), event.practiceEmail(),
                event.decision().name(), event.reason(), event.totalAmount().cents(), event.decidedAt());
        var envelope = new EventEnvelope(UUID.randomUUID(), ClaimDecidedPayload.EVENT_TYPE,
                ClaimDecidedPayload.SCHEMA_VERSION, event.decidedAt(), payload);
        // Key = claimId (partition key per aggregate, keeps the order of one claim's events).
        outbox.save(new OutboxEventEntity(envelope.eventId(), event.claimId().toString(),
                properties.claimDecidedTopic(), envelope.eventType(), jsonMapper.writeValueAsString(envelope),
                TraceContext.currentTraceparent(), event.decidedAt()));
    }
}
