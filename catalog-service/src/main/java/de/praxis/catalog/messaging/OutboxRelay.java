package de.praxis.catalog.messaging;

import io.opentelemetry.context.Scope;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Publishes outbox rows to Kafka. Delivery is at-least-once: if the process dies after sending but
 * before the commit, the row is sent again, so consumers must be idempotent.
 */
@Component
class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxEventRepository outbox;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final MessagingProperties properties;

    OutboxRelay(OutboxEventRepository outbox, KafkaTemplate<String, String> kafkaTemplate,
                MessagingProperties properties) {
        this.outbox = outbox;
        this.kafkaTemplate = kafkaTemplate;
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${catalog.messaging.relay-interval}",
            initialDelayString = "${catalog.messaging.relay-interval}")
    @Transactional
    public void publishPending() {
        List<OutboxEvent> batch = outbox.lockNextBatch(properties.relayBatchSize());
        for (OutboxEvent event : batch) {
            send(event);
            event.markPublished(Instant.now());
        }
        if (!batch.isEmpty()) {
            log.info("Published {} outbox event(s)", batch.size());
        }
    }

    private void send(OutboxEvent event) {
        try (Scope ignored = TraceContext.restore(event.getTraceparent()).makeCurrent()) {
            kafkaTemplate.send(event.getTopic(), event.getAggregateId(), event.getPayload())
                    .get(properties.sendTimeout().toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while publishing outbox event", e);
        } catch (ExecutionException | TimeoutException e) {
            // Rolls back the batch; the rows stay unpublished and are retried on the next run.
            throw new IllegalStateException("Kafka send failed, will retry", e);
        }
    }
}
