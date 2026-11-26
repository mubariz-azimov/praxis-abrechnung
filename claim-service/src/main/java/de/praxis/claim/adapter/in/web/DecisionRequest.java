package de.praxis.claim.adapter.in.web;

import de.praxis.claim.domain.Decision;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The "reason required on rejection" rule lives in the domain, not here. */
public record DecisionRequest(@NotNull Decision decision, @Size(max = 500) String reason) {
}
