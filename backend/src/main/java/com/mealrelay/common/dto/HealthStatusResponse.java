package com.mealrelay.common.dto;

import java.time.Instant;

/**
 * Payload returned by the public API health check endpoint.
 */
public record HealthStatusResponse(
        String status,
        String application,
        Instant timestamp
) {
}
