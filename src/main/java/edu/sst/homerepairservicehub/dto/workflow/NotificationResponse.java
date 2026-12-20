package edu.sst.homerepairservicehub.dto.workflow;

import edu.sst.homerepairservicehub.entity.NotificationType;

import java.time.LocalDateTime;

public record NotificationResponse(
        Long id,
        NotificationType type,
        String message,
        Long referenceId,
        boolean read,
        LocalDateTime createdAt
) {
}

