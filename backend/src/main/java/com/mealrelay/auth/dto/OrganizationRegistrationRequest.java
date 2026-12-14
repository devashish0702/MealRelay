package com.mealrelay.auth.dto;

import com.mealrelay.organization.enums.ProviderSubtype;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Organization details supplied during PROVIDER or NGO registration.
 */
public record OrganizationRegistrationRequest(
        @NotBlank(message = "Organization name is required")
        @Size(max = 150, message = "Organization name must not exceed 150 characters")
        String name,

        ProviderSubtype providerSubtype,

        @Size(max = 100, message = "Registration or permit number must not exceed 100 characters")
        String registrationOrPermitNumber,

        @NotBlank(message = "Organization address is required")
        String address,

        @NotBlank(message = "City is required")
        @Size(max = 100, message = "City must not exceed 100 characters")
        String city,

        @NotBlank(message = "Pincode is required")
        @Size(max = 20, message = "Pincode must not exceed 20 characters")
        String pincode,

        @Size(max = 100, message = "Operating hours must not exceed 100 characters")
        String operatingHours,

        @Min(value = 1, message = "Service radius must be at least 1 km")
        @Max(value = 200, message = "Service radius must not exceed 200 km")
        Integer serviceRadiusKm,

        @Min(value = 1, message = "Beneficiary capacity must be at least 1")
        Integer beneficiaryCapacity
) {
}
