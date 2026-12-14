package com.mealrelay.auth.dto;

import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.organization.enums.MemberRole;
import com.mealrelay.organization.enums.OrganizationType;
import com.mealrelay.user.enums.AccountStatus;
import com.mealrelay.user.enums.UserRole;
import com.mealrelay.volunteer.enums.AvailabilityStatus;
import com.mealrelay.volunteer.enums.VehicleType;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Summary of the currently authenticated user, verification state, and linked org/volunteer profile.
 */
public record CurrentUserResponse(
        UUID userId,
        String email,
        String fullName,
        String phone,
        UserRole role,
        AccountStatus accountStatus,
        VerificationStatus verificationStatus,
        List<OrganizationMembershipSummary> organizations,
        VolunteerSummary volunteerProfile
) {

    public record OrganizationMembershipSummary(
            UUID organizationId,
            String name,
            OrganizationType organizationType,
            VerificationStatus verificationStatus,
            MemberRole memberRole
    ) {
    }

    public record VolunteerSummary(
            UUID volunteerProfileId,
            String city,
            VehicleType vehicleType,
            BigDecimal maxCapacityKg,
            AvailabilityStatus availabilityStatus,
            VerificationStatus verificationStatus
    ) {
    }
}
