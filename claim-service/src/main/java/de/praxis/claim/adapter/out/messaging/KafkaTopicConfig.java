package de.praxis.claim.adapter.out.messaging;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
class KafkaTopicConfig {

    /** Key = claimId: all events of one claim go to the same partition and stay in order. */
    @Bean
    NewTopic claimDecidedTopic(MessagingProperties properties) {
        return TopicBuilder.name(properties.claimDecidedTopic())
                .partitions(properties.topicPartitions())
                .replicas(1)
                .build();
    }
}
