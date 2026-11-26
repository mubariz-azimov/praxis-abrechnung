package de.praxis.claim.adapter.out.persistence;

import de.praxis.claim.application.port.ConcurrentClaimModificationException;
import de.praxis.claim.application.port.PageResult;
import de.praxis.claim.application.port.out.ClaimFilter;
import de.praxis.claim.application.port.out.ClaimRepository;
import de.praxis.claim.domain.Claim;
import de.praxis.claim.domain.ClaimId;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Component
class ClaimPersistenceAdapter implements ClaimRepository {

    private final ClaimJpaRepository jpaRepository;
    private final ClaimMapper mapper;

    ClaimPersistenceAdapter(ClaimJpaRepository jpaRepository, ClaimMapper mapper) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    public Claim save(Claim claim) {
        ClaimEntity entity = claim.version() == null ? mapper.newEntity(claim) : loadSameVersion(claim);
        mapper.copyState(claim, entity);
        try {
            return mapper.toDomain(jpaRepository.saveAndFlush(entity));
        } catch (OptimisticLockingFailureException e) {
            throw new ConcurrentClaimModificationException("Claim " + claim.id() + " was changed concurrently", e);
        }
    }

    @Override
    public Optional<Claim> findById(ClaimId id) {
        return jpaRepository.findById(id.value()).map(mapper::toDomain);
    }

    @Override
    public PageResult<Claim> findPage(ClaimFilter filter, int page, int size) {
        Page<UUID> ids = jpaRepository.findIds(filter.practiceId(), filter.status(), PageRequest.of(page, size));
        if (ids.isEmpty()) {
            return new PageResult<>(List.of(), page, size, ids.getTotalElements());
        }
        List<ClaimEntity> entities = jpaRepository.findWithItemsByIdIn(ids.getContent());
        jpaRepository.findWithHistoryByIdIn(ids.getContent()); // initialises history on the same managed entities
        List<Claim> claims = entities.stream()
                .sorted(Comparator.comparingInt(entity -> ids.getContent().indexOf(entity.getId())))
                .map(mapper::toDomain)
                .toList();
        return new PageResult<>(claims, page, size, ids.getTotalElements());
    }

    private ClaimEntity loadSameVersion(Claim claim) {
        ClaimEntity entity = jpaRepository.findById(claim.id().value())
                .orElseThrow(() -> new IllegalStateException("Claim " + claim.id() + " disappeared"));
        if (!Objects.equals(entity.getVersion(), claim.version())) {
            throw new ConcurrentClaimModificationException("Claim " + claim.id() + " has a newer version", null);
        }
        return entity;
    }
}
