package de.praxis.claim.adapter.out.messaging;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

interface OutboxEventJpaRepository extends JpaRepository<OutboxEventEntity, UUID> {
}
