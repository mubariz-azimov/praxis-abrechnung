package de.praxis.catalog.service;

import de.praxis.catalog.persistence.CatalogItem;

import java.time.LocalDate;

/** Read model returned by the service and stored in the cache (a DTO, never the entity). */
public record CatalogItemView(
        String code,
        String description,
        long priceCents,
        LocalDate validFrom,
        LocalDate validTo,
        int maxPerQuarter,
        long version) {

    static CatalogItemView from(CatalogItem item) {
        return new CatalogItemView(item.getCode(), item.getDescription(), item.getPriceCents(),
                item.getValidFrom(), item.getValidTo(), item.getMaxPerQuarter(), item.getVersion());
    }
}
