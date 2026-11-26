package de.praxis.catalog.service;

import de.praxis.catalog.support.InfrastructureTestcontainers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Import;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import(InfrastructureTestcontainers.class)
class CatalogServiceIntegrationTest {

    @Autowired
    private CatalogService catalogService;
    @Autowired
    private CacheManager cacheManager;

    @Test
    void createThenUpdateIncrementsVersion() {
        UpsertResult created = catalogService.upsert(command("40100", 500));
        UpsertResult updated = catalogService.upsert(command("40100", 650));

        assertThat(created.created()).isTrue();
        assertThat(updated.created()).isFalse();
        assertThat(updated.item().priceCents()).isEqualTo(650);
        assertThat(updated.item().version()).isEqualTo(created.item().version() + 1);
    }

    @Test
    void readIsCachedAndUpdateEvictsAfterCommit() {
        catalogService.upsert(command("40200", 500));
        Cache cache = cacheManager.getCache(CatalogService.ITEM_CACHE);

        CatalogItemView first = catalogService.findByCode("40200");
        assertThat(cache.get("40200")).isNotNull().extracting(Cache.ValueWrapper::get).isEqualTo(first);

        catalogService.upsert(command("40200", 700));
        assertThat(cache.get("40200")).isNull();
        assertThat(catalogService.findByCode("40200").priceCents()).isEqualTo(700);
    }

    @Test
    void seedDataIsAvailable() {
        assertThat(catalogService.findByCode("03000").priceCents()).isEqualTo(1234);
    }

    private static UpsertCatalogItemCommand command(String code, long priceCents) {
        return new UpsertCatalogItemCommand(code, "Test " + code, priceCents, LocalDate.of(2026, 1, 1), null, 2);
    }
}
