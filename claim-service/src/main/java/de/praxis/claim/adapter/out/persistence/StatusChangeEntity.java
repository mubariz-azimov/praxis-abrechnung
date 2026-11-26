package de.praxis.claim.adapter.out.persistence;

import de.praxis.claim.domain.ClaimStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

import java.time.Instant;
import java.util.UUID;

/** Audit trail entry. Insert-only: Hibernate never issues an UPDATE for it. */
@Entity
@Immutable
@Table(name = "claim_status_history")
class StatusChangeEntity {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status")
    private ClaimStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false)
    private ClaimStatus toStatus;

    @Column(name = "changed_by", nullable = false)
    private String changedBy;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    private String reason;

    protected StatusChangeEntity() {
    }

    StatusChangeEntity(UUID id, ClaimStatus fromStatus, ClaimStatus toStatus, String changedBy, Instant changedAt,
                       String reason) {
        this.id = id;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.changedBy = changedBy;
        this.changedAt = changedAt;
        this.reason = reason;
    }

    ClaimStatus getFromStatus() {
        return fromStatus;
    }

    ClaimStatus getToStatus() {
        return toStatus;
    }

    String getChangedBy() {
        return changedBy;
    }

    Instant getChangedAt() {
        return changedAt;
    }

    String getReason() {
        return reason;
    }
}
