package de.praxis.claim.adapter.in.kafka;

import java.time.LocalDate;
import java.util.UUID;

/**
 * The catalogue's event as this service reads it. Tolerant reader: only the fields we need,
 * unknown fields (e.g. the description) are ignored.
 */
record CatalogItemChangedMessage(UUID eventId, String eventType, int schemaVersion, Payload payload) {

    static final String EVENT_TYPE = "CatalogItemChanged";

    record Payload(String code, long priceCents, LocalDate validFrom, LocalDate validTo, int maxPerQuarter,
                   long version) {
    }
}
