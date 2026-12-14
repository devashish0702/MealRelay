package com.mealrelay.organization.dto;

import com.mealrelay.organization.enums.ProviderSubtype;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Request payload for updating an existing organization's profile.
 */
public record UpdateOrganizationRequest(
        @NotBlank(message = "Organization name is required")
        @Size(max = 150, message = "Organization name must not exceed 150 characters")
        String name,

        ProviderSubtype providerSubtype,

        @Size(max = 100, message = "Registration or permit number must not exceed 100 characters")
        String registrationOrPermitNumber,

        @NotBlank(message = "Address is required")
        String address,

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

        @Min(value = 1, message = "Service radius must be at least 1 km")
        @Max(value = 200, message = "Service radius must not exceed 200 km")
        Integer serviceRadiusKm,

        @Min(value = 1, message = "Beneficiary capacity must be at least 1")
        Integer beneficiaryCapacity,

        @Size(max = 100, message = "Operating hours must not exceed 100 characters")
        String operatingHours
) {
}
