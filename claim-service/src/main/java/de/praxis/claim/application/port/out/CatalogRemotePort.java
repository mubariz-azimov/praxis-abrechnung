package de.praxis.claim.application.port.out;

import de.praxis.claim.domain.CatalogEntry;
import de.praxis.claim.domain.ServiceCode;

import java.util.Optional;

public interface CatalogRemotePort {

    /**
     * @return the entry, or empty if the catalogue does not know the code
     * @throws de.praxis.claim.application.port.CatalogUnavailableException if the catalogue cannot be reached
     */
    Optional<CatalogEntry> findByCode(ServiceCode code);
}
