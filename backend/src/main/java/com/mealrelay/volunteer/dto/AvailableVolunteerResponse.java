package com.mealrelay.volunteer.dto;

import com.mealrelay.volunteer.entity.VolunteerProfile;
import com.mealrelay.volunteer.enums.AvailabilityStatus;
import com.mealrelay.volunteer.enums.VehicleType;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Summary of an approved, available volunteer shown to NGOs/Admins for assignment.
 */
public record AvailableVolunteerResponse(
        UUID volunteerUserId,
        String fullName,
        String phone,
        String city,
        String pincode,
        VehicleType vehicleType,
        BigDecimal maxCapacityKg,
        AvailabilityStatus availabilityStatus,
        Integer completedDeliveriesCount
) {

    public static AvailableVolunteerResponse from(VolunteerProfile vp) {
        return new AvailableVolunteerResponse(
                vp.getUser().getId(),
                vp.getUser().getFullName(),
                vp.getUser().getPhone(),
                vp.getCity(),
                vp.getPincode(),
                vp.getVehicleType(),
                vp.getMaxCapacityKg(),
                vp.getAvailabilityStatus(),
                vp.getCompletedDeliveriesCount()
        );
    }
}
