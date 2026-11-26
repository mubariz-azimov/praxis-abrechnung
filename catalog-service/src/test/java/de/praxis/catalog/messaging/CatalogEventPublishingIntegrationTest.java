package de.praxis.catalog.messaging;

import de.praxis.catalog.service.CatalogService;
import de.praxis.catalog.service.UpsertCatalogItemCommand;
import de.praxis.catalog.support.InfrastructureTestcontainers;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.ConfigEntry;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.config.ConfigResource;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.KafkaAdmin;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import(InfrastructureTestcontainers.class)
class CatalogEventPublishingIntegrationTest {

    @Autowired
    private CatalogService catalogService;
    @Autowired
    private OutboxEventRepository outbox;
    @Autowired
    private KafkaAdmin kafkaAdmin;
    @Autowired
    private JsonMapper jsonMapper;

    @Test
    void changeTravelsFromOutboxToKafkaKeyedByCode() {
        catalogService.upsert(new UpsertCatalogItemCommand("40300", "Outbox test", 777,
                LocalDate.of(2026, 1, 1), null, 3));

        List<ConsumerRecord<String, String>> received = new ArrayList<>();
        try (KafkaConsumer<String, String> consumer = consumer()) {
            consumer.subscribe(List.of("catalog.item-changed"));
            await().atMost(Duration.ofSeconds(20)).until(() -> {
                consumer.poll(Duration.ofMillis(200)).forEach(received::add);
                return received.stream().anyMatch(r -> "40300".equals(r.key()));
            });
        }

        ConsumerRecord<String, String> record = received.stream().filter(r -> "40300".equals(r.key())).findFirst()
                .orElseThrow();
        JsonNode envelope = jsonMapper.readTree(record.value());
        assertThat(envelope.get("eventType").asString()).isEqualTo("CatalogItemChanged");
        assertThat(envelope.get("schemaVersion").asInt()).isEqualTo(1);
        assertThat(envelope.get("payload").get("priceCents").asLong()).isEqualTo(777);
        assertThat(outbox.findAll()).allSatisfy(row -> assertThat(row.getPublishedAt()).isNotNull());
    }

    @Test
    void topicIsLogCompacted() throws Exception {
        try (AdminClient admin = AdminClient.create(kafkaAdmin.getConfigurationProperties())) {
            var resource = new ConfigResource(ConfigResource.Type.TOPIC, "catalog.item-changed");
            ConfigEntry cleanup = admin.describeConfigs(List.of(resource)).all().get().get(resource)
                    .get("cleanup.policy");
            assertThat(cleanup.value()).isEqualTo("compact");
        }
    }

    private KafkaConsumer<String, String> consumer() {
        Map<String, Object> config = new java.util.HashMap<>(kafkaAdmin.getConfigurationProperties());
        config.put(ConsumerConfig.GROUP_ID_CONFIG, "test-" + UUID.randomUUID());
        config.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        return new KafkaConsumer<>(config, new StringDeserializer(), new StringDeserializer());
    }
}
