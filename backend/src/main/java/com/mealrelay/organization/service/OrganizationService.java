package com.mealrelay.organization.service;

import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.common.exception.BusinessRuleException;
import com.mealrelay.common.exception.DuplicateResourceException;
import com.mealrelay.common.exception.ForbiddenActionException;
import com.mealrelay.common.exception.InvalidStateTransitionException;
import com.mealrelay.common.exception.ResourceNotFoundException;
import com.mealrelay.notification.service.AuditLogService;
import com.mealrelay.notification.service.NotificationService;
import com.mealrelay.organization.dto.AddMemberRequest;
import com.mealrelay.organization.dto.CreateOrganizationRequest;
import com.mealrelay.organization.dto.MyOrganizationResponse;
import com.mealrelay.organization.dto.OrganizationMemberResponse;
import com.mealrelay.organization.dto.OrganizationResponse;
import com.mealrelay.organization.dto.UpdateOrganizationRequest;
import com.mealrelay.organization.entity.Organization;
import com.mealrelay.organization.entity.OrganizationMember;
import com.mealrelay.organization.enums.MemberRole;
import com.mealrelay.organization.enums.OrganizationType;
import com.mealrelay.organization.enums.ProviderSubtype;
import com.mealrelay.organization.repository.OrganizationMemberRepository;
import com.mealrelay.organization.repository.OrganizationRepository;
import com.mealrelay.user.entity.User;
import com.mealrelay.user.enums.AccountStatus;
import com.mealrelay.user.enums.UserRole;
import com.mealrelay.user.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Business service managing organizations, staff memberships, and admin verification transitions.
 */
@Service
@RequiredArgsConstructor
public class OrganizationService {

    private final OrganizationRepository organizationRepository;
    private final OrganizationMemberRepository organizationMemberRepository;
    private final UserRepository userRepository;
    private final OrganizationAccessService organizationAccessService;
    private final AuditLogService auditLogService;
    private final NotificationService notificationService;

    @Transactional
    public OrganizationResponse createOrganization(UUID callerUserId, CreateOrganizationRequest request) {
        User caller = findActiveUserOrThrow(callerUserId);
        if (caller.getRole() != UserRole.PROVIDER && caller.getRole() != UserRole.NGO) {
            throw new ForbiddenActionException("Only PROVIDER or NGO users can create organizations");
        }

        OrganizationType orgType = caller.getRole() == UserRole.PROVIDER
                ? OrganizationType.PROVIDER
                : OrganizationType.NGO;

        validateSubtypeForType(orgType, request.providerSubtype());
        String normalizedPermit = normalizeOptionalText(request.registrationOrPermitNumber());
        if (normalizedPermit != null
                && organizationRepository.existsByRegistrationOrPermitNumberAndDeletedAtIsNull(normalizedPermit)) {
            throw new DuplicateResourceException("An organization with this registration or permit number already exists");
        }

        Organization org = organizationRepository.save(Organization.builder()
                .name(request.name().trim())
                .organizationType(orgType)
                .providerSubtype(orgType == OrganizationType.PROVIDER ? request.providerSubtype() : null)
                .registrationOrPermitNumber(normalizedPermit)
                .address(request.address().trim())
                .city(request.city().trim())
                .pincode(request.pincode().trim())
                .latitude(request.latitude())
                .longitude(request.longitude())
                .serviceRadiusKm(orgType == OrganizationType.NGO ? request.serviceRadiusKm() : null)
                .beneficiaryCapacity(orgType == OrganizationType.NGO ? request.beneficiaryCapacity() : null)
                .operatingHours(orgType == OrganizationType.PROVIDER ? normalizeOptionalText(request.operatingHours()) : null)
                .verificationStatus(VerificationStatus.PENDING)
                .build());

        organizationMemberRepository.save(OrganizationMember.builder()
                .organization(org)
                .user(caller)
                .memberRole(MemberRole.OWNER)
                .active(true)
                .build());

        auditLogService.record("ORGANIZATION", org.getId(), null, VerificationStatus.PENDING.name(), caller, "Organization created");
        return OrganizationResponse.from(org);
    }

