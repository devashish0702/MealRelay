package com.mealrelay.donation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for cancelling a donation prior to pickup.
 */
public record CancelDonationRequest(
        @NotBlank(message = "Cancellation reason is required")
        @Size(max = 255, message = "Cancellation reason must not exceed 255 characters")
        String reason
) {
}
