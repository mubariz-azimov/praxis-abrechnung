package de.praxis.notification.messaging;

import de.praxis.notification.persistence.DeadLetterEvent;
import de.praxis.notification.persistence.DeadLetterEventRepository;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

/** Logs and stores every message that ended up in the dead-letter topic (runbook: docs/08-betrieb.md). */
@Component
class DeadLetterListener {

    private static final Logger log = LoggerFactory.getLogger(DeadLetterListener.class);

    private final DeadLetterEventRepository repository;

    DeadLetterListener(DeadLetterEventRepository repository) {
        this.repository = repository;
    }

    @KafkaListener(topics = "${notification.dead-letter-topic}", groupId = "notification-service-dlt")
    void onDeadLetter(ConsumerRecord<String, String> record) {
        String topic = text(record, KafkaHeaders.DLT_ORIGINAL_TOPIC, record.topic());
        String error = text(record, KafkaHeaders.DLT_EXCEPTION_FQCN, "?") + ": "
                + text(record, KafkaHeaders.DLT_EXCEPTION_MESSAGE, "");
        Integer partition = number(record, KafkaHeaders.DLT_ORIGINAL_PARTITION) instanceof Integer p ? p : null;
        Long offset = number(record, KafkaHeaders.DLT_ORIGINAL_OFFSET) instanceof Long o ? o : null;
        int attempts = Integer.parseInt(text(record, KafkaErrorHandlingConfig.ATTEMPTS_HEADER, "1"));

        repository.save(new DeadLetterEvent(topic, partition, offset, record.key(), record.value(), error, attempts,
                Instant.now()));
        log.error("Message moved to DLT: topic={} key={} attempts={} error={}", topic, record.key(), attempts, error);
    }

    private static String text(ConsumerRecord<?, ?> record, String name, String fallback) {
        Header header = record.headers().lastHeader(name);
        return header == null ? fallback : new String(header.value(), StandardCharsets.UTF_8);
    }

    /** Kafka stores int headers in 4 bytes and long headers in 8 bytes. */
    private static Number number(ConsumerRecord<?, ?> record, String name) {
        Header header = record.headers().lastHeader(name);
        if (header == null) {
            return null;
        }
        ByteBuffer buffer = ByteBuffer.wrap(header.value());
        return header.value().length == Long.BYTES ? buffer.getLong() : buffer.getInt();
    }
}
