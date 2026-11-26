package de.praxis.claim.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

/** Test data builders shared by the domain and application tests. */
public final class TestClaims {

    public static final Instant NOW = Instant.parse("2026-11-26T10:00:00Z");
    public static final Quarter Q4_2026 = Quarter.parse("2026-Q4");
    public static final ServiceCode CODE_03000 = new ServiceCode("03000");
    public static final ServiceCode CODE_03230 = new ServiceCode("03230");
    public static final LocalDate IN_Q4 = LocalDate.of(2026, 11, 10);

    private TestClaims() {
    }

    public static Claim draft() {
        return Claim.create("praxis1", "praxis1@example.invalid", new PatientPseudonym("PSN-4711-AB"), Q4_2026, NOW);
    }

    public static Claim draftWithItem(ServiceCode code, int quantity, LocalDate date) {
        Claim claim = draft();
        claim.addItem(code, quantity, date);
        return claim;
    }

    public static Claim submitted() {
        Claim claim = draftWithItem(CODE_03000, 1, IN_Q4);
        claim.submit(catalog(entry(CODE_03000, 1234, 1)), "praxis1", NOW);
        return claim;
    }

    public static CatalogEntry entry(ServiceCode code, long priceCents, int maxPerQuarter) {
        return new CatalogEntry(code, Money.ofCents(priceCents), LocalDate.of(2026, 1, 1), null, maxPerQuarter, 1);
    }

    public static CatalogSnapshot catalog(CatalogEntry... entries) {
        var map = new java.util.HashMap<ServiceCode, CatalogEntry>();
        for (CatalogEntry entry : entries) {
            map.put(entry.code(), entry);
        }
        return new CatalogSnapshot(Map.copyOf(map));
    }
}
