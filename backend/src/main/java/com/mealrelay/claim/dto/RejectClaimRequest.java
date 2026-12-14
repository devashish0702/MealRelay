package com.mealrelay.claim.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload when a Provider rejects a pending claim.
 */
public record RejectClaimRequest(
        @NotBlank(message = "Rejection reason is required")
        @Size(max = 255, message = "Rejection reason must not exceed 255 characters")
        String reason
) {
}
