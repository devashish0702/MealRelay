package com.mealrelay.volunteer.dto;

import com.mealrelay.claim.entity.Claim;
import com.mealrelay.delivery.entity.Delivery;
import com.mealrelay.delivery.enums.DeliveryStatus;
import com.mealrelay.donation.entity.Donation;
import com.mealrelay.donation.enums.QuantityUnit;
import java.time.Instant;
import java.util.UUID;

/**
 * Open unassigned delivery task visible to verified volunteers.
 */
public record OpenDeliveryTaskResponse(
        UUID claimId,
        UUID deliveryId,
        DeliveryStatus deliveryStatus,
        String foodName,
        Integer claimedQuantity,
        QuantityUnit quantityUnit,
        String providerOrgName,
        String pickupAddress,
        String city,
        String state,
        String ngoOrgName,
        String dropoffAddress,
        Instant pickupDeadline,
        Instant expiryAt
) {

    public static OpenDeliveryTaskResponse from(Delivery delivery) {
        Claim claim = delivery.getClaim();
        Donation donation = claim.getDonation();
        return new OpenDeliveryTaskResponse(
                claim.getId(),
                delivery.getId(),
                delivery.getStatus(),
                donation.getFoodName(),
                claim.getClaimedQuantity(),
                donation.getQuantityUnit(),
                donation.getProviderOrg().getName(),
                donation.getPickupAddress(),
                donation.getCity(),
                donation.getState(),
                claim.getNgoOrg().getName(),
                claim.getNgoOrg().getAddress(),
                donation.getPickupDeadline(),
                donation.getExpiryAt()
        );
    }
}
