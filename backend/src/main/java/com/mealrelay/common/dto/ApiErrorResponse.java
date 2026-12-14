package com.mealrelay.common.dto;

import java.time.Instant;
import java.util.Map;

/**
 * Standard error response envelope returned by {@code GlobalExceptionHandler}.
 */
public record ApiErrorResponse(
        boolean success,
        String errorCode,
        String message,
        String path,
        Map<String, String> validationErrors,
        Instant timestamp
) {

    public static ApiErrorResponse of(
            String errorCode,
            String message,
            String path,
            Map<String, String> validationErrors
    ) {
        return new ApiErrorResponse(
                false,
                errorCode,
                message,
                path,
                validationErrors == null || validationErrors.isEmpty() ? null : validationErrors,
                Instant.now()
        );
    }
}
