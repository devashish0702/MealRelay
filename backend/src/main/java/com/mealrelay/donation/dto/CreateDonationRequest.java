package com.mealrelay.donation.dto;

import com.mealrelay.donation.enums.ClaimApprovalPolicy;
import com.mealrelay.donation.enums.DietaryType;
import com.mealrelay.donation.enums.FoodCategory;
import com.mealrelay.donation.enums.QuantityUnit;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Request payload for publishing a surplus food donation.
 */
public record CreateDonationRequest(
        UUID organizationId,

        @NotBlank(message = "Food name is required")
        @Size(max = 150, message = "Food name must not exceed 150 characters")
        String foodName,

        @Size(max = 2000, message = "Description must not exceed 2000 characters")
        String description,

        @NotNull(message = "Food category is required")
        FoodCategory foodCategory,

        DietaryType dietaryType,

        @NotNull(message = "Total quantity is required")
        @Min(value = 1, message = "Total quantity must be at least 1")
        @Max(value = 100000, message = "Total quantity must not exceed 100,000")
        Integer totalQuantity,

        @NotNull(message = "Quantity unit is required")
        QuantityUnit quantityUnit,

        Instant preparedAt,

        @NotNull(message = "Expiry timestamp is required")
        @Future(message = "Expiry timestamp must be in the future")
        Instant expiryAt,

        @NotNull(message = "Pickup deadline is required")
        @Future(message = "Pickup deadline must be in the future")
        Instant pickupDeadline,

        @NotBlank(message = "Pickup address is required")
        String pickupAddress,

        @NotBlank(message = "City is required")
        @Size(max = 100, message = "City must not exceed 100 characters")
        String city,

        @NotBlank(message = "State is required")
        @Size(max = 100, message = "State must not exceed 100 characters")
        String state,

        @Size(max = 500, message = "Image URL must not exceed 500 characters")
        @Pattern(regexp = "^$|^https?://.*", message = "Image URL must be an HTTP or HTTPS URL")
        String imageUrl,

        @DecimalMin(value = "-90.0", message = "Latitude must be >= -90")
        @DecimalMax(value = "90.0", message = "Latitude must be <= 90")
        BigDecimal latitude,

        @DecimalMin(value = "-180.0", message = "Longitude must be >= -180")
        @DecimalMax(value = "180.0", message = "Longitude must be <= 180")
        BigDecimal longitude,

        @Size(max = 255, message = "Storage instructions must not exceed 255 characters")
        String storageInstructions,

        @NotNull(message = "Food safety acceptance is required")
        @AssertTrue(message = "You must confirm food safety compliance and platform acceptance rules")
        Boolean foodSafetyAccepted,

        ClaimApprovalPolicy approvalPolicy
) {
    public CreateDonationRequest(
            UUID organizationId,
            String foodName,
            String description,
            FoodCategory foodCategory,
            DietaryType dietaryType,
            Integer totalQuantity,
            QuantityUnit quantityUnit,
            Instant preparedAt,
            Instant expiryAt,
            Instant pickupDeadline,
            String pickupAddress,
            String city,
            String state,
            String imageUrl,
            BigDecimal latitude,
            BigDecimal longitude,
            String storageInstructions,
            Boolean foodSafetyAccepted
    ) {
        this(
                organizationId, foodName, description, foodCategory, dietaryType,
                totalQuantity, quantityUnit, preparedAt, expiryAt, pickupDeadline,
                pickupAddress, city, state, imageUrl, latitude, longitude,
                storageInstructions, foodSafetyAccepted, ClaimApprovalPolicy.AUTO_APPROVE
        );
    }
}
