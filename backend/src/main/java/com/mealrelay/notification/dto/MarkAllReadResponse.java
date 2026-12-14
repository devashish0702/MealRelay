package com.mealrelay.notification.dto;

/**
 * Response DTO reporting how many unread notifications were marked as read.
 */
public record MarkAllReadResponse(int markedCount) {
}
