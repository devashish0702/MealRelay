package com.mealrelay.volunteer.dto;

import com.mealrelay.volunteer.enums.VehicleType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Request payload for updating a volunteer's location and vehicle details.
 */
public record UpdateVolunteerProfileRequest(
        @NotBlank(message = "City is required")
        @Size(max = 100, message = "City must not exceed 100 characters")
        String city,

        @NotBlank(message = "Pincode is required")
        @Size(max = 20, message = "Pincode must not exceed 20 characters")
        String pincode,

        @DecimalMin(value = "-90.0", message = "Latitude must be >= -90")
        @DecimalMax(value = "90.0", message = "Latitude must be <= 90")
        BigDecimal latitude,

        @DecimalMin(value = "-180.0", message = "Longitude must be >= -180")
        @DecimalMax(value = "180.0", message = "Longitude must be <= 180")
        BigDecimal longitude,

        @NotNull(message = "Vehicle type is required")
        VehicleType vehicleType,

        @NotNull(message = "Max capacity is required")
        @DecimalMin(value = "0.5", message = "Max capacity must be at least 0.5 kg")
        @DecimalMax(value = "1000.0", message = "Max capacity must not exceed 1000.0 kg")
        BigDecimal maxCapacityKg
) {
}
