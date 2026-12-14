package com.mealrelay.volunteer.dto;

import com.mealrelay.volunteer.enums.AvailabilityStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Request payload for toggling volunteer availability ({@code AVAILABLE} or {@code OFFLINE}).
 */
public record UpdateAvailabilityRequest(
        @NotNull(message = "Availability status is required")
        AvailabilityStatus availabilityStatus
) {
}
