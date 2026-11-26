package de.praxis.notification.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** A message that failed after all retries. Kept for analysis and manual redelivery (docs/08-betrieb.md). */
@Entity
@Table(name = "dead_letter_event")
public class DeadLetterEvent {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String topic;

    @Column(name = "kafka_partition")
    private Integer kafkaPartition;

    @Column(name = "kafka_offset")
    private Long kafkaOffset;

    @Column(name = "message_key")
    private String messageKey;

    private String payload;

    private String error;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "failed_at", nullable = false)
    private Instant failedAt;

    protected DeadLetterEvent() {
    }

    public DeadLetterEvent(String topic, Integer kafkaPartition, Long kafkaOffset, String messageKey, String payload,
                           String error, int attempts, Instant failedAt) {
        this.id = UUID.randomUUID();
        this.topic = topic;
        this.kafkaPartition = kafkaPartition;
        this.kafkaOffset = kafkaOffset;
        this.messageKey = messageKey;
        this.payload = payload;
        this.error = error;
        this.attempts = attempts;
        this.failedAt = failedAt;
    }

    public String getMessageKey() {
        return messageKey;
    }

    public String getPayload() {
        return payload;
    }

    public String getError() {
        return error;
    }

    public int getAttempts() {
        return attempts;
    }
}
