package com.mealrelay.notification.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.mealrelay.notification.entity.Notification;
import java.time.Instant;
import java.util.UUID;

/**
 * Response DTO representing an in-app user notification.
 */
public record NotificationResponse(
        UUID id,
        String type,
        String title,
        String message,
        String referenceType,
        UUID referenceId,
        @JsonProperty("isRead")
        boolean isRead,
        Instant readAt,
        Instant createdAt
) {

    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getType(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getReferenceType(),
                notification.getReferenceId(),
                notification.isRead(),
                notification.getReadAt(),
                notification.getCreatedAt()
        );
    }
}
