package de.praxis.claim.domain;

import java.util.Map;
import java.util.Optional;

/** The catalogue entries needed to check one claim, resolved before the rules run. */
public record CatalogSnapshot(Map<ServiceCode, CatalogEntry> entries) {

    public CatalogSnapshot {
        entries = Map.copyOf(entries);
    }

    public Optional<CatalogEntry> find(ServiceCode code) {
        return Optional.ofNullable(entries.get(code));
    }
}
