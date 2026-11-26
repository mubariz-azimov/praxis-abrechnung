package de.praxis.claim.domain;

import java.time.LocalDate;

/**
 * The claim context's own view of a catalogue item (filled by the anti-corruption layer).
 * {@code validTo} is null for open-ended entries.
 */
public record CatalogEntry(ServiceCode code, Money price, LocalDate validFrom, LocalDate validTo,
                           int maxPerQuarter, long version) {

    public boolean isValidOn(LocalDate date) {
        return !date.isBefore(validFrom) && (validTo == null || !date.isAfter(validTo));
    }
}
