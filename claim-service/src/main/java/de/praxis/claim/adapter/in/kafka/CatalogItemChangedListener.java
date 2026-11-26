package de.praxis.claim.adapter.in.kafka;

import de.praxis.claim.application.port.in.SyncCatalogReplicaUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Keeps the local catalogue replica up to date (event-carried state transfer, ADR-0004). */
@Component
class CatalogItemChangedListener {

    private static final Logger log = LoggerFactory.getLogger(CatalogItemChangedListener.class);

    private final SyncCatalogReplicaUseCase syncReplica;
    private final JsonMapper jsonMapper;

    CatalogItemChangedListener(SyncCatalogReplicaUseCase syncReplica, JsonMapper jsonMapper) {
        this.syncReplica = syncReplica;
        this.jsonMapper = jsonMapper;
    }

    @KafkaListener(topics = "${claim.messaging.catalog-item-changed-topic}", groupId = "claim-service-catalog-replica")
    void onMessage(String message) {
        var event = jsonMapper.readValue(message, CatalogItemChangedMessage.class);
        if (!CatalogItemChangedMessage.EVENT_TYPE.equals(event.eventType())) {
            log.debug("Ignoring event type {}", event.eventType());
            return;
        }
        boolean applied = syncReplica.apply(CatalogEventTranslator.toCatalogEntry(event.payload()));
        log.info("Catalogue code {} version {} {}", event.payload().code(), event.payload().version(),
                applied ? "applied" : "skipped (not newer)");
    }
}
