package de.praxis.claim.application.port;

import de.praxis.claim.domain.ClaimId;

/** Also thrown for claims the actor may not see, so that IDs of other practices are not revealed. */
public class ClaimNotFoundException extends RuntimeException {

    public ClaimNotFoundException(ClaimId id) {
        super("Claim " + id + " not found");
    }
}
