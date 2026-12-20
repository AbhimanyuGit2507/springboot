package edu.sst.homerepairservicehub.dto.workflow;

import edu.sst.homerepairservicehub.entity.BookingStatus;
import jakarta.validation.constraints.NotNull;

public record BookingStatusUpdateRequest(
        @NotNull(message = "Status is required")
        BookingStatus status
) {
}

