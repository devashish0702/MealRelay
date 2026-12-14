package com.mealrelay.notification.repository;

import com.mealrelay.notification.entity.WorkflowAuditLog;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Persistence repository for immutable {@link WorkflowAuditLog} records.
 */
public interface WorkflowAuditLogRepository extends JpaRepository<WorkflowAuditLog, UUID> {

    @EntityGraph(attributePaths = {"actorUser"})
    Page<WorkflowAuditLog> findByEntityTypeAndEntityIdOrderByCreatedAtAsc(
            String entityType,
            UUID entityId,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"actorUser"})
    Page<WorkflowAuditLog> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @EntityGraph(attributePaths = {"actorUser"})
    @Query("""
            SELECT w FROM WorkflowAuditLog w
            WHERE (:entityType IS NULL OR UPPER(w.entityType) = UPPER(:entityType))
              AND (:entityId IS NULL OR w.entityId = :entityId)
            ORDER BY w.createdAt DESC
            """)
    Page<WorkflowAuditLog> searchForAdmin(
            @Param("entityType") String entityType,
            @Param("entityId") UUID entityId,
            Pageable pageable
    );
}
