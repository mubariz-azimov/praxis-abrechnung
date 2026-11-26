package de.praxis.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("notification")
public record NotificationProperties(String mailFrom, String claimDecidedTopic, String deadLetterTopic,
                                     int topicPartitions, Retry retry) {

    /** Blocking retries with exponential backoff, then dead-letter topic. */
    public record Retry(int maxRetries, Duration initialInterval, double multiplier) {
    }
}
