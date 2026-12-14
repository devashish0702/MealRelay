package com.mealrelay.claim.dto;

import com.mealrelay.claim.entity.Claim;
import com.mealrelay.claim.enums.ClaimStatus;
import com.mealrelay.delivery.entity.Delivery;
import com.mealrelay.delivery.enums.DeliveryStatus;
import com.mealrelay.donation.entity.Donation;
import java.time.Instant;
import java.util.UUID;

/**
 * API response DTO representing a {@link Claim} with role-filtered OTP visibility.
 */
public record ClaimResponse(
        UUID id,
        UUID donationId,
        String foodName,
        UUID providerOrgId,
        String providerOrgName,
        UUID ngoOrgId,
        String ngoOrgName,
        UUID claimedByUserId,
        Integer claimedQuantity,
        Integer remainingDonationQuantity,
        ClaimStatus status,
        String notes,
        UUID deliveryId,
        DeliveryStatus deliveryStatus,
        boolean pickupOtpIssued,
        boolean deliveryOtpIssued,
        Instant claimedAt,
        Instant cancelledAt,
        String cancellationReason,
        Instant createdAt,
        Instant updatedAt
) {

    public static ClaimResponse from(
            Claim claim,
            Delivery delivery,
            boolean includePickupOtp,
            boolean includeDeliveryOtp
    ) {
        Donation donation = claim.getDonation();
        return new ClaimResponse(
                claim.getId(),
                donation.getId(),
                donation.getFoodName(),
                donation.getProviderOrg().getId(),
                donation.getProviderOrg().getName(),
                claim.getNgoOrg().getId(),
                claim.getNgoOrg().getName(),
                claim.getClaimedByUser().getId(),
                claim.getClaimedQuantity(),
                donation.getAvailableQuantity(),
                claim.getStatus(),
                claim.getNotes(),
                delivery != null ? delivery.getId() : null,
                delivery != null ? delivery.getStatus() : null,
                delivery != null && includePickupOtp && delivery.getPickupOtpHash() != null,
                delivery != null && includeDeliveryOtp && delivery.getDeliveryOtpHash() != null,
                claim.getClaimedAt(),
                claim.getCancelledAt(),
                claim.getCancellationReason(),
                claim.getCreatedAt(),
                claim.getUpdatedAt()
        );
    }
}
