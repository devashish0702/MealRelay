package com.mealrelay.notification.repository;

import com.mealrelay.notification.entity.Notification;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Persistence repository for {@link Notification} entities.
 */
public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    Optional<Notification> findByIdAndDeletedAtIsNull(UUID id);

    Page<Notification> findByUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    Page<Notification> findByUserIdAndReadFalseAndDeletedAtIsNullOrderByCreatedAtDesc(
            UUID userId,
            Pageable pageable
    );

    long countByUserIdAndReadFalseAndDeletedAtIsNull(UUID userId);

    boolean existsByUserIdAndTypeAndReferenceTypeAndReferenceIdAndMessageAndReadFalseAndDeletedAtIsNull(
            UUID userId,
            String type,
            String referenceType,
            UUID referenceId,
            String message
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE Notification n
            SET n.read = true, n.readAt = :readAt
            WHERE n.user.id = :userId AND n.read = false AND n.deletedAt IS NULL
            """)
    int markAllAsReadByUserId(@Param("userId") UUID userId, @Param("readAt") Instant readAt);
}
