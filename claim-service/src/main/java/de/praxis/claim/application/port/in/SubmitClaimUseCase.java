package de.praxis.claim.application.port.in;

import de.praxis.claim.domain.Claim;
import de.praxis.claim.domain.ClaimId;

public interface SubmitClaimUseCase {

    Claim submit(SubmitClaimCommand command);

    record SubmitClaimCommand(Actor actor, ClaimId claimId, String idempotencyKey) {
    }
}
