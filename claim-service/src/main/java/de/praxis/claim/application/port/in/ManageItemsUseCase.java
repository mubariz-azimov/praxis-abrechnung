package de.praxis.claim.application.port.in;

import de.praxis.claim.domain.Claim;
import de.praxis.claim.domain.ClaimId;

import java.time.LocalDate;
import java.util.UUID;

public interface ManageItemsUseCase {

    Claim addItem(AddItemCommand command);

    Claim removeItem(RemoveItemCommand command);

    record AddItemCommand(Actor actor, ClaimId claimId, String serviceCode, int quantity, LocalDate treatmentDate) {
    }

    record RemoveItemCommand(Actor actor, ClaimId claimId, UUID itemId) {
    }
}
