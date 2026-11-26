package de.praxis.claim.application.service;

import de.praxis.claim.application.port.out.CatalogRemotePort;
import de.praxis.claim.application.port.out.CatalogReplicaRepository;
import de.praxis.claim.domain.CatalogEntry;
import de.praxis.claim.domain.ServiceCode;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Local replica first (no runtime coupling); the synchronous call to the catalogue service is only
 * the fallback for codes the replica does not know yet (ADR-0004).
 */
@Component
class CatalogLookupService {

    private final CatalogReplicaRepository replica;
    private final CatalogRemotePort remote;

    CatalogLookupService(CatalogReplicaRepository replica, CatalogRemotePort remote) {
        this.replica = replica;
        this.remote = remote;
    }

    Optional<CatalogEntry> find(ServiceCode code) {
        Optional<CatalogEntry> local = replica.find(code);
        return local.isPresent() ? local : remote.findByCode(code);
    }
}
