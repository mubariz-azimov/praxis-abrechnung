package de.praxis.catalog.service;

import de.praxis.catalog.support.InfrastructureTestcontainers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(InfrastructureTestcontainers.class)
class CatalogServiceIntegrationTest {

    @Autowired
    private CatalogService catalogService;
    @Autowired
    private JdbcTemplate jdbc;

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
    void readIsServedFromCacheUntilAnUpdateEvictsIt() {
        catalogService.upsert(command("40200", 500));
        catalogService.findByCode("40200"); // cache miss: loads from the database and fills the cache

        jdbc.update("update catalog_item set price_cents = 999 where code = '40200'"); // bypasses the service
        assertThat(catalogService.findByCode("40200").priceCents()).isEqualTo(500); // still the cached value

        catalogService.upsert(command("40200", 700)); // evicts after commit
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
