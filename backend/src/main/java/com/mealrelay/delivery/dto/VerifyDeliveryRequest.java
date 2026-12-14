package com.mealrelay.delivery.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request payload submitted by the claiming NGO (or Admin) to verify receipt using the 6-digit delivery OTP.
 */
public record VerifyDeliveryRequest(
        @NotBlank(message = "Delivery OTP is required")
        @Pattern(regexp = "^[0-9]{6}$", message = "Delivery OTP must be a 6-digit numeric code")
        String deliveryOtp,

        @Size(max = 500, message = "Notes must not exceed 500 characters")
        String notes
) {
}
