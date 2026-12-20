package edu.sst.homerepairservicehub.dto.workflow;

import edu.sst.homerepairservicehub.entity.BookingStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record BookingResponse(
        Long id,
        Long requestId,
        String requestTitle,
        Long quoteId,
        Long customerId,
        String customerName,
        Long providerId,
        String providerName,
        BigDecimal agreedPrice,
        LocalDate agreedDate,
        String exactAddress,
        BookingStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}

