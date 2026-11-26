package de.praxis.claim.adapter.out.persistence;

import de.praxis.claim.domain.ClaimStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** JPA representation of a claim. Holds no business logic (ADR-0002). */
@Entity
@Table(name = "claim")
class ClaimEntity {

    @Id
    private UUID id;

    @Column(name = "practice_id", nullable = false)
    private String practiceId;

    @Column(name = "practice_email", nullable = false)
    private String practiceEmail;

    @Column(name = "patient_pseudonym", nullable = false)
    private String patientPseudonym;

    @Column(nullable = false)
    private String quarter;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ClaimStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Version
    private Long version;

    // Owned (unidirectional) collections: a change increments the claim's version.
    // updatable = false: the foreign key is written with the INSERT, no extra UPDATE afterwards.
    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "claim_id", nullable = false, updatable = false)
    @OrderBy("position")
    private List<ClaimItemEntity> items = new ArrayList<>();

    @OneToMany(cascade = CascadeType.ALL)
    @JoinColumn(name = "claim_id", nullable = false, updatable = false)
    @OrderBy("changedAt")
    private List<StatusChangeEntity> history = new ArrayList<>();

    protected ClaimEntity() {
    }

    ClaimEntity(UUID id, String practiceId, String practiceEmail, String patientPseudonym, String quarter,
                Instant createdAt) {
        this.id = id;
        this.practiceId = practiceId;
        this.practiceEmail = practiceEmail;
        this.patientPseudonym = patientPseudonym;
        this.quarter = quarter;
        this.createdAt = createdAt;
    }

    UUID getId() {
        return id;
    }

    String getPracticeId() {
        return practiceId;
    }

    String getPracticeEmail() {
        return practiceEmail;
    }

    String getPatientPseudonym() {
        return patientPseudonym;
    }

    String getQuarter() {
        return quarter;
    }

    ClaimStatus getStatus() {
        return status;
    }

    void setStatus(ClaimStatus status) {
        this.status = status;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    Long getVersion() {
        return version;
    }

    List<ClaimItemEntity> getItems() {
        return items;
    }

    List<StatusChangeEntity> getHistory() {
        return history;
    }
}
