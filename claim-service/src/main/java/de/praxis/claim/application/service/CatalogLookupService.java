package de.praxis.claim.application.service;

import de.praxis.claim.application.port.out.CatalogRemotePort;
import de.praxis.claim.domain.CatalogEntry;
import de.praxis.claim.domain.ServiceCode;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
class CatalogLookupService {

    private final CatalogRemotePort remote;

    CatalogLookupService(CatalogRemotePort remote) {
        this.remote = remote;
    }

    Optional<CatalogEntry> find(ServiceCode code) {
        return remote.findByCode(code);
    }
}
