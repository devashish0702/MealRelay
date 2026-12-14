package com.mealrelay.claim.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for cancelling a claim prior to pickup.
 */
public record CancelClaimRequest(
        @NotBlank(message = "Cancellation reason is required")
        @Size(max = 255, message = "Cancellation reason must not exceed 255 characters")
        String reason
) {
}
