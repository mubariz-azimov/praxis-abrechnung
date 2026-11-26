package de.praxis.claim.adapter.out.messaging;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "outbox_event")
class OutboxEventEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(name = "aggregate_id", nullable = false)
    private String aggregateId;

    @Column(nullable = false)
    private String topic;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(nullable = false)
    private String payload;

    private String traceparent;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Transient
    private boolean isNew;

    protected OutboxEventEntity() {
    }

    OutboxEventEntity(UUID id, String aggregateId, String topic, String eventType, String payload,
                      String traceparent, Instant createdAt) {
        this.id = id;
        this.aggregateId = aggregateId;
        this.topic = topic;
        this.eventType = eventType;
        this.payload = payload;
        this.traceparent = traceparent;
        this.createdAt = createdAt;
        this.isNew = true;
    }

    @Override
    public UUID getId() {
        return id;
    }

    String getAggregateId() {
        return aggregateId;
    }

    String getTopic() {
        return topic;
    }

    String getEventType() {
        return eventType;
    }

    String getPayload() {
        return payload;
    }

    String getTraceparent() {
        return traceparent;
    }

    Instant getPublishedAt() {
        return publishedAt;
    }

    void markPublished(Instant when) {
        this.publishedAt = when;
    }

    /** New rows are persisted directly instead of merged, which saves a SELECT per event. */
    @Override
    public boolean isNew() {
        return isNew;
    }
}
