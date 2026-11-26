package de.praxis.claim.application.port.in;

import de.praxis.claim.domain.CatalogEntry;

public interface SyncCatalogReplicaUseCase {

    /**
     * Stores the entry in the local replica if it is newer than the stored one.
     *
     * @return true if applied, false if it was a duplicate or an outdated version
     */
    boolean apply(CatalogEntry entry);
}
