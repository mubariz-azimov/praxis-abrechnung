package de.praxis.catalog.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.LocalDate;

/**
 * Catalogue entry. In this simple layered service the JPA entity is the model (ADR-0002).
 * The {@code version} doubles as optimistic lock and as event version for consumers.
 */
@Entity
@Table(name = "catalog_item")
public class CatalogItem {

    @Id
    private String code;

    @Column(nullable = false)
    private String description;

    @Column(name = "price_cents", nullable = false)
    private long priceCents;

    @Column(name = "valid_from", nullable = false)
    private LocalDate validFrom;

    @Column(name = "valid_to")
    private LocalDate validTo;

    @Column(name = "max_per_quarter", nullable = false)
    private int maxPerQuarter;

    @Version
    private Long version;

    protected CatalogItem() {
    }

    public CatalogItem(String code) {
        this.code = code;
    }

    public void update(String description, long priceCents, LocalDate validFrom, LocalDate validTo, int maxPerQuarter) {
        this.description = description;
        this.priceCents = priceCents;
        this.validFrom = validFrom;
        this.validTo = validTo;
        this.maxPerQuarter = maxPerQuarter;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public long getPriceCents() {
        return priceCents;
    }

    public LocalDate getValidFrom() {
        return validFrom;
    }

    public LocalDate getValidTo() {
        return validTo;
    }

    public int getMaxPerQuarter() {
        return maxPerQuarter;
    }

    public Long getVersion() {
        return version;
    }
}
