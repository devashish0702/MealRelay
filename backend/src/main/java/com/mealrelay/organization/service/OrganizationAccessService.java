package com.mealrelay.organization.service;

import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.common.exception.AccountNotVerifiedException;
import com.mealrelay.common.exception.ForbiddenActionException;
import com.mealrelay.common.exception.ResourceNotFoundException;
import com.mealrelay.organization.entity.Organization;
import com.mealrelay.organization.entity.OrganizationMember;
import com.mealrelay.organization.enums.MemberRole;
import com.mealrelay.organization.enums.OrganizationType;
import com.mealrelay.organization.repository.OrganizationMemberRepository;
import com.mealrelay.organization.repository.OrganizationRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reusable membership and verification gate enforcing organization access across modules.
 */
@Service
@RequiredArgsConstructor
public class OrganizationAccessService {

    private final OrganizationRepository organizationRepository;
    private final OrganizationMemberRepository organizationMemberRepository;

    @Transactional(readOnly = true)
    public Organization findActiveOrganizationOrThrow(UUID orgId) {
        return organizationRepository.findByIdAndDeletedAtIsNull(orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
    }

    @Transactional(readOnly = true)
    public OrganizationMember requireActiveMember(UUID orgId, UUID userId) {
        findActiveOrganizationOrThrow(orgId);
        return organizationMemberRepository
                .findByOrganizationIdAndUserIdAndActiveTrueAndDeletedAtIsNull(orgId, userId)
                .orElseThrow(() -> new ForbiddenActionException(
                        "You are not an active member of this organization"
                ));
    }

    @Transactional(readOnly = true)
    public OrganizationMember requireManagerMember(UUID orgId, UUID userId) {
        OrganizationMember member = requireActiveMember(orgId, userId);
        if (member.getMemberRole() != MemberRole.OWNER && member.getMemberRole() != MemberRole.ADMIN) {
            throw new ForbiddenActionException(
                    "Only organization OWNER or ADMIN members can perform this action"
            );
        }
        return member;
    }

    @Transactional(readOnly = true)
    public Organization requireVerifiedProvider(UUID orgId, UUID userId) {
        return requireVerifiedOrganization(orgId, userId, OrganizationType.PROVIDER);
    }

    @Transactional(readOnly = true)
    public Organization requireVerifiedNgo(UUID orgId, UUID userId) {
        return requireVerifiedOrganization(orgId, userId, OrganizationType.NGO);
    }

    private Organization requireVerifiedOrganization(
            UUID orgId,
            UUID userId,
            OrganizationType expectedType
    ) {
        OrganizationMember member = requireActiveMember(orgId, userId);
        Organization organization = member.getOrganization();

        if (organization.getOrganizationType() != expectedType) {
            throw new ForbiddenActionException(
                    "Organization must be of type " + expectedType + " for this operation"
            );
        }
        if (organization.getVerificationStatus() != VerificationStatus.VERIFIED) {
            throw new AccountNotVerifiedException(
                    "Organization verification status is " + organization.getVerificationStatus()
                            + ". Admin verification is required."
            );
        }
        return organization;
    }
}
