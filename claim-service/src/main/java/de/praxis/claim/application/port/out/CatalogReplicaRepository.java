package de.praxis.claim.application.port.out;

import de.praxis.claim.domain.CatalogEntry;
import de.praxis.claim.domain.ServiceCode;

import java.util.Optional;

/** Local copy of the catalogue, kept up to date by events (ADR-0004). */
public interface CatalogReplicaRepository {

    Optional<CatalogEntry> find(ServiceCode code);

    void save(CatalogEntry entry);
}
