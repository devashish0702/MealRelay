package com.mealrelay.donation.dto;

import com.mealrelay.donation.entity.Donation;
import com.mealrelay.donation.enums.ClaimApprovalPolicy;
import com.mealrelay.donation.enums.DietaryType;
import com.mealrelay.donation.enums.DonationStatus;
import com.mealrelay.donation.enums.FoodCategory;
import com.mealrelay.donation.enums.QuantityUnit;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * API response DTO representing a surplus food {@link Donation}.
 */
public record DonationResponse(
        UUID id,
        UUID providerOrgId,
        String providerOrgName,
        UUID createdByUserId,
        String foodName,
        String description,
        FoodCategory foodCategory,
        DietaryType dietaryType,
        Integer totalQuantity,
        Integer availableQuantity,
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
        boolean foodSafetyAccepted,
        ClaimApprovalPolicy approvalPolicy,
        DonationStatus status,
        Instant createdAt,
        Instant updatedAt
) {

    public static DonationResponse from(Donation donation) {
        return new DonationResponse(
                donation.getId(),
                donation.getProviderOrg().getId(),
                donation.getProviderOrg().getName(),
                donation.getCreatedByUser().getId(),
                donation.getFoodName(),
                donation.getDescription(),
                donation.getFoodCategory(),
                donation.getDietaryType(),
                donation.getTotalQuantity(),
                donation.getAvailableQuantity(),
                donation.getQuantityUnit(),
                donation.getPreparedAt(),
                donation.getExpiryAt(),
                donation.getPickupDeadline(),
                donation.getPickupAddress(),
                donation.getCity(),
                donation.getState(),
                donation.getImageUrl(),
                donation.getLatitude(),
                donation.getLongitude(),
                donation.getStorageInstructions(),
                donation.isFoodSafetyAccepted(),
                donation.getApprovalPolicy(),
                donation.getStatus(),
                donation.getCreatedAt(),
                donation.getUpdatedAt()
        );
    }
}
