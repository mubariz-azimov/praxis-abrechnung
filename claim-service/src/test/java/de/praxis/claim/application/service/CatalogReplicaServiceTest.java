package de.praxis.claim.application.service;

import de.praxis.claim.domain.CatalogEntry;
import de.praxis.claim.domain.Money;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static de.praxis.claim.domain.TestClaims.CODE_03000;
import static org.assertj.core.api.Assertions.assertThat;

class CatalogReplicaServiceTest {

    private final Fakes.InMemoryCatalogReplica replica = new Fakes.InMemoryCatalogReplica();
    private final CatalogReplicaService service = new CatalogReplicaService(replica);

    @Test
    void appliesNewerVersions() {
        assertThat(service.apply(version(1, 1000))).isTrue();
        assertThat(service.apply(version(2, 1100))).isTrue();

        assertThat(replica.find(CODE_03000).orElseThrow().price()).isEqualTo(Money.ofCents(1100));
    }

    @Test
    void ignoresDuplicatesAndOutdatedVersions() {
        service.apply(version(5, 1500));

        assertThat(service.apply(version(5, 1500))).isFalse();
        assertThat(service.apply(version(4, 1400))).isFalse();
        assertThat(replica.find(CODE_03000).orElseThrow().price()).isEqualTo(Money.ofCents(1500));
        assertThat(replica.saves).isEqualTo(1);
    }

    private static CatalogEntry version(long version, long priceCents) {
        return new CatalogEntry(CODE_03000, Money.ofCents(priceCents), LocalDate.of(2026, 1, 1), null, 1, version);
    }
}
