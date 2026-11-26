package de.praxis.catalog.messaging;

import de.praxis.catalog.persistence.CatalogItem;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

/** Writes CatalogItemChanged into the outbox, in the same transaction as the change itself (ADR-0003). */
@Component
public class CatalogEventWriter {

    private final OutboxEventRepository outbox;
    private final JsonMapper jsonMapper;
    private final MessagingProperties properties;

    CatalogEventWriter(OutboxEventRepository outbox, JsonMapper jsonMapper, MessagingProperties properties) {
        this.outbox = outbox;
        this.jsonMapper = jsonMapper;
        this.properties = properties;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void itemChanged(CatalogItem item) {
        var payload = new CatalogItemChangedPayload(item.getCode(), item.getDescription(), item.getPriceCents(),
                item.getValidFrom(), item.getValidTo(), item.getMaxPerQuarter(), item.getVersion());
        Instant now = Instant.now();
        var envelope = new EventEnvelope(UUID.randomUUID(), CatalogItemChangedPayload.EVENT_TYPE,
                CatalogItemChangedPayload.SCHEMA_VERSION, now, payload);
        // Key = catalogue code: all versions of one code land in the same partition (ordering, compaction).
        outbox.save(new OutboxEvent(envelope.eventId(), item.getCode(), properties.itemChangedTopic(),
                envelope.eventType(), jsonMapper.writeValueAsString(envelope), TraceContext.currentTraceparent(),
                now));
    }
}
