package de.praxis.catalog.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CatalogItemRepository extends JpaRepository<CatalogItem, String> {

    List<CatalogItem> findAllByOrderByCodeAsc();
}
