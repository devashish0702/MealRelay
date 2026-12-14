package com.mealrelay.volunteer.dto;

import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.volunteer.entity.VolunteerProfile;
import com.mealrelay.volunteer.enums.AvailabilityStatus;
import com.mealrelay.volunteer.enums.VehicleType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Response DTO representing a volunteer's profile and current availability.
 */
public record VolunteerProfileResponse(
        UUID id,
        UUID userId,
        String fullName,
        String email,
        String phone,
        String city,
        String pincode,
        BigDecimal latitude,
        BigDecimal longitude,
        VehicleType vehicleType,
        BigDecimal maxCapacityKg,
        AvailabilityStatus availabilityStatus,
        VerificationStatus verificationStatus,
        Integer completedDeliveriesCount,
        Instant verifiedAt,
        String rejectionReason,
        Instant createdAt,
        Instant updatedAt
) {

    public static VolunteerProfileResponse from(VolunteerProfile vp) {
        return new VolunteerProfileResponse(
                vp.getId(),
                vp.getUser().getId(),
                vp.getUser().getFullName(),
                vp.getUser().getEmail(),
                vp.getUser().getPhone(),
                vp.getCity(),
                vp.getPincode(),
                vp.getLatitude(),
                vp.getLongitude(),
                vp.getVehicleType(),
                vp.getMaxCapacityKg(),
                vp.getAvailabilityStatus(),
                vp.getVerificationStatus(),
                vp.getCompletedDeliveriesCount(),
                vp.getVerifiedAt(),
                vp.getRejectionReason(),
                vp.getCreatedAt(),
                vp.getUpdatedAt()
        );
    }
}
