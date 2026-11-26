package de.praxis.catalog.messaging;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
class KafkaTopicConfig {

    /**
     * Log-compacted: Kafka keeps at least the latest event per code forever, so a new consumer can
     * rebuild its complete replica by reading the topic from the beginning (ADR-0004).
     */
    @Bean
    NewTopic catalogItemChangedTopic(MessagingProperties properties) {
        return TopicBuilder.name(properties.itemChangedTopic())
                .partitions(properties.topicPartitions())
                .replicas(1)
                .compact()
                .build();
    }
}
