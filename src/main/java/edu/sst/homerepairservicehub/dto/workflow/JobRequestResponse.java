package edu.sst.homerepairservicehub.dto.workflow;

import com.fasterxml.jackson.annotation.JsonInclude;
import edu.sst.homerepairservicehub.entity.RequestStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record JobRequestResponse(
        Long id,
        String title,
        String description,
        String category,
        String area,
        String exactAddress,
        LocalDate preferredDate,
        String photoUrl,
        RequestStatus status,
        List<String> tags,
        Long customerId,
        String customerName,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}

