package edu.sst.homerepairservicehub.dto.workflow;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record QuoteCreateRequest(
        @NotNull(message = "Price is required")
        @DecimalMin(value = "0.01", message = "Price must be greater than zero")
        BigDecimal price,

        @NotNull(message = "Proposed date is required")
        LocalDate proposedDate,

        @Size(max = 1000, message = "Notes must not exceed 1000 characters")
        String notes
) {
}

