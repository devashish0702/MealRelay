package com.mealrelay.delivery.dto;

import com.mealrelay.claim.entity.Claim;
import com.mealrelay.delivery.entity.Delivery;
import com.mealrelay.delivery.enums.DeliveryStatus;
import com.mealrelay.donation.entity.Donation;
import com.mealrelay.donation.enums.QuantityUnit;
import java.time.Instant;
import java.util.UUID;

/**
 * Safe API representation of a {@link Delivery}. Never exposes plaintext OTPs or OTP hashes.
 */
public record DeliveryResponse(
        UUID id,
        UUID claimId,
        UUID activeAssignmentId,
        UUID volunteerUserId,
        DeliveryStatus status,
        String foodName,
        Integer claimedQuantity,
        QuantityUnit quantityUnit,
        String providerOrgName,
        String pickupAddress,
        String ngoOrgName,
        String dropoffAddress,
        boolean pickupOtpIssued,
        Instant pickupOtpExpiresAt,
        Integer pickupOtpAttempts,
        boolean deliveryOtpIssued,
        Instant deliveryOtpExpiresAt,
        Integer deliveryOtpAttempts,
        Instant pickedUpAt,
        Instant deliveredAt,
        Instant verifiedAt,
        UUID verifiedByUserId,
        String pickupNotes,
        String deliveryNotes,
        String failureReason,
        Instant createdAt,
        Instant updatedAt
) {

    public static DeliveryResponse from(Delivery delivery) {
        Claim claim = delivery.getClaim();
        Donation donation = claim.getDonation();
        return new DeliveryResponse(
                delivery.getId(),
                claim.getId(),
                delivery.getActiveAssignment() != null ? delivery.getActiveAssignment().getId() : null,
                delivery.getVolunteerUser() != null ? delivery.getVolunteerUser().getId() : null,
                delivery.getStatus(),
                donation.getFoodName(),
                claim.getClaimedQuantity(),
                donation.getQuantityUnit(),
                donation.getProviderOrg().getName(),
                donation.getPickupAddress(),
                claim.getNgoOrg().getName(),
                claim.getNgoOrg().getAddress(),
                delivery.getPickupOtpHash() != null,
                delivery.getPickupOtpExpiresAt(),
                delivery.getPickupOtpAttempts(),
                delivery.getDeliveryOtpHash() != null,
                delivery.getDeliveryOtpExpiresAt(),
                delivery.getDeliveryOtpAttempts(),
                delivery.getPickedUpAt(),
                delivery.getDeliveredAt(),
                delivery.getVerifiedAt(),
                delivery.getVerifiedByUser() != null ? delivery.getVerifiedByUser().getId() : null,
                delivery.getPickupNotes(),
                delivery.getDeliveryNotes(),
                delivery.getFailureReason(),
                delivery.getCreatedAt(),
                delivery.getUpdatedAt()
        );
    }
}
