package de.praxis.claim.application.service;

import de.praxis.claim.application.port.ClaimNotFoundException;
import de.praxis.claim.application.port.in.Actor;
import de.praxis.claim.application.port.in.ActorRole;
import de.praxis.claim.application.port.out.ClaimRepository;
import de.praxis.claim.domain.Claim;
import de.praxis.claim.domain.ClaimId;
import de.praxis.claim.domain.ClaimStatus;
import org.springframework.stereotype.Component;

/** Loads a claim and applies the visibility rules: practices see their own claims, reviewers no drafts. */
@Component
class ClaimLoader {

    private final ClaimRepository repository;

    ClaimLoader(ClaimRepository repository) {
        this.repository = repository;
    }

    Claim loadVisibleTo(Actor actor, ClaimId id) {
        Claim claim = repository.findById(id).orElseThrow(() -> new ClaimNotFoundException(id));
        boolean visible = actor.role() == ActorRole.PRACTICE
                ? claim.isOwnedBy(actor.id())
                : claim.status() != ClaimStatus.DRAFT;
        if (!visible) {
            throw new ClaimNotFoundException(id);
        }
        return claim;
    }
}
