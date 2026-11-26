package de.praxis.catalog.messaging;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    /**
     * Locks the next unpublished rows. SKIP LOCKED lets several replicas run the relay at the same time:
     * rows locked by one replica are skipped by the others instead of being sent twice.
     */
    @Query(value = """
            select * from outbox_event
            where published_at is null
            order by created_at
            limit :limit
            for update skip locked
            """, nativeQuery = true)
    List<OutboxEvent> lockNextBatch(@Param("limit") int limit);
}
