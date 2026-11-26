package de.praxis.claim.application.service;

import de.praxis.claim.application.port.PageResult;
import de.praxis.claim.application.port.in.Actor;
import de.praxis.claim.application.port.in.ActorRole;
import de.praxis.claim.application.port.in.ClaimQueryUseCase;
import de.praxis.claim.application.port.out.ClaimFilter;
import de.praxis.claim.application.port.out.ClaimRepository;
import de.praxis.claim.domain.Claim;
import de.praxis.claim.domain.ClaimId;
import de.praxis.claim.domain.ClaimStatus;
import de.praxis.claim.domain.DomainValidationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class ClaimQueryService implements ClaimQueryUseCase {

    private final ClaimRepository repository;
    private final ClaimLoader loader;

    ClaimQueryService(ClaimRepository repository, ClaimLoader loader) {
        this.repository = repository;
        this.loader = loader;
    }

    @Override
    public Claim get(Actor actor, ClaimId id) {
        return loader.loadVisibleTo(actor, id);
    }

    @Override
    public PageResult<Claim> list(Actor actor, ClaimStatus status, int page, int size) {
        return repository.findPage(filterFor(actor, status), page, size);
    }

    private static ClaimFilter filterFor(Actor actor, ClaimStatus status) {
        if (actor.role() == ActorRole.PRACTICE) {
            return new ClaimFilter(actor.id(), status);
        }
        if (status == ClaimStatus.DRAFT) {
            throw new DomainValidationException("Reviewers cannot list draft claims");
        }
        return new ClaimFilter(null, status == null ? ClaimStatus.SUBMITTED : status);
    }
}
