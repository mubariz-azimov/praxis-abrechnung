package de.praxis.catalog.service;

import de.praxis.catalog.persistence.CatalogItem;
import de.praxis.catalog.persistence.CatalogItemRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CatalogService {

    public static final String ITEM_CACHE = "catalog-item";

    private final CatalogItemRepository repository;

    public CatalogService(CatalogItemRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<CatalogItemView> findAll() {
        return repository.findAllByOrderByCodeAsc().stream().map(CatalogItemView::from).toList();
    }

    /** Cache-aside: Redis first, database on a miss. */
    @Cacheable(cacheNames = ITEM_CACHE, key = "#code")
    @Transactional(readOnly = true)
    public CatalogItemView findByCode(String code) {
        return repository.findById(code)
                .map(CatalogItemView::from)
                .orElseThrow(() -> new CatalogItemNotFoundException(code));
    }

    /** The cache manager is transaction-aware, so the eviction happens only after a successful commit. */
    @CacheEvict(cacheNames = ITEM_CACHE, key = "#command.code()")
    @Transactional
    public UpsertResult upsert(UpsertCatalogItemCommand command) {
        if (command.validTo() != null && command.validTo().isBefore(command.validFrom())) {
            throw new InvalidCatalogItemException("validTo must not be before validFrom");
        }
        var existing = repository.findById(command.code());
        CatalogItem item = existing.orElseGet(() -> new CatalogItem(command.code()));
        item.update(command.description(), command.priceCents(), command.validFrom(), command.validTo(),
                command.maxPerQuarter());
        CatalogItem saved = repository.saveAndFlush(item);
        return new UpsertResult(CatalogItemView.from(saved), existing.isEmpty());
    }
}
