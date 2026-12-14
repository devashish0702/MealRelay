package com.mealrelay.delivery.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request payload submitted by the assigned volunteer to verify food pickup using the Provider's 6-digit OTP.
 */
public record PickupOtpRequest(
        @NotBlank(message = "Pickup OTP is required")
        @Pattern(regexp = "^[0-9]{6}$", message = "Pickup OTP must be a 6-digit numeric code")
        String pickupOtp,

        @Size(max = 500, message = "Pickup notes must not exceed 500 characters")
        String pickupNotes
) {
}
