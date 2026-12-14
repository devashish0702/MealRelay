package com.mealrelay.notification.service;

import com.mealrelay.common.dto.PageResponse;
import com.mealrelay.common.exception.ForbiddenActionException;
import com.mealrelay.common.exception.ResourceNotFoundException;
import com.mealrelay.notification.dto.MarkAllReadResponse;
import com.mealrelay.notification.dto.NotificationResponse;
import com.mealrelay.notification.dto.UnreadCountResponse;
import com.mealrelay.notification.entity.Notification;
import com.mealrelay.notification.repository.NotificationRepository;
import com.mealrelay.user.entity.User;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages persistent in-app notifications, duplicate suppression, read tracking, and user-scoped history.
 */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final int MAX_PAGE_SIZE = 100;

    private final NotificationRepository notificationRepository;

    @Transactional(propagation = Propagation.MANDATORY)
    public void send(
            User recipient,
            String type,
            String title,
            String message,
            String referenceType,
            UUID referenceId
    ) {
        if (recipient == null || recipient.getId() == null) {
            return;
        }
        if (referenceId != null
                && notificationRepository
                        .existsByUserIdAndTypeAndReferenceTypeAndReferenceIdAndMessageAndReadFalseAndDeletedAtIsNull(
                                recipient.getId(), type, referenceType, referenceId, message)) {
            return;
        }
        notificationRepository.save(Notification.builder()
                .user(recipient)
                .type(type)
                .title(title)
                .message(message)
                .referenceType(referenceType)
                .referenceId(referenceId)
                .read(false)
                .build());
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> getMyNotifications(
            UUID callerUserId,
            boolean unreadOnly,
            int page,
            int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        Page<Notification> result = unreadOnly
                ? notificationRepository.findByUserIdAndReadFalseAndDeletedAtIsNullOrderByCreatedAtDesc(
                        callerUserId, pageable)
                : notificationRepository.findByUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(
                        callerUserId, pageable);
        return PageResponse.from(result.map(NotificationResponse::from));
    }

    @Transactional(readOnly = true)
    public UnreadCountResponse getUnreadCount(UUID callerUserId) {
        long count = notificationRepository.countByUserIdAndReadFalseAndDeletedAtIsNull(callerUserId);
        return new UnreadCountResponse(count);
    }

    @Transactional
    public NotificationResponse markAsRead(UUID notificationId, UUID callerUserId) {
        Notification notification = notificationRepository.findByIdAndDeletedAtIsNull(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));

        if (!notification.getUser().getId().equals(callerUserId)) {
            throw new ForbiddenActionException("You can only mark your own notifications as read");
        }

        if (!notification.isRead()) {
            notification.setRead(true);
            notification.setReadAt(Instant.now());
            notification = notificationRepository.save(notification);
        }
        return NotificationResponse.from(notification);
    }

    @Transactional
    public MarkAllReadResponse markAllAsRead(UUID callerUserId) {
        int updated = notificationRepository.markAllAsReadByUserId(callerUserId, Instant.now());
        return new MarkAllReadResponse(updated);
    }
}
