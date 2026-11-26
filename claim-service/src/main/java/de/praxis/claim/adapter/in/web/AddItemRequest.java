package de.praxis.claim.adapter.in.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.LocalDate;

public record AddItemRequest(
        @NotNull @Pattern(regexp = "\\d{5}") String serviceCode,
        @Min(1) @Max(99) int quantity,
        @NotNull LocalDate treatmentDate) {
}
