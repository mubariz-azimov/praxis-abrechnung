package de.praxis.claim.application.service;

import org.junit.jupiter.api.Test;

import static de.praxis.claim.domain.TestClaims.CODE_03000;
import static de.praxis.claim.domain.TestClaims.entry;
import static org.assertj.core.api.Assertions.assertThat;

class CatalogLookupServiceTest {

    private final Fakes.InMemoryCatalogReplica replica = new Fakes.InMemoryCatalogReplica();
    private final Fakes.FakeCatalog remote = new Fakes.FakeCatalog().with(entry(CODE_03000, 999, 1));
    private final CatalogLookupService lookup = new CatalogLookupService(replica, remote);

    @Test
    void usesReplicaWithoutCallingTheCatalogueService() {
        replica.save(entry(CODE_03000, 1234, 1));

        assertThat(lookup.find(CODE_03000)).hasValueSatisfying(e -> assertThat(e.price().cents()).isEqualTo(1234));
        assertThat(remote.calls.get()).isZero();
    }

    @Test
    void fallsBackToCatalogueServiceOnReplicaMiss() {
        assertThat(lookup.find(CODE_03000)).hasValueSatisfying(e -> assertThat(e.price().cents()).isEqualTo(999));
        assertThat(remote.calls.get()).isEqualTo(1);
    }
}
