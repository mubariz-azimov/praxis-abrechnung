package de.praxis.claim.application.port.in;

import de.praxis.claim.domain.Claim;
import de.praxis.claim.domain.ClaimId;
import de.praxis.claim.domain.Decision;

public interface DecideClaimUseCase {

    Claim decide(DecideClaimCommand command);

    record DecideClaimCommand(Actor actor, ClaimId claimId, Decision decision, String reason) {
    }
}
