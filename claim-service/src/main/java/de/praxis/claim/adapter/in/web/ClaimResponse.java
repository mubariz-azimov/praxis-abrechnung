package de.praxis.claim.adapter.in.web;

import de.praxis.claim.domain.Claim;
import de.praxis.claim.domain.ClaimItem;
import de.praxis.claim.domain.ClaimStatus;
import de.praxis.claim.domain.StatusChange;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ClaimResponse(
        UUID id,
        String practiceId,
        String patientPseudonym,
        String quarter,
        ClaimStatus status,
        long totalAmountCents,
        Long version,
        Instant createdAt,
        List<ItemResponse> items,
        List<HistoryResponse> history) {

    public record ItemResponse(UUID id, String serviceCode, int quantity, LocalDate treatmentDate,
                               Long frozenPriceCents) {

        static ItemResponse from(ClaimItem item) {
            return new ItemResponse(item.id(), item.code().value(), item.quantity(), item.treatmentDate(),
                    item.frozenPrice() == null ? null : item.frozenPrice().cents());
        }
    }

    public record HistoryResponse(ClaimStatus from, ClaimStatus to, String changedBy, Instant changedAt,
                                  String reason) {

        static HistoryResponse from(StatusChange change) {
            return new HistoryResponse(change.from(), change.to(), change.changedBy(), change.changedAt(),
                    change.reason());
        }
    }

    static ClaimResponse from(Claim claim) {
        return new ClaimResponse(claim.id().value(), claim.practiceId(), claim.patient().value(),
                claim.quarter().toString(), claim.status(), claim.totalAmount().cents(), claim.version(),
                claim.createdAt(), claim.items().stream().map(ItemResponse::from).toList(),
                claim.history().stream().map(HistoryResponse::from).toList());
    }
}
