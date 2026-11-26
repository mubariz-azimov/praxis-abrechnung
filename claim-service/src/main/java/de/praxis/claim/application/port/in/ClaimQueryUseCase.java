package de.praxis.claim.application.port.in;

import de.praxis.claim.application.port.PageResult;
import de.praxis.claim.domain.Claim;
import de.praxis.claim.domain.ClaimId;
import de.praxis.claim.domain.ClaimStatus;

public interface ClaimQueryUseCase {

    Claim get(Actor actor, ClaimId id);

    /** Practices see their own claims; reviewers see non-draft claims (default: SUBMITTED). */
    PageResult<Claim> list(Actor actor, ClaimStatus status, int page, int size);
}
