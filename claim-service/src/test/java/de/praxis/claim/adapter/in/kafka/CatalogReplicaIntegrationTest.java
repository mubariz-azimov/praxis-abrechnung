package de.praxis.claim.adapter.in.kafka;

import de.praxis.claim.application.port.out.CatalogReplicaRepository;
import de.praxis.claim.domain.CatalogEntry;
import de.praxis.claim.domain.ServiceCode;
import de.praxis.claim.support.IntegrationTestcontainers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import(IntegrationTestcontainers.class)
class CatalogReplicaIntegrationTest {

    private static final ServiceCode CODE = new ServiceCode("70100");

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;
    @Autowired
    private CatalogReplicaRepository replica;

    @Test
    void replicaFollowsCatalogueEventsAndIgnoresOutdatedVersions() throws Exception {
        send(event(3, 1500));
        await().atMost(Duration.ofSeconds(20))
                .until(() -> replica.find(CODE).map(CatalogEntry::version).orElse(0L) == 3);

        send(event(2, 999));  // older version arrives late: must be ignored
        send(event(4, 1600));
        await().atMost(Duration.ofSeconds(20))
                .until(() -> replica.find(CODE).map(CatalogEntry::version).orElse(0L) == 4);

        Optional<CatalogEntry> entry = replica.find(CODE);
        assertThat(entry).hasValueSatisfying(e -> assertThat(e.price().cents()).isEqualTo(1600));
    }

    private void send(String json) throws Exception {
        kafkaTemplate.send("catalog.item-changed", CODE.value(), json).get();
    }

    /** Contains fields claim-service does not know (description, newField): tolerant reader must ignore them. */
    private static String event(long version, long priceCents) {
        return """
                {"eventId": "%s", "eventType": "CatalogItemChanged", "schemaVersion": 1,
                 "occurredAt": "2026-11-26T10:00:00Z", "newField": "ignored",
                 "payload": {"code": "70100", "description": "Neu", "priceCents": %d,
                             "validFrom": "2026-01-01", "validTo": null, "maxPerQuarter": 2, "version": %d}}
                """.formatted(UUID.randomUUID(), priceCents, version);
    }
}
