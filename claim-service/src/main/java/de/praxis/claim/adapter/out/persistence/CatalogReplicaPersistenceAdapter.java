package de.praxis.claim.adapter.out.persistence;

import de.praxis.claim.application.port.out.CatalogReplicaRepository;
import de.praxis.claim.domain.CatalogEntry;
import de.praxis.claim.domain.Money;
import de.praxis.claim.domain.ServiceCode;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
class CatalogReplicaPersistenceAdapter implements CatalogReplicaRepository {

    private final CatalogItemReplicaJpaRepository jpaRepository;

    CatalogReplicaPersistenceAdapter(CatalogItemReplicaJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Optional<CatalogEntry> find(ServiceCode code) {
        return jpaRepository.findById(code.value())
                .map(e -> new CatalogEntry(new ServiceCode(e.getCode()), Money.ofCents(e.getPriceCents()),
                        e.getValidFrom(), e.getValidTo(), e.getMaxPerQuarter(), e.getVersion()));
    }

    @Override
    public void save(CatalogEntry entry) {
        jpaRepository.save(new CatalogItemReplicaEntity(entry.code().value(), entry.price().cents(),
                entry.validFrom(), entry.validTo(), entry.maxPerQuarter(), entry.version()));
    }
}
