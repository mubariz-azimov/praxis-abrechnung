package de.praxis.catalog.web;

import de.praxis.catalog.service.CatalogItemView;

import java.time.LocalDate;

public record CatalogItemResponse(
        String code,
        String description,
        long priceCents,
        LocalDate validFrom,
        LocalDate validTo,
        int maxPerQuarter,
        long version) {

    static CatalogItemResponse from(CatalogItemView view) {
        return new CatalogItemResponse(view.code(), view.description(), view.priceCents(), view.validFrom(),
                view.validTo(), view.maxPerQuarter(), view.version());
    }
}
