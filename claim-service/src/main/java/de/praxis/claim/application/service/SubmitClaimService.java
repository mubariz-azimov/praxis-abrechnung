package de.praxis.claim.application.service;

import de.praxis.claim.application.port.IdempotencyKeyConflictException;
import de.praxis.claim.application.port.in.SubmitClaimUseCase;
import de.praxis.claim.application.port.out.ClaimRepository;
import de.praxis.claim.application.port.out.IdempotencyStore;
import de.praxis.claim.domain.CatalogSnapshot;
import de.praxis.claim.domain.Claim;
import de.praxis.claim.domain.ClaimId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Optional;

@Service
class SubmitClaimService implements SubmitClaimUseCase {

    private final ClaimRepository repository;
    private final ClaimLoader loader;
    private final IdempotencyStore idempotencyStore;
    private final PlausibilityCheckService plausibilityCheck;
    private final Clock clock;

    SubmitClaimService(ClaimRepository repository, ClaimLoader loader, IdempotencyStore idempotencyStore,
                       PlausibilityCheckService plausibilityCheck, Clock clock) {
        this.repository = repository;
        this.loader = loader;
        this.idempotencyStore = idempotencyStore;
        this.plausibilityCheck = plausibilityCheck;
        this.clock = clock;
    }

    /**
     * Idempotent: a repeated request with the same key returns the current claim without running again.
     * The key is stored in the same transaction as the state change.
     */
    @Override
    @Transactional
    public Claim submit(SubmitClaimCommand command) {
        Optional<ClaimId> earlier = idempotencyStore.findClaimId(command.idempotencyKey());
        if (earlier.isPresent()) {
            if (!earlier.get().equals(command.claimId())) {
                throw new IdempotencyKeyConflictException(command.idempotencyKey());
            }
            return loader.loadVisibleTo(command.actor(), command.claimId());
        }
        Claim claim = loader.loadVisibleTo(command.actor(), command.claimId());
        CatalogSnapshot catalog = plausibilityCheck.check(claim);
        claim.submit(catalog, command.actor().id(), clock.instant());
        Claim saved = repository.save(claim);
        idempotencyStore.save(command.idempotencyKey(), claim.id());
        return saved;
    }
}
