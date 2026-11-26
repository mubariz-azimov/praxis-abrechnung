package de.praxis.claim.adapter.out.catalog;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Declarative HTTP client. The URL is a plain DNS name (Compose/Kubernetes service), no Eureka (ADR-0005). */
@FeignClient(name = "catalog-service", url = "${claim.catalog.base-url}")
interface CatalogFeignClient {

    @GetMapping("/api/catalog/items/{code}")
    CatalogItemDto findByCode(@PathVariable("code") String code);
}
