package com.mealrelay.organization.dto;

import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.organization.entity.Organization;
import com.mealrelay.organization.enums.OrganizationType;
import com.mealrelay.organization.enums.ProviderSubtype;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Public/member-safe DTO representing an {@link Organization}.
 */
public record OrganizationResponse(
        UUID id,
        String name,
        OrganizationType organizationType,
        ProviderSubtype providerSubtype,
        String registrationOrPermitNumber,
        String address,
        String city,
        String pincode,
        BigDecimal latitude,
        BigDecimal longitude,
        Integer serviceRadiusKm,
        Integer beneficiaryCapacity,
        String operatingHours,
        VerificationStatus verificationStatus,
        Instant verifiedAt,
        String rejectionReason,
        Instant createdAt,
        Instant updatedAt
) {

    public static OrganizationResponse from(Organization org) {
        return new OrganizationResponse(
                org.getId(),
                org.getName(),
                org.getOrganizationType(),
                org.getProviderSubtype(),
                org.getRegistrationOrPermitNumber(),
                org.getAddress(),
                org.getCity(),
                org.getPincode(),
                org.getLatitude(),
                org.getLongitude(),
                org.getServiceRadiusKm(),
                org.getBeneficiaryCapacity(),
                org.getOperatingHours(),
                org.getVerificationStatus(),
                org.getVerifiedAt(),
                org.getRejectionReason(),
                org.getCreatedAt(),
                org.getUpdatedAt()
        );
    }
}
