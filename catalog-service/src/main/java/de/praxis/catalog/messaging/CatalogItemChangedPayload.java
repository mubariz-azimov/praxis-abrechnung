package de.praxis.catalog.messaging;

import java.time.LocalDate;

/** Published language of the catalogue context, schema version 1. */
record CatalogItemChangedPayload(String code, String description, long priceCents, LocalDate validFrom,
                                 LocalDate validTo, int maxPerQuarter, long version) {

    static final String EVENT_TYPE = "CatalogItemChanged";
    static final int SCHEMA_VERSION = 1;
}
