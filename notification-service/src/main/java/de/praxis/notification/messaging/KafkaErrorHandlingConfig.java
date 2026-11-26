package de.praxis.notification.messaging;

import de.praxis.notification.config.NotificationProperties;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.header.internals.RecordHeaders;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import tools.jackson.core.JacksonException;

import java.nio.charset.StandardCharsets;

@Configuration
class KafkaErrorHandlingConfig {

    static final String ATTEMPTS_HEADER = "x-delivery-attempts";

    /**
     * Retries with exponential backoff and a limit; afterwards the record goes to the dead-letter topic
     * (same partition). Messages that can never succeed (invalid JSON, missing fields) skip the retries.
     */
    @Bean
    DefaultErrorHandler errorHandler(KafkaTemplate<String, String> kafkaTemplate, NotificationProperties properties) {
        NotificationProperties.Retry retry = properties.retry();
        var recoverer = new DeadLetterPublishingRecoverer(kafkaTemplate,
                (record, exception) -> new TopicPartition(properties.deadLetterTopic(), record.partition()));
        recoverer.setHeadersFunction((record, exception) -> {
            int attempts = isPermanent(exception) ? 1 : retry.maxRetries() + 1;
            return new RecordHeaders().add(ATTEMPTS_HEADER, Integer.toString(attempts).getBytes(StandardCharsets.UTF_8));
        });
        var backOff = new ExponentialBackOffWithMaxRetries(retry.maxRetries());
        backOff.setInitialInterval(retry.initialInterval().toMillis());
        backOff.setMultiplier(retry.multiplier());
        var handler = new DefaultErrorHandler(recoverer, backOff);
        handler.addNotRetryableExceptions(JacksonException.class, InvalidMessageException.class);
        return handler;
    }

    @Bean
    NewTopic deadLetterTopic(NotificationProperties properties) {
        return TopicBuilder.name(properties.deadLetterTopic())
                .partitions(properties.topicPartitions())
                .replicas(1)
                .build();
    }

    private static boolean isPermanent(Throwable exception) {
        for (Throwable t = exception; t != null; t = t.getCause()) {
            if (t instanceof JacksonException || t instanceof InvalidMessageException) {
                return true;
            }
        }
        return false;
    }
}
