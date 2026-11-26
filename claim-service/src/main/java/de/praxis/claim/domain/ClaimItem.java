package de.praxis.claim.domain;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/** A billed service inside a claim. Part of the {@link Claim} aggregate, changed only through it. */
public final class ClaimItem {

    private final UUID id;
    private final ServiceCode code;
    private final int quantity;
    private final LocalDate treatmentDate;
    private Money frozenPrice;

    ClaimItem(UUID id, ServiceCode code, int quantity, LocalDate treatmentDate, Money frozenPrice) {
        if (quantity < 1) {
            throw new DomainValidationException("Quantity must be at least 1");
        }
        this.id = Objects.requireNonNull(id, "id");
        this.code = Objects.requireNonNull(code, "code");
        this.quantity = quantity;
        this.treatmentDate = Objects.requireNonNull(treatmentDate, "treatmentDate");
        this.frozenPrice = frozenPrice;
    }

    /** Rebuilds an item from storage. */
    public static ClaimItem reconstitute(UUID id, ServiceCode code, int quantity, LocalDate treatmentDate,
                                         Money frozenPrice) {
        return new ClaimItem(id, code, quantity, treatmentDate, frozenPrice);
    }

    void freezePrice(Money price) {
        this.frozenPrice = price;
    }

    /** Frozen price × quantity; zero while the price is not frozen yet. */
    public Money lineTotal() {
        return frozenPrice == null ? Money.ZERO : frozenPrice.times(quantity);
    }

    public UUID id() {
        return id;
    }

    public ServiceCode code() {
        return code;
    }

    public int quantity() {
        return quantity;
    }

    public LocalDate treatmentDate() {
        return treatmentDate;
    }

    public Money frozenPrice() {
        return frozenPrice;
    }
}
