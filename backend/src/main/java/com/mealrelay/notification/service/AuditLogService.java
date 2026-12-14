package com.mealrelay.notification.service;

import com.mealrelay.notification.entity.WorkflowAuditLog;
import com.mealrelay.notification.repository.WorkflowAuditLogRepository;
import com.mealrelay.user.entity.User;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records immutable state-transition entries in {@code workflow_audit_logs}.
 */
@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final WorkflowAuditLogRepository workflowAuditLogRepository;

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(
            String entityType,
            UUID entityId,
            String previousStatus,
            String newStatus,
            User actorUser,
            String remarks
    ) {
        workflowAuditLogRepository.save(WorkflowAuditLog.builder()
                .entityType(entityType)
                .entityId(entityId)
                .previousStatus(previousStatus)
                .newStatus(newStatus)
                .actorUser(actorUser)
                .remarks(remarks)
                .build());
    }
}
