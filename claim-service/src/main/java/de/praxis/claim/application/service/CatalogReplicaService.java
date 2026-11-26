package de.praxis.claim.application.service;

import de.praxis.claim.application.port.in.SyncCatalogReplicaUseCase;
import de.praxis.claim.application.port.out.CatalogReplicaRepository;
import de.praxis.claim.domain.CatalogEntry;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Idempotent consumer via version check: only newer versions are applied, so duplicates and
 * out-of-order redeliveries do no harm.
 */
@Service
class CatalogReplicaService implements SyncCatalogReplicaUseCase {

    private final CatalogReplicaRepository replica;

    CatalogReplicaService(CatalogReplicaRepository replica) {
        this.replica = replica;
    }

    @Override
    @Transactional
    public boolean apply(CatalogEntry entry) {
        boolean outdated = replica.find(entry.code())
                .map(stored -> stored.version() >= entry.version())
                .orElse(false);
        if (outdated) {
            return false;
        }
        replica.save(entry);
        return true;
    }
}
