package de.praxis.claim.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "claim_item")
class ClaimItemEntity {

    @Id
    private UUID id;

    @Column(name = "service_code", nullable = false)
    private String serviceCode;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "treatment_date", nullable = false)
    private LocalDate treatmentDate;

    @Column(name = "frozen_price_cents")
    private Long frozenPriceCents;

    @Column(nullable = false)
    private int position;

    protected ClaimItemEntity() {
    }

    ClaimItemEntity(UUID id, String serviceCode, int quantity, LocalDate treatmentDate) {
        this.id = id;
        this.serviceCode = serviceCode;
        this.quantity = quantity;
        this.treatmentDate = treatmentDate;
    }

    UUID getId() {
        return id;
    }

    String getServiceCode() {
        return serviceCode;
    }

    int getQuantity() {
        return quantity;
    }

    LocalDate getTreatmentDate() {
        return treatmentDate;
    }

    Long getFrozenPriceCents() {
        return frozenPriceCents;
    }

    void setFrozenPriceCents(Long frozenPriceCents) {
        this.frozenPriceCents = frozenPriceCents;
    }

    void setPosition(int position) {
        this.position = position;
    }
}
