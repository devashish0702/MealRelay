package com.mealrelay.admin.service;

import com.mealrelay.admin.dto.AdminUserResponse;
import com.mealrelay.admin.dto.AuditLogResponse;
import com.mealrelay.admin.dto.PlatformStatsResponse;
import com.mealrelay.admin.dto.UpdateUserStatusRequest;
import com.mealrelay.auth.service.RefreshTokenService;
import com.mealrelay.claim.dto.ClaimResponse;
import com.mealrelay.claim.enums.ClaimStatus;
import com.mealrelay.claim.repository.ClaimRepository;
import com.mealrelay.common.dto.PageResponse;
import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.common.exception.BusinessRuleException;
import com.mealrelay.common.exception.ResourceNotFoundException;
import com.mealrelay.delivery.entity.Delivery;
import com.mealrelay.delivery.enums.DeliveryStatus;
import com.mealrelay.delivery.repository.DeliveryRepository;
import com.mealrelay.donation.dto.DonationResponse;
import com.mealrelay.donation.enums.DonationStatus;
import com.mealrelay.donation.enums.FoodCategory;
import com.mealrelay.donation.repository.DonationRepository;
import com.mealrelay.donation.repository.DonationSpecification;
import com.mealrelay.notification.repository.WorkflowAuditLogRepository;
import com.mealrelay.notification.service.AuditLogService;
import com.mealrelay.notification.service.NotificationService;
import com.mealrelay.organization.dto.OrganizationResponse;
import com.mealrelay.organization.enums.OrganizationType;
import com.mealrelay.organization.repository.OrganizationRepository;
import com.mealrelay.user.entity.User;
import com.mealrelay.user.enums.AccountStatus;
import com.mealrelay.user.enums.UserRole;
import com.mealrelay.user.repository.UserRepository;
import com.mealrelay.user.repository.UserSpecification;
import com.mealrelay.volunteer.enums.AvailabilityStatus;
import com.mealrelay.volunteer.repository.VolunteerProfileRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Administrative read, governance, audit-log, and analytics service restricted to {@code ROLE_ADMIN}.
 */
@Service
@RequiredArgsConstructor
public class AdminGovernanceService {

    private static final int MAX_PAGE_SIZE = 100;

    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final VolunteerProfileRepository volunteerProfileRepository;
    private final DonationRepository donationRepository;
    private final ClaimRepository claimRepository;
    private final DeliveryRepository deliveryRepository;
    private final WorkflowAuditLogRepository workflowAuditLogRepository;
    private final AuditLogService auditLogService;
    private final NotificationService notificationService;
    private final RefreshTokenService refreshTokenService;

    @Transactional(readOnly = true)
    public PageResponse<AdminUserResponse> getUsers(
            UserRole role,
            AccountStatus accountStatus,
            String search,
            int page,
            int size
    ) {
        Pageable pageable = boundedPageable(page, size, Sort.by("createdAt").descending());
        Page<AdminUserResponse> result = userRepository
                .findAll(UserSpecification.filterUsers(role, accountStatus, search), pageable)
                .map(AdminUserResponse::from);
        return PageResponse.from(result);
    }

