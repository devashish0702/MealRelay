package com.mealrelay.volunteer.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * Request payload for an NGO or Admin assigning a specific volunteer to a claim.
 */
public record AssignVolunteerRequest(
        @NotNull(message = "Volunteer user ID is required")
        UUID volunteerUserId
) {
}
