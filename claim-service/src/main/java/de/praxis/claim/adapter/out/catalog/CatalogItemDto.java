package de.praxis.claim.adapter.out.catalog;

import java.time.LocalDate;

/** The catalogue service's response. Only the fields we need; unknown fields are ignored. */
record CatalogItemDto(String code, long priceCents, LocalDate validFrom, LocalDate validTo, int maxPerQuarter,
                      long version) {
}
