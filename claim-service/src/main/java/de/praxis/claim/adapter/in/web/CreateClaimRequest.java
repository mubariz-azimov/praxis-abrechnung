package de.praxis.claim.adapter.in.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CreateClaimRequest(
        @NotBlank @Pattern(regexp = "\\d{4}-Q[1-4]") String quarter,
        @NotBlank @Pattern(regexp = "[A-Za-z0-9-]{8,64}") String patientPseudonym) {
}
