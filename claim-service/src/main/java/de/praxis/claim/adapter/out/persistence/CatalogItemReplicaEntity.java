package de.praxis.claim.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;

@Entity
@Table(name = "catalog_item_replica")
class CatalogItemReplicaEntity {

    @Id
    private String code;

    @Column(name = "price_cents", nullable = false)
    private long priceCents;

    @Column(name = "valid_from", nullable = false)
    private LocalDate validFrom;

    @Column(name = "valid_to")
    private LocalDate validTo;

    @Column(name = "max_per_quarter", nullable = false)
    private int maxPerQuarter;

    /** Version from the event, not a JPA lock (ADR-0004). */
    @Column(nullable = false)
    private long version;

    protected CatalogItemReplicaEntity() {
    }

    CatalogItemReplicaEntity(String code, long priceCents, LocalDate validFrom, LocalDate validTo, int maxPerQuarter,
                             long version) {
        this.code = code;
        this.priceCents = priceCents;
        this.validFrom = validFrom;
        this.validTo = validTo;
        this.maxPerQuarter = maxPerQuarter;
        this.version = version;
    }

    String getCode() {
        return code;
    }

    long getPriceCents() {
        return priceCents;
    }

    LocalDate getValidFrom() {
        return validFrom;
    }

    LocalDate getValidTo() {
        return validTo;
    }

    int getMaxPerQuarter() {
        return maxPerQuarter;
    }

    long getVersion() {
        return version;
    }
}