    @Transactional
    public AdminUserResponse updateUserStatus(
            UUID targetUserId,
            UUID adminUserId,
            UpdateUserStatusRequest request
    ) {
        if (targetUserId.equals(adminUserId)) {
            throw new BusinessRuleException("Administrators cannot modify their own account status");
        }
        User admin = userRepository.findByIdAndDeletedAtIsNull(adminUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found"));
        User targetUser = userRepository.findByIdAndDeletedAtIsNull(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (targetUser.getRole() == UserRole.ADMIN && request.accountStatus() == AccountStatus.SUSPENDED) {
            throw new BusinessRuleException("Cannot suspend another ADMIN account");
        }

        AccountStatus previous = targetUser.getAccountStatus();
        if (previous == request.accountStatus()) {
            throw new BusinessRuleException("User account is already in status " + previous);
        }

        targetUser.setAccountStatus(request.accountStatus());
        User saved = userRepository.save(targetUser);
        if (request.accountStatus() == AccountStatus.SUSPENDED) {
            refreshTokenService.revokeAllForUser(saved.getId());
        }

        auditLogService.record(
                "USER",
                saved.getId(),
                previous.name(),
                request.accountStatus().name(),
                admin,
                request.reason().trim()
        );
        notificationService.send(
                saved,
                "ACCOUNT_STATUS_CHANGED",
                "Account Status Updated",
                "Your MealRelay account status is now " + request.accountStatus() + ": " + request.reason().trim(),
                "USER",
                saved.getId()
        );

        return AdminUserResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<OrganizationResponse> getOrganizations(
            OrganizationType organizationType,
            VerificationStatus verificationStatus,
            String city,
            int page,
            int size
    ) {
        Pageable pageable = boundedPageable(page, size, Sort.by("createdAt").descending());
        String cityFilter = (city == null || city.isBlank()) ? null : city.trim();
        Page<OrganizationResponse> result = organizationRepository
                .findForAdmin(organizationType, verificationStatus, cityFilter, pageable)
                .map(OrganizationResponse::from);
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public PageResponse<DonationResponse> getDonations(
            DonationStatus status,
            String city,
            FoodCategory foodCategory,
            String search,
            int page,
            int size
    ) {
        Pageable pageable = boundedPageable(page, size, Sort.by("createdAt").descending());
        List<DonationStatus> statuses = status != null ? List.of(status) : null;
        Page<DonationResponse> result = donationRepository
                .findAll(
                        DonationSpecification.filterDonations(
                                statuses, null, city, null, foodCategory, null, null, search),
                        pageable
                )
                .map(DonationResponse::from);
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public PageResponse<ClaimResponse> getClaims(
            ClaimStatus status,
            UUID donationId,
            int page,
            int size
    ) {
        Pageable pageable = boundedPageable(page, size, Sort.by("createdAt").descending());
        Page<ClaimResponse> result = claimRepository
                .findForAdmin(status, donationId, pageable)
                .map(c -> {
                    Delivery delivery = deliveryRepository.findByClaimId(c.getId()).orElse(null);
                    return ClaimResponse.from(c, delivery, true, true);
                });
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> getAuditLogs(
            String entityType,
            UUID entityId,
            int page,
            int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        String typeFilter = (entityType == null || entityType.isBlank()) ? null : entityType.trim();
        Page<AuditLogResponse> result = workflowAuditLogRepository
                .searchForAdmin(typeFilter, entityId, pageable)
                .map(AuditLogResponse::from);
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public PlatformStatsResponse getPlatformStats() {
        long totalUsers = userRepository.countByDeletedAtIsNull();
        long activeUsers = userRepository.countByAccountStatusAndDeletedAtIsNull(AccountStatus.ACTIVE);
        long suspendedUsers = userRepository.countByAccountStatusAndDeletedAtIsNull(AccountStatus.SUSPENDED);
        long providerUsers = userRepository.countByRoleAndDeletedAtIsNull(UserRole.PROVIDER);
        long ngoUsers = userRepository.countByRoleAndDeletedAtIsNull(UserRole.NGO);
        long volunteerUsers = userRepository.countByRoleAndDeletedAtIsNull(UserRole.VOLUNTEER);

        long totalOrgs = organizationRepository.countByDeletedAtIsNull();
        long pendingOrgs = organizationRepository.countByVerificationStatusAndDeletedAtIsNull(VerificationStatus.PENDING);
        long verifiedOrgs = organizationRepository.countByVerificationStatusAndDeletedAtIsNull(VerificationStatus.VERIFIED);
        long rejectedOrgs = organizationRepository.countByVerificationStatusAndDeletedAtIsNull(VerificationStatus.REJECTED);

        long verifiedVolunteers = volunteerProfileRepository
                .countByVerificationStatusAndDeletedAtIsNull(VerificationStatus.VERIFIED);
        long availableVolunteers = volunteerProfileRepository
                .countByVerificationStatusAndAvailabilityStatusAndDeletedAtIsNull(
                        VerificationStatus.VERIFIED, AvailabilityStatus.AVAILABLE);

        long totalDonations = donationRepository.countByDeletedAtIsNull();
        long activeDonations = donationRepository.countByStatusInAndDeletedAtIsNull(
                List.of(DonationStatus.AVAILABLE, DonationStatus.PARTIALLY_CLAIMED, DonationStatus.FULLY_CLAIMED));
        long completedDonations = donationRepository.countByStatusAndDeletedAtIsNull(DonationStatus.COMPLETED);
        long expiredDonations = donationRepository.countByStatusAndDeletedAtIsNull(DonationStatus.EXPIRED);
        long cancelledDonations = donationRepository.countByStatusAndDeletedAtIsNull(DonationStatus.CANCELLED);
        long totalUnitsDonated = donationRepository.sumTotalQuantity();

        long totalClaims = claimRepository.count();
        long verifiedClaims = claimRepository.countByStatus(ClaimStatus.VERIFIED);
        long totalUnitsRescued = claimRepository.sumClaimedQuantityByStatus(ClaimStatus.VERIFIED);

        long totalDeliveries = deliveryRepository.count();
        long verifiedDeliveries = deliveryRepository.countByStatus(DeliveryStatus.VERIFIED);
        long failedDeliveries = deliveryRepository.countByStatus(DeliveryStatus.FAILED);

        double completionRatePercent = toPercent(completedDonations, totalDonations);
        double expiryRatePercent = toPercent(expiredDonations, totalDonations);

        return new PlatformStatsResponse(
                totalUsers,
                activeUsers,
                suspendedUsers,
                providerUsers,
                ngoUsers,
                volunteerUsers,
                totalOrgs,
                pendingOrgs,
                verifiedOrgs,
                rejectedOrgs,
                verifiedVolunteers,
                availableVolunteers,
                totalDonations,
                activeDonations,
                completedDonations,
                expiredDonations,
                cancelledDonations,
                totalUnitsDonated,
                totalUnitsRescued,
                completionRatePercent,
                expiryRatePercent,
                totalClaims,
                verifiedClaims,
                totalDeliveries,
                verifiedDeliveries,
                failedDeliveries
        );
    }

    private Pageable boundedPageable(int page, int size, Sort sort) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE), sort);
    }

    private double toPercent(long numerator, long denominator) {
        if (denominator <= 0) {
            return 0.0;
        }
        return Math.round((numerator * 10000.0) / denominator) / 100.0;
    }
}
