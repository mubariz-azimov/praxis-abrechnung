package de.praxis.claim.application.service;

import de.praxis.claim.application.port.PageResult;
import de.praxis.claim.application.port.out.CatalogRemotePort;
import de.praxis.claim.application.port.out.CatalogReplicaRepository;
import de.praxis.claim.application.port.out.ClaimEventPublisher;
import de.praxis.claim.application.port.out.ClaimFilter;
import de.praxis.claim.application.port.out.ClaimRepository;
import de.praxis.claim.application.port.out.IdempotencyStore;
import de.praxis.claim.domain.CatalogEntry;
import de.praxis.claim.domain.Claim;
import de.praxis.claim.domain.ClaimId;
import de.praxis.claim.domain.ClaimItem;
import de.praxis.claim.domain.DomainEvent;
import de.praxis.claim.domain.ServiceCode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** Hand-written fakes for the outbound ports. */
final class Fakes {

    private Fakes() {
    }

    static final class InMemoryClaimRepository implements ClaimRepository {
        private final Map<ClaimId, Claim> claims = new HashMap<>();
        int saves;

        @Override
        public Claim save(Claim claim) {
            saves++;
            Long next = claim.version() == null ? 0L : claim.version() + 1;
            claims.put(claim.id(), copy(claim, next));
            return copy(claim, next);
        }

        @Override
        public Optional<Claim> findById(ClaimId id) {
            return Optional.ofNullable(claims.get(id)).map(claim -> copy(claim, claim.version()));
        }

        /** Like a database, hand out independent copies so callers cannot change stored state. */
        private static Claim copy(Claim claim, Long version) {
            List<ClaimItem> items = claim.items().stream()
                    .map(i -> ClaimItem.reconstitute(i.id(), i.code(), i.quantity(), i.treatmentDate(), i.frozenPrice()))
                    .toList();
            return Claim.reconstitute(claim.id(), claim.practiceId(), claim.practiceEmail(), claim.patient(),
                    claim.quarter(), claim.status(), claim.createdAt(), items, claim.history(), version);
        }

        @Override
        public PageResult<Claim> findPage(ClaimFilter filter, int page, int size) {
            List<Claim> matching = claims.values().stream()
                    .filter(c -> filter.practiceId() == null || c.practiceId().equals(filter.practiceId()))
                    .filter(c -> filter.status() == null || c.status() == filter.status())
                    .toList();
            return new PageResult<>(matching, page, size, matching.size());
        }
    }

    static final class FakeCatalog implements CatalogRemotePort {
        private final Map<ServiceCode, CatalogEntry> entries = new ConcurrentHashMap<>();
        final AtomicInteger calls = new AtomicInteger();
        RuntimeException failure;

        FakeCatalog with(CatalogEntry entry) {
            entries.put(entry.code(), entry);
            return this;
        }

        @Override
        public Optional<CatalogEntry> findByCode(ServiceCode code) {
            calls.incrementAndGet();
            if (failure != null) {
                throw failure;
            }
            return Optional.ofNullable(entries.get(code));
        }
    }

    static final class InMemoryCatalogReplica implements CatalogReplicaRepository {
        private final Map<ServiceCode, CatalogEntry> entries = new ConcurrentHashMap<>();
        int saves;

        @Override
        public Optional<CatalogEntry> find(ServiceCode code) {
            return Optional.ofNullable(entries.get(code));
        }

        @Override
        public void save(CatalogEntry entry) {
            saves++;
            entries.put(entry.code(), entry);
        }
    }

    static final class InMemoryIdempotencyStore implements IdempotencyStore {
        private final Map<String, ClaimId> keys = new HashMap<>();

        @Override
        public Optional<ClaimId> findClaimId(String idempotencyKey) {
            return Optional.ofNullable(keys.get(idempotencyKey));
        }

        @Override
        public void save(String idempotencyKey, ClaimId claimId) {
            keys.put(idempotencyKey, claimId);
        }
    }

    static final class RecordingEventPublisher implements ClaimEventPublisher {
        final List<DomainEvent> published = new ArrayList<>();

        @Override
        public void publish(DomainEvent event) {
            published.add(event);
        }
    }
}
