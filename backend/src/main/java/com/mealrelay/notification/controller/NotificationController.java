package com.mealrelay.notification.controller;

import com.mealrelay.common.dto.ApiResponse;
import com.mealrelay.common.dto.PageResponse;
import com.mealrelay.common.security.SecurityUtils;
import com.mealrelay.notification.dto.MarkAllReadResponse;
import com.mealrelay.notification.dto.NotificationResponse;
import com.mealrelay.notification.dto.UnreadCountResponse;
import com.mealrelay.notification.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for caller-scoped in-app notifications.
 */
@RestController
@RequestMapping("/api/v1/notifications")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "In-app notification history, unread count, and read state management")
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    @Operation(summary = "List the authenticated user's notification history")
    public ResponseEntity<ApiResponse<PageResponse<NotificationResponse>>> getMyNotifications(
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageResponse<NotificationResponse> response = notificationService.getMyNotifications(
                SecurityUtils.getCurrentUserId(),
                unreadOnly,
                page,
                size
        );
        return ResponseEntity.ok(ApiResponse.ok("Notifications fetched", response));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Get unread notification count for the authenticated user")
    public ResponseEntity<ApiResponse<UnreadCountResponse>> getUnreadCount() {
        UnreadCountResponse response = notificationService.getUnreadCount(SecurityUtils.getCurrentUserId());
        return ResponseEntity.ok(ApiResponse.ok("Unread count fetched", response));
    }

    @PatchMapping("/{notificationId}/read")
    @Operation(summary = "Mark a single owned notification as read")
    public ResponseEntity<ApiResponse<NotificationResponse>> markAsRead(@PathVariable UUID notificationId) {
        NotificationResponse response = notificationService.markAsRead(
                notificationId,
                SecurityUtils.getCurrentUserId()
        );
        return ResponseEntity.ok(ApiResponse.ok("Notification marked as read", response));
    }

    @PatchMapping("/read-all")
    @Operation(summary = "Mark all unread notifications for the authenticated user as read")
    public ResponseEntity<ApiResponse<MarkAllReadResponse>> markAllAsRead() {
        MarkAllReadResponse response = notificationService.markAllAsRead(SecurityUtils.getCurrentUserId());
        return ResponseEntity.ok(ApiResponse.ok("All notifications marked as read", response));
    }
}
