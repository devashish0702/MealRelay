package com.mealrelay.volunteer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for rejecting or releasing a volunteer assignment prior to pickup.
 */
public record ReleaseAssignmentRequest(
        @NotBlank(message = "Reason is required")
        @Size(max = 255, message = "Reason must not exceed 255 characters")
        String reason
) {
}
