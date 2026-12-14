package com.mealrelay.common.dto;

import java.time.Instant;

/**
 * Standard success response envelope for all MealRelay REST APIs.
 *
 * @param <T> payload type returned to the client
 */
public record ApiResponse<T>(
        boolean success,
        String message,
        T data,
        Instant timestamp
) {

    public static <T> ApiResponse<T> ok(String message, T data) {
        return new ApiResponse<>(true, message, data, Instant.now());
    }

    public static ApiResponse<Void> ok(String message) {
        return new ApiResponse<>(true, message, null, Instant.now());
    }
}
