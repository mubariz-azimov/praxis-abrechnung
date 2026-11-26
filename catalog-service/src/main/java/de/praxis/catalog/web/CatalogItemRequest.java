package de.praxis.catalog.web;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CatalogItemRequest(
        @NotBlank @Size(max = 200) String description,
        @PositiveOrZero long priceCents,
        @NotNull LocalDate validFrom,
        LocalDate validTo,
        @Min(1) int maxPerQuarter) {
}
