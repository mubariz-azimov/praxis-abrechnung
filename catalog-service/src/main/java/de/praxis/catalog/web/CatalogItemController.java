package de.praxis.catalog.web;

import de.praxis.catalog.service.CatalogService;
import de.praxis.catalog.service.UpsertCatalogItemCommand;
import de.praxis.catalog.service.UpsertResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/catalog/items")
public class CatalogItemController {

    private static final String CODE_PATTERN = "\\d{5}";

    private final CatalogService catalogService;

    public CatalogItemController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping
    public List<CatalogItemResponse> findAll() {
        return catalogService.findAll().stream().map(CatalogItemResponse::from).toList();
    }

    @GetMapping("/{code}")
    public CatalogItemResponse findByCode(@PathVariable @Pattern(regexp = CODE_PATTERN) String code) {
        return CatalogItemResponse.from(catalogService.findByCode(code));
    }

    /** PUT with the business key: idempotent create-or-update. 201 when created, 200 when updated. */
    @PutMapping("/{code}")
    public ResponseEntity<CatalogItemResponse> upsert(@PathVariable @Pattern(regexp = CODE_PATTERN) String code,
                                                      @Valid @RequestBody CatalogItemRequest request) {
        UpsertResult result = catalogService.upsert(new UpsertCatalogItemCommand(code, request.description(),
                request.priceCents(), request.validFrom(), request.validTo(), request.maxPerQuarter()));
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(CatalogItemResponse.from(result.item()));
    }
}
