package de.praxis.claim.application.port.out;

import de.praxis.claim.application.port.PageResult;
import de.praxis.claim.domain.Claim;
import de.praxis.claim.domain.ClaimId;

import java.util.Optional;

public interface ClaimRepository {

    /** Saves the whole aggregate and returns it with the new version. */
    Claim save(Claim claim);

    Optional<Claim> findById(ClaimId id);

    /** Page of claims including items and history, newest first, without N+1 queries. */
    PageResult<Claim> findPage(ClaimFilter filter, int page, int size);
}
