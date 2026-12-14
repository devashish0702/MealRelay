package com.mealrelay.delivery.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for marking a delivery as {@code FAILED} with a mandatory reason.
 */
public record FailDeliveryRequest(
        @NotBlank(message = "Failure reason is required")
        @Size(max = 255, message = "Failure reason must not exceed 255 characters")
        String failureReason
) {
}
