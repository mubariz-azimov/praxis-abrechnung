package de.praxis.claim.application.port.out;

import de.praxis.claim.domain.ClaimId;

import java.util.Optional;

public interface IdempotencyStore {

    Optional<ClaimId> findClaimId(String idempotencyKey);

    void save(String idempotencyKey, ClaimId claimId);
}
