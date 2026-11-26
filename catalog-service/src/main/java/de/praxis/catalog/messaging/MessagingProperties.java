package de.praxis.catalog.messaging;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("catalog.messaging")
public record MessagingProperties(String itemChangedTopic, int topicPartitions, int relayBatchSize,
                                  Duration sendTimeout) {
}
