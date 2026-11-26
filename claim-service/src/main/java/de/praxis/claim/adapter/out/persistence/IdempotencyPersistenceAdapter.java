package de.praxis.claim.adapter.out.persistence;

import de.praxis.claim.application.port.out.IdempotencyStore;
import de.praxis.claim.domain.ClaimId;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Optional;

@Component
class IdempotencyPersistenceAdapter implements IdempotencyStore {

    private final IdempotencyRecordJpaRepository jpaRepository;
    private final Clock clock;

    IdempotencyPersistenceAdapter(IdempotencyRecordJpaRepository jpaRepository, Clock clock) {
        this.jpaRepository = jpaRepository;
        this.clock = clock;
    }

    @Override
    public Optional<ClaimId> findClaimId(String idempotencyKey) {
        return jpaRepository.findById(idempotencyKey).map(record -> new ClaimId(record.getClaimId()));
    }

    @Override
    public void save(String idempotencyKey, ClaimId claimId) {
        jpaRepository.save(new IdempotencyRecordEntity(idempotencyKey, claimId.value(), clock.instant()));
    }
}
