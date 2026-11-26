package de.praxis.claim.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "idempotency_record")
class IdempotencyRecordEntity {

    @Id
    @Column(name = "idempotency_key")
    private String key;

    @Column(name = "claim_id", nullable = false)
    private UUID claimId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected IdempotencyRecordEntity() {
    }

    IdempotencyRecordEntity(String key, UUID claimId, Instant createdAt) {
        this.key = key;
        this.claimId = claimId;
        this.createdAt = createdAt;
    }

    UUID getClaimId() {
        return claimId;
    }
}
