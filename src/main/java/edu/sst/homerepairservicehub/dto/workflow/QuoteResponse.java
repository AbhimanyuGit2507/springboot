package edu.sst.homerepairservicehub.dto.workflow;

import edu.sst.homerepairservicehub.entity.QuoteStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record QuoteResponse(
        Long id,
        Long requestId,
        String requestTitle,
        Long providerId,
        String providerName,
        BigDecimal price,
        LocalDate proposedDate,
        String notes,
        QuoteStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}

