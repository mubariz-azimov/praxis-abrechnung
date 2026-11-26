package de.praxis.catalog.service;

import java.time.LocalDate;

public record UpsertCatalogItemCommand(
        String code,
        String description,
        long priceCents,
        LocalDate validFrom,
        LocalDate validTo,
        int maxPerQuarter) {
}
