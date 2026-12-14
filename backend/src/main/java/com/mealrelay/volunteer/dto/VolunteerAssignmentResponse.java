package com.mealrelay.volunteer.dto;

import com.mealrelay.claim.entity.Claim;
import com.mealrelay.delivery.entity.Delivery;
import com.mealrelay.delivery.enums.DeliveryStatus;
import com.mealrelay.donation.entity.Donation;
import com.mealrelay.donation.enums.QuantityUnit;
import com.mealrelay.volunteer.entity.VolunteerAssignment;
import com.mealrelay.volunteer.enums.AssignmentMode;
import com.mealrelay.volunteer.enums.AssignmentStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * Response DTO representing a volunteer assignment (OTPs intentionally excluded for volunteer security).
 */
public record VolunteerAssignmentResponse(
        UUID assignmentId,
        UUID claimId,
        UUID deliveryId,
        UUID volunteerUserId,
        AssignmentMode assignmentMode,
        AssignmentStatus status,
        DeliveryStatus deliveryStatus,
        String foodName,
        Integer claimedQuantity,
        QuantityUnit quantityUnit,
        String providerOrgName,
        String pickupAddress,
        String ngoOrgName,
        String dropoffAddress,
        Instant pickupDeadline,
        Instant expiryAt,
        Instant assignedAt,
        Instant acceptedAt,
        Instant releasedAt,
        String releaseReason
) {

    public static VolunteerAssignmentResponse from(VolunteerAssignment assignment, Delivery delivery) {
        Claim claim = assignment.getClaim();
        Donation donation = claim.getDonation();
        return new VolunteerAssignmentResponse(
                assignment.getId(),
                claim.getId(),
                delivery != null ? delivery.getId() : null,
                assignment.getVolunteerUser().getId(),
                assignment.getAssignmentMode(),
                assignment.getStatus(),
                delivery != null ? delivery.getStatus() : null,
                donation.getFoodName(),
                claim.getClaimedQuantity(),
                donation.getQuantityUnit(),
                donation.getProviderOrg().getName(),
                donation.getPickupAddress(),
                claim.getNgoOrg().getName(),
                claim.getNgoOrg().getAddress(),
                donation.getPickupDeadline(),
                donation.getExpiryAt(),
                assignment.getAssignedAt(),
                assignment.getAcceptedAt(),
                assignment.getReleasedAt(),
                assignment.getReleaseReason()
        );
    }
}
