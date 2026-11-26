package de.praxis.claim.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Aggregate root of the claim context. All invariants from docs/02-fachliches-modell.md are enforced here.
 * No framework dependencies: persistence uses a separate JPA model (ADR-0002).
 */
public final class Claim {

    private final ClaimId id;
    private final String practiceId;
    private final String practiceEmail;
    private final PatientPseudonym patient;
    private final Quarter quarter;
    private final Instant createdAt;
    private final List<ClaimItem> items;
    private final List<StatusChange> history;
    private final Long version;
    private final List<DomainEvent> events = new ArrayList<>();
    private ClaimStatus status;

    private Claim(ClaimId id, String practiceId, String practiceEmail, PatientPseudonym patient, Quarter quarter,
                  ClaimStatus status, Instant createdAt, List<ClaimItem> items, List<StatusChange> history,
                  Long version) {
        this.id = Objects.requireNonNull(id, "id");
        this.practiceId = Objects.requireNonNull(practiceId, "practiceId");
        this.practiceEmail = Objects.requireNonNull(practiceEmail, "practiceEmail");
        this.patient = Objects.requireNonNull(patient, "patient");
        this.quarter = Objects.requireNonNull(quarter, "quarter");
        this.status = Objects.requireNonNull(status, "status");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.items = new ArrayList<>(items);
        this.history = new ArrayList<>(history);
        this.version = version;
    }

    public static Claim create(String practiceId, String practiceEmail, PatientPseudonym patient, Quarter quarter,
                               Instant now) {
        Claim claim = new Claim(ClaimId.newId(), practiceId, practiceEmail, patient, quarter, ClaimStatus.DRAFT,
                now, List.of(), List.of(), null);
        claim.history.add(new StatusChange(null, ClaimStatus.DRAFT, practiceId, now, null));
        return claim;
    }

    /** Rebuilds a claim from storage. Does not re-run creation logic. */
    public static Claim reconstitute(ClaimId id, String practiceId, String practiceEmail, PatientPseudonym patient,
                                     Quarter quarter, ClaimStatus status, Instant createdAt, List<ClaimItem> items,
                                     List<StatusChange> history, Long version) {
        return new Claim(id, practiceId, practiceEmail, patient, quarter, status, createdAt, items, history, version);
    }

    public ClaimItem addItem(ServiceCode code, int quantity, LocalDate treatmentDate) {
        requireDraft("add items");
        ClaimItem item = new ClaimItem(UUID.randomUUID(), code, quantity, treatmentDate, null);
        items.add(item);
        return item;
    }

    public void removeItem(UUID itemId) {
        requireDraft("remove items");
        boolean removed = items.removeIf(item -> item.id().equals(itemId));
        if (!removed) {
            throw new DomainValidationException("Item " + itemId + " does not exist in claim " + id);
        }
    }

    /**
     * Submits the claim and freezes every item's price. The plausibility rules are evaluated by the
     * application service beforehand; here we only guard the invariants that must never break.
     */
    public void submit(CatalogSnapshot catalog, String actor, Instant now) {
        requireTransition(ClaimStatus.SUBMITTED);
        if (items.isEmpty()) {
            throw new DomainValidationException("A claim needs at least one item to be submitted");
        }
        for (ClaimItem item : items) {
            CatalogEntry entry = catalog.find(item.code())
                    .filter(e -> e.isValidOn(item.treatmentDate()))
                    .orElseThrow(() -> new DomainValidationException(
                            "No valid catalogue entry for " + item.code() + " on " + item.treatmentDate()));
            item.freezePrice(entry.price());
        }
        changeStatus(ClaimStatus.SUBMITTED, actor, now, null);
    }

    public void approve(String reviewer, Instant now) {
        decide(Decision.APPROVED, reviewer, null, now);
    }

    public void reject(String reviewer, String reason, Instant now) {
        if (reason == null || reason.isBlank()) {
            throw new DomainValidationException("A rejection needs a reason");
        }
        decide(Decision.REJECTED, reviewer, reason.strip(), now);
    }

    public Money totalAmount() {
        return items.stream().map(ClaimItem::lineTotal).reduce(Money.ZERO, Money::plus);
    }

    public Set<ServiceCode> distinctCodes() {
        return items.stream().map(ClaimItem::code).collect(Collectors.toUnmodifiableSet());
    }

    public boolean isOwnedBy(String userId) {
        return practiceId.equals(userId);
    }

    /** Returns and clears the domain events raised since the last call. */
    public List<DomainEvent> pullEvents() {
        List<DomainEvent> pulled = List.copyOf(events);
        events.clear();
        return pulled;
    }

    private void decide(Decision decision, String reviewer, String reason, Instant now) {
        ClaimStatus target = decision == Decision.APPROVED ? ClaimStatus.APPROVED : ClaimStatus.REJECTED;
        requireTransition(target);
        changeStatus(target, reviewer, now, reason);
        events.add(new ClaimDecided(id, practiceId, practiceEmail, decision, reason, totalAmount(), now));
    }

    private void changeStatus(ClaimStatus target, String actor, Instant now, String reason) {
        history.add(new StatusChange(status, target, actor, now, reason));
        status = target;
    }

    private void requireTransition(ClaimStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new InvalidStatusTransitionException(
                    "Claim " + id + " cannot change from " + status + " to " + target);
        }
    }

    private void requireDraft(String action) {
        if (status != ClaimStatus.DRAFT) {
            throw new InvalidStatusTransitionException(
                    "Cannot " + action + " in status " + status + "; only DRAFT claims can be changed");
        }
    }

    public ClaimId id() {
        return id;
    }

    public String practiceId() {
        return practiceId;
    }

    public String practiceEmail() {
        return practiceEmail;
    }

    public PatientPseudonym patient() {
        return patient;
    }

    public Quarter quarter() {
        return quarter;
    }

    public ClaimStatus status() {
        return status;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public List<ClaimItem> items() {
        return Collections.unmodifiableList(items);
    }

    public List<StatusChange> history() {
        return Collections.unmodifiableList(history);
    }

    public Long version() {
        return version;
    }
}
