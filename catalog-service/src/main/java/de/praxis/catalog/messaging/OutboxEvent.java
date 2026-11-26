package de.praxis.catalog.messaging;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** A row in the transactional outbox (ADR-0003). */
@Entity
@Table(name = "outbox_event")
public class OutboxEvent {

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

    protected OutboxEvent() {
    }

    OutboxEvent(UUID id, String aggregateId, String topic, String eventType, String payload, String traceparent,
                Instant createdAt) {
        this.id = id;
        this.aggregateId = aggregateId;
        this.topic = topic;
        this.eventType = eventType;
        this.payload = payload;
        this.traceparent = traceparent;
        this.createdAt = createdAt;
    }

    String getAggregateId() {
        return aggregateId;
    }

    String getTopic() {
        return topic;
    }

    String getPayload() {
        return payload;
    }

    String getTraceparent() {
        return traceparent;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }

    void markPublished(Instant when) {
        this.publishedAt = when;
    }
}
