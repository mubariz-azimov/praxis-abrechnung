package de.praxis.claim.adapter.out.messaging;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("claim.messaging")
record MessagingProperties(String claimDecidedTopic, int topicPartitions, int relayBatchSize, Duration sendTimeout) {
}
