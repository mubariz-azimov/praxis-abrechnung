package de.praxis.claim.application.port.out;

import de.praxis.claim.domain.DomainEvent;

/** Must take part in the caller's transaction (implemented with the outbox, ADR-0003). */
public interface ClaimEventPublisher {

    void publish(DomainEvent event);
}
