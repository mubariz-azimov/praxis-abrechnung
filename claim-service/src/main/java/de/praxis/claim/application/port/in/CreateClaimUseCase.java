package de.praxis.claim.application.port.in;

import de.praxis.claim.domain.Claim;

public interface CreateClaimUseCase {

    Claim create(CreateClaimCommand command);

    record CreateClaimCommand(Actor actor, String quarter, String patientPseudonym) {
    }
}
