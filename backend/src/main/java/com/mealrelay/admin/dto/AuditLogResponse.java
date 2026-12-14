package com.mealrelay.admin.dto;

import com.mealrelay.notification.entity.WorkflowAuditLog;
import com.mealrelay.user.entity.User;
import java.time.Instant;
import java.util.UUID;

/**
 * Safe API projection of an immutable {@link WorkflowAuditLog} entry.
 */
public record AuditLogResponse(
        UUID id,
        String entityType,
        UUID entityId,
        String previousStatus,
        String newStatus,
        UUID actorUserId,
        String actorName,
        String remarks,
        Instant createdAt
) {

    public static AuditLogResponse from(WorkflowAuditLog log) {
        User actor = log.getActorUser();
        return new AuditLogResponse(
                log.getId(),
                log.getEntityType(),
                log.getEntityId(),
                log.getPreviousStatus(),
                log.getNewStatus(),
                actor != null ? actor.getId() : null,
                actor != null ? actor.getFullName() : null,
                log.getRemarks(),
                log.getCreatedAt()
        );
    }
}
