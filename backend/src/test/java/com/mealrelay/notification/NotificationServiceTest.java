package com.mealrelay.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mealrelay.common.exception.ForbiddenActionException;
import com.mealrelay.notification.dto.MarkAllReadResponse;
import com.mealrelay.notification.dto.NotificationResponse;
import com.mealrelay.notification.dto.UnreadCountResponse;
import com.mealrelay.notification.entity.Notification;
import com.mealrelay.notification.repository.NotificationRepository;
import com.mealrelay.notification.service.NotificationService;
import com.mealrelay.user.entity.User;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @InjectMocks
    private NotificationService notificationService;

    @Test
    void shouldSuppressDuplicateUnreadNotificationsForSameReferenceAndMessage() {
        UUID userId = UUID.randomUUID();
        UUID claimId = UUID.randomUUID();
        User recipient = User.builder().id(userId).build();

        when(notificationRepository
                .existsByUserIdAndTypeAndReferenceTypeAndReferenceIdAndMessageAndReadFalseAndDeletedAtIsNull(
                        userId, "CLAIM_CREATED", "CLAIM", claimId, "New claim received"))
                .thenReturn(false)
                .thenReturn(true);

        notificationService.send(recipient, "CLAIM_CREATED", "Claim", "New claim received", "CLAIM", claimId);
        notificationService.send(recipient, "CLAIM_CREATED", "Claim", "New claim received", "CLAIM", claimId);

        verify(notificationRepository).save(any(Notification.class));
    }

    @Test
    void shouldBlockNonOwnerFromMarkingNotificationAsRead() {
        UUID ownerId = UUID.randomUUID();
        UUID intruderId = UUID.randomUUID();
        Notification n = Notification.builder()
                .id(UUID.randomUUID())
                .user(User.builder().id(ownerId).build())
                .type("DELIVERY_ARRIVED")
                .title("Arrived")
                .message("Food arrived")
                .read(false)
                .build();

        when(notificationRepository.findByIdAndDeletedAtIsNull(n.getId())).thenReturn(Optional.of(n));

        assertThatThrownBy(() -> notificationService.markAsRead(n.getId(), intruderId))
                .isInstanceOf(ForbiddenActionException.class);
        verify(notificationRepository, never()).save(any());
    }

    @Test
    void shouldMarkOwnedNotificationReadIdempotentlyAndTrackCounts() {
        UUID ownerId = UUID.randomUUID();
        Notification n = Notification.builder()
                .id(UUID.randomUUID())
                .user(User.builder().id(ownerId).build())
                .type("CLAIM_APPROVED")
                .title("Approved")
                .message("Approved")
                .read(false)
                .createdAt(Instant.now())
                .build();

        when(notificationRepository.findByIdAndDeletedAtIsNull(n.getId())).thenReturn(Optional.of(n));
        when(notificationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(notificationRepository.countByUserIdAndReadFalseAndDeletedAtIsNull(ownerId)).thenReturn(3L);
        when(notificationRepository.markAllAsReadByUserId(any(), any())).thenReturn(2);

        NotificationResponse resp = notificationService.markAsRead(n.getId(), ownerId);
        assertThat(resp.isRead()).isTrue();
        assertThat(resp.readAt()).isNotNull();

        Instant firstReadAt = resp.readAt();
        NotificationResponse second = notificationService.markAsRead(n.getId(), ownerId);
        assertThat(second.readAt()).isEqualTo(firstReadAt);

        UnreadCountResponse unread = notificationService.getUnreadCount(ownerId);
        assertThat(unread.unreadCount()).isEqualTo(3L);

        MarkAllReadResponse allRead = notificationService.markAllAsRead(ownerId);
        assertThat(allRead.markedCount()).isEqualTo(2);
    }
}