    @Transactional(readOnly = true)
    public List<MyOrganizationResponse> getMyOrganizations(UUID callerUserId) {
        return organizationMemberRepository.findByUserIdAndActiveTrueAndDeletedAtIsNull(callerUserId)
                .stream()
                .filter(member -> member.getOrganization().getDeletedAt() == null)
                .map(MyOrganizationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrganizationResponse getOrganizationById(UUID orgId, UUID callerUserId, UserRole callerRole) {
        Organization org;
        if (callerRole == UserRole.ADMIN) {
            org = organizationAccessService.findActiveOrganizationOrThrow(orgId);
        } else {
            org = organizationAccessService.requireActiveMember(orgId, callerUserId).getOrganization();
        }
        return OrganizationResponse.from(org);
    }

    @Transactional
    public OrganizationResponse updateOrganization(
            UUID orgId,
            UUID callerUserId,
            UpdateOrganizationRequest request
    ) {
        OrganizationMember manager = organizationAccessService.requireManagerMember(orgId, callerUserId);
        Organization org = manager.getOrganization();
        OrganizationType orgType = org.getOrganizationType();

        validateSubtypeForType(orgType, request.providerSubtype());

        String normalizedPermit = normalizeOptionalText(request.registrationOrPermitNumber());
        String previousPermit = org.getRegistrationOrPermitNumber();
        boolean permitChanged = !Objects.equals(previousPermit, normalizedPermit);

        if (permitChanged && normalizedPermit != null
                && organizationRepository.existsByRegistrationOrPermitNumberAndDeletedAtIsNull(normalizedPermit)) {
            throw new DuplicateResourceException("An organization with this registration or permit number already exists");
        }

        org.setName(request.name().trim());
        org.setProviderSubtype(orgType == OrganizationType.PROVIDER ? request.providerSubtype() : null);
        org.setRegistrationOrPermitNumber(normalizedPermit);
        org.setAddress(request.address().trim());
        org.setCity(request.city().trim());
        org.setPincode(request.pincode().trim());
        org.setLatitude(request.latitude());
        org.setLongitude(request.longitude());

        if (orgType == OrganizationType.NGO) {
            org.setServiceRadiusKm(request.serviceRadiusKm());
            org.setBeneficiaryCapacity(request.beneficiaryCapacity());
        } else {
            org.setOperatingHours(normalizeOptionalText(request.operatingHours()));
        }

        if (permitChanged && org.getVerificationStatus() == VerificationStatus.VERIFIED) {
            VerificationStatus prevStatus = org.getVerificationStatus();
            org.setVerificationStatus(VerificationStatus.PENDING);
            org.setVerifiedByAdmin(null);
            org.setVerifiedAt(null);
            org.setRejectionReason(null);
            auditLogService.record(
                    "ORGANIZATION",
                    org.getId(),
                    prevStatus.name(),
                    VerificationStatus.PENDING.name(),
                    manager.getUser(),
                    "Verification reset after registration/permit number change"
            );
        }

        return OrganizationResponse.from(organizationRepository.save(org));
    }

    @Transactional(readOnly = true)
    public List<OrganizationMemberResponse> getMembers(UUID orgId, UUID callerUserId, UserRole callerRole) {
        if (callerRole == UserRole.ADMIN) {
            organizationAccessService.findActiveOrganizationOrThrow(orgId);
        } else {
            organizationAccessService.requireActiveMember(orgId, callerUserId);
        }

        return organizationMemberRepository.findByOrganizationIdAndDeletedAtIsNull(orgId)
                .stream()
                .map(OrganizationMemberResponse::from)
                .toList();
    }

    @Transactional
    public OrganizationMemberResponse addMember(UUID orgId, UUID callerUserId, AddMemberRequest request) {
        OrganizationMember manager = organizationAccessService.requireManagerMember(orgId, callerUserId);
        Organization org = manager.getOrganization();

        if (request.memberRole() == MemberRole.OWNER && manager.getMemberRole() != MemberRole.OWNER) {
            throw new ForbiddenActionException("Only an existing organization OWNER can assign the OWNER role");
        }

        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        User targetUser = userRepository.findByEmailIgnoreCaseAndDeletedAtIsNull(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + normalizedEmail));

        if (targetUser.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new BusinessRuleException("Cannot add a suspended user to an organization");
        }

        UserRole expectedUserRole = org.getOrganizationType() == OrganizationType.PROVIDER
                ? UserRole.PROVIDER
                : UserRole.NGO;
        if (targetUser.getRole() != expectedUserRole) {
            throw new BusinessRuleException(
                    "User role " + targetUser.getRole() + " does not match organization type " + org.getOrganizationType()
            );
        }

        if (organizationMemberRepository
                .findByOrganizationIdAndUserIdAndActiveTrueAndDeletedAtIsNull(orgId, targetUser.getId())
                .isPresent()) {
            throw new DuplicateResourceException("User is already an active member of this organization");
        }

        OrganizationMember saved = organizationMemberRepository.save(OrganizationMember.builder()
                .organization(org)
                .user(targetUser)
                .memberRole(request.memberRole())
                .active(true)
                .build());

        auditLogService.record(
                "ORGANIZATION_MEMBER",
                saved.getId(),
                null,
                "ACTIVE:" + request.memberRole(),
                manager.getUser(),
                "Added member " + targetUser.getEmail() + " to organization " + org.getId()
        );
        notificationService.send(
                targetUser,
                "ORG_MEMBER_ADDED",
                "Added to " + org.getName(),
                "You were added to " + org.getName() + " as " + request.memberRole() + ".",
                "ORGANIZATION",
                org.getId()
        );

        return OrganizationMemberResponse.from(saved);
    }

    @Transactional
    public void removeMember(UUID orgId, UUID memberId, UUID callerUserId) {
        OrganizationMember manager = organizationAccessService.requireManagerMember(orgId, callerUserId);

        OrganizationMember target = organizationMemberRepository.findById(memberId)
                .filter(m -> m.getDeletedAt() == null && m.getOrganization().getId().equals(orgId))
                .orElseThrow(() -> new ResourceNotFoundException("Organization member not found"));

        if (target.getMemberRole() == MemberRole.OWNER) {
            if (manager.getMemberRole() != MemberRole.OWNER) {
                throw new ForbiddenActionException("Only an OWNER can remove another OWNER");
            }
            long activeOwners = organizationMemberRepository
                    .countByOrganizationIdAndMemberRoleAndActiveTrueAndDeletedAtIsNull(orgId, MemberRole.OWNER);
            if (activeOwners <= 1) {
                throw new BusinessRuleException("Cannot remove the last active OWNER of an organization");
            }
        }

        target.setActive(false);
        target.setDeletedAt(Instant.now());
        organizationMemberRepository.save(target);

        auditLogService.record(
                "ORGANIZATION_MEMBER",
                target.getId(),
                "ACTIVE",
                "REMOVED",
                manager.getUser(),
                "Removed member from organization " + orgId
        );
    }

    @Transactional
    public OrganizationResponse verifyOrganization(UUID orgId, UUID adminUserId) {
        User admin = findActiveUserOrThrow(adminUserId);
        Organization org = organizationAccessService.findActiveOrganizationOrThrow(orgId);

        if (org.getVerificationStatus() == VerificationStatus.VERIFIED) {
            throw new InvalidStateTransitionException("Organization is already VERIFIED");
        }

        VerificationStatus previous = org.getVerificationStatus();
        org.setVerificationStatus(VerificationStatus.VERIFIED);
        org.setVerifiedByAdmin(admin);
        org.setVerifiedAt(Instant.now());
        org.setRejectionReason(null);
        Organization saved = organizationRepository.save(org);

        auditLogService.record(
                "ORGANIZATION",
                saved.getId(),
                previous.name(),
                VerificationStatus.VERIFIED.name(),
                admin,
                "Organization verified by admin"
        );
        notifyOrganizationManagers(
                saved,
                "ORG_VERIFIED",
                "Organization Verified",
                saved.getName() + " has been verified by MealRelay Admin."
        );
        return OrganizationResponse.from(saved);
    }

    @Transactional
    public OrganizationResponse rejectOrganization(UUID orgId, UUID adminUserId, String reason) {
        User admin = findActiveUserOrThrow(adminUserId);
        Organization org = organizationAccessService.findActiveOrganizationOrThrow(orgId);

        if (org.getVerificationStatus() == VerificationStatus.REJECTED) {
            throw new InvalidStateTransitionException("Organization is already REJECTED");
        }

        VerificationStatus previous = org.getVerificationStatus();
        org.setVerificationStatus(VerificationStatus.REJECTED);
        org.setVerifiedByAdmin(admin);
        org.setVerifiedAt(Instant.now());
        org.setRejectionReason(reason.trim());
        Organization saved = organizationRepository.save(org);

        auditLogService.record(
                "ORGANIZATION",
                saved.getId(),
                previous.name(),
                VerificationStatus.REJECTED.name(),
                admin,
                reason.trim()
        );
        notifyOrganizationManagers(
                saved,
                "ORG_REJECTED",
                "Organization Verification Rejected",
                saved.getName() + " verification was rejected: " + reason.trim()
        );
        return OrganizationResponse.from(saved);
    }

    private void notifyOrganizationManagers(Organization org, String type, String title, String message) {
        organizationMemberRepository.findByOrganizationIdAndDeletedAtIsNull(org.getId())
                .stream()
                .filter(OrganizationMember::isActive)
                .filter(m -> m.getMemberRole() == MemberRole.OWNER || m.getMemberRole() == MemberRole.ADMIN)
                .forEach(m -> notificationService.send(m.getUser(), type, title, message, "ORGANIZATION", org.getId()));
    }

    private void validateSubtypeForType(OrganizationType orgType, ProviderSubtype subtype) {
        if (orgType == OrganizationType.PROVIDER && subtype == null) {
            throw new BusinessRuleException("providerSubtype is required for PROVIDER organizations");
        }
        if (orgType == OrganizationType.NGO && subtype != null) {
            throw new BusinessRuleException("providerSubtype must not be specified for NGO organizations");
        }
    }

    private User findActiveUserOrThrow(UUID userId) {
        return userRepository.findByIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
    }

    private String normalizeOptionalText(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
