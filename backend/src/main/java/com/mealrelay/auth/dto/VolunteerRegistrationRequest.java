package com.mealrelay.auth.dto;

import com.mealrelay.volunteer.enums.VehicleType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Volunteer profile details supplied during VOLUNTEER registration.
 */
public record VolunteerRegistrationRequest(
        @NotBlank(message = "City is required")
        @Size(max = 100, message = "City must not exceed 100 characters")
        String city,

        @NotBlank(message = "Pincode is required")
        @Size(max = 20, message = "Pincode must not exceed 20 characters")
        String pincode,

        @NotNull(message = "Vehicle type is required")
        VehicleType vehicleType,

        @DecimalMin(value = "0.5", message = "Max capacity must be at least 0.5 kg")
        @DecimalMax(value = "1000.0", message = "Max capacity must not exceed 1000.0 kg")
        BigDecimal maxCapacityKg
) {
}
