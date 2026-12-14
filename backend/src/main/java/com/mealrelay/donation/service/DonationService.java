package com.mealrelay.donation.service;

import com.mealrelay.claim.entity.Claim;
import com.mealrelay.claim.enums.ClaimStatus;
import com.mealrelay.claim.repository.ClaimRepository;
import com.mealrelay.common.dto.PageResponse;
import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.common.exception.AccountNotVerifiedException;
import com.mealrelay.common.exception.BusinessRuleException;
import com.mealrelay.common.exception.ForbiddenActionException;
import com.mealrelay.common.exception.InvalidStateTransitionException;
import com.mealrelay.common.exception.ResourceNotFoundException;
import com.mealrelay.delivery.entity.Delivery;
import com.mealrelay.delivery.enums.DeliveryStatus;
import com.mealrelay.delivery.repository.DeliveryRepository;
import com.mealrelay.donation.dto.CreateDonationRequest;
import com.mealrelay.donation.dto.DonationResponse;
import com.mealrelay.donation.dto.UpdateDonationRequest;
import com.mealrelay.donation.entity.Donation;
import com.mealrelay.donation.enums.ClaimApprovalPolicy;
import com.mealrelay.donation.enums.DietaryType;
import com.mealrelay.donation.enums.DonationStatus;
import com.mealrelay.donation.enums.FoodCategory;
import com.mealrelay.donation.repository.DonationRepository;
import com.mealrelay.donation.repository.DonationSpecification;
import com.mealrelay.notification.service.AuditLogService;
import com.mealrelay.notification.service.NotificationService;
import com.mealrelay.organization.entity.Organization;
import com.mealrelay.organization.entity.OrganizationMember;
import com.mealrelay.organization.enums.OrganizationType;
import com.mealrelay.organization.repository.OrganizationMemberRepository;
import com.mealrelay.organization.service.OrganizationAccessService;
import com.mealrelay.user.entity.User;
import com.mealrelay.user.enums.UserRole;
import com.mealrelay.user.repository.UserRepository;
import com.mealrelay.volunteer.entity.VolunteerAssignment;
import com.mealrelay.volunteer.enums.AssignmentStatus;
import com.mealrelay.volunteer.enums.AvailabilityStatus;
import com.mealrelay.volunteer.repository.VolunteerAssignmentRepository;
import com.mealrelay.volunteer.repository.VolunteerProfileRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Business service managing food surplus donation creation, updates, cancellations, discovery, and expiry.
 */
@Service
@RequiredArgsConstructor
public class DonationService {

    private static final int MAX_COOKED_MEAL_AGE_HOURS = 12;
    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "expiryAt",
            "createdAt",
            "availableQuantity",
            "pickupDeadline"
    );
    private static final List<ClaimStatus> POST_PICKUP_CLAIM_STATUSES = List.of(
            ClaimStatus.PICKED_UP,
            ClaimStatus.DELIVERED,
            ClaimStatus.VERIFIED
    );
    private static final List<DonationStatus> DISCOVERABLE_STATUSES = List.of(
            DonationStatus.AVAILABLE,
            DonationStatus.PARTIALLY_CLAIMED
    );

    private final DonationRepository donationRepository;
    private final OrganizationMemberRepository organizationMemberRepository;
    private final OrganizationAccessService organizationAccessService;
    private final UserRepository userRepository;
    private final ClaimRepository claimRepository;
    private final DeliveryRepository deliveryRepository;
    private final VolunteerAssignmentRepository volunteerAssignmentRepository;
    private final VolunteerProfileRepository volunteerProfileRepository;
    private final AuditLogService auditLogService;
    private final NotificationService notificationService;

    @Transactional
    public DonationResponse createDonation(UUID callerUserId, CreateDonationRequest request) {
        User caller = findActiveUserOrThrow(callerUserId);
        Organization providerOrg = resolveVerifiedProviderOrg(request.organizationId(), callerUserId);

        validateDonationFoodSafetyAndDates(
                request.foodCategory(),
                request.preparedAt(),
                request.expiryAt(),
                request.pickupDeadline(),
                request.foodSafetyAccepted()
        );

        Donation saved = donationRepository.save(Donation.builder()
                .providerOrg(providerOrg)
                .createdByUser(caller)
                .foodName(request.foodName().trim())
                .description(normalizeOptional(request.description()))
                .foodCategory(request.foodCategory())
                .dietaryType(request.dietaryType() != null ? request.dietaryType() : DietaryType.MIXED)
                .totalQuantity(request.totalQuantity())
                .availableQuantity(request.totalQuantity())
                .quantityUnit(request.quantityUnit())
                .preparedAt(request.preparedAt())
                .expiryAt(request.expiryAt())
                .pickupDeadline(request.pickupDeadline())
                .pickupAddress(request.pickupAddress().trim())
                .city(request.city().trim())
                .state(request.state().trim())
                .imageUrl(normalizeOptional(request.imageUrl()))
                .latitude(request.latitude())
                .longitude(request.longitude())
                .storageInstructions(normalizeOptional(request.storageInstructions()))
                .foodSafetyAccepted(true)
                .approvalPolicy(request.approvalPolicy() != null
                        ? request.approvalPolicy()
                        : ClaimApprovalPolicy.AUTO_APPROVE)
                .status(DonationStatus.AVAILABLE)
                .build());

        auditLogService.record(
                "DONATION",
                saved.getId(),
                null,
                DonationStatus.AVAILABLE.name(),
                caller,
                "Donation published for " + providerOrg.getName()
        );
        return DonationResponse.from(saved);
    }

    @Transactional
    public DonationResponse updateDonation(UUID donationId, UUID callerUserId, UpdateDonationRequest request) {
        Donation donation = donationRepository.findByIdForUpdate(donationId)
                .orElseThrow(() -> new ResourceNotFoundException("Donation not found"));

        Organization providerOrg = organizationAccessService.requireVerifiedProvider(
                donation.getProviderOrg().getId(),
                callerUserId
        );

        if (donation.getStatus() == DonationStatus.EXPIRED
                || donation.getStatus() == DonationStatus.CANCELLED
                || donation.getStatus() == DonationStatus.COMPLETED
                || !donation.getExpiryAt().isAfter(Instant.now())) {
            throw new InvalidStateTransitionException("Cannot update a closed or expired donation");
        }

        if (claimRepository.existsByDonationIdAndStatusIn(donationId, POST_PICKUP_CLAIM_STATUSES)) {
            throw new InvalidStateTransitionException("Cannot update donation after a claim has been picked up");
        }

        validateDonationFoodSafetyAndDates(
                request.foodCategory(),
                request.preparedAt(),
                request.expiryAt(),
                request.pickupDeadline(),
                request.foodSafetyAccepted()
        );

        int claimedSoFar = donation.getTotalQuantity() - donation.getAvailableQuantity();
        if (request.totalQuantity() < claimedSoFar) {
            throw new BusinessRuleException(
                    "Total quantity cannot be reduced below already claimed quantity (" + claimedSoFar + ")"
            );
        }

        DonationStatus previousStatus = donation.getStatus();
        int newAvailable = request.totalQuantity() - claimedSoFar;
        DonationStatus nextStatus = newAvailable == 0
                ? DonationStatus.FULLY_CLAIMED
                : (claimedSoFar > 0 ? DonationStatus.PARTIALLY_CLAIMED : DonationStatus.AVAILABLE);

        donation.setFoodName(request.foodName().trim());
        donation.setDescription(normalizeOptional(request.description()));
        donation.setFoodCategory(request.foodCategory());
        donation.setDietaryType(request.dietaryType() != null ? request.dietaryType() : DietaryType.MIXED);
        donation.setTotalQuantity(request.totalQuantity());
        donation.setAvailableQuantity(newAvailable);
        donation.setQuantityUnit(request.quantityUnit());
        donation.setPreparedAt(request.preparedAt());
        donation.setExpiryAt(request.expiryAt());
        donation.setPickupDeadline(request.pickupDeadline());
        donation.setPickupAddress(request.pickupAddress().trim());
        donation.setCity(request.city().trim());
        donation.setState(request.state().trim());
        donation.setImageUrl(normalizeOptional(request.imageUrl()));
        donation.setLatitude(request.latitude());
        donation.setLongitude(request.longitude());
        donation.setStorageInstructions(normalizeOptional(request.storageInstructions()));
        if (request.approvalPolicy() != null) {
            donation.setApprovalPolicy(request.approvalPolicy());
        }
        donation.setStatus(nextStatus);

        Donation saved = donationRepository.save(donation);
        User actor = findActiveUserOrThrow(callerUserId);
        auditLogService.record(
                "DONATION",
                saved.getId(),
                previousStatus.name(),
                nextStatus.name(),
                actor,
                "Donation updated by " + providerOrg.getName()
        );
        return DonationResponse.from(saved);
    }

    @Transactional
    public DonationResponse cancelDonation(
            UUID donationId,
            UUID callerUserId,
            UserRole callerRole,
            String reason
    ) {
        Donation donation = donationRepository.findByIdForUpdate(donationId)
                .orElseThrow(() -> new ResourceNotFoundException("Donation not found"));

        if (callerRole != UserRole.ADMIN) {
            organizationAccessService.requireActiveMember(donation.getProviderOrg().getId(), callerUserId);
        }

        if (donation.getStatus() == DonationStatus.COMPLETED
                || donation.getStatus() == DonationStatus.EXPIRED
                || donation.getStatus() == DonationStatus.CANCELLED) {
            throw new InvalidStateTransitionException(
                    "Donation in status " + donation.getStatus() + " cannot be cancelled"
            );
        }

        if (claimRepository.existsByDonationIdAndStatusIn(donationId, POST_PICKUP_CLAIM_STATUSES)) {
            throw new InvalidStateTransitionException(
                    "Cannot cancel donation after food has already been picked up"
            );
        }

        User actor = findActiveUserOrThrow(callerUserId);
        DonationStatus previousStatus = donation.getStatus();
        donation.setStatus(DonationStatus.CANCELLED);
        Donation saved = donationRepository.save(donation);

        cancelUnpickedClaimsForDonation(saved, actor, reason.trim(), ClaimStatus.CANCELLED);

        auditLogService.record(
                "DONATION",
                saved.getId(),
                previousStatus.name(),
                DonationStatus.CANCELLED.name(),
                actor,
                reason.trim()
        );
        return DonationResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public DonationResponse getDonationById(UUID donationId, UUID callerUserId, UserRole callerRole) {
        Donation donation = donationRepository.findWithDetailsByIdAndDeletedAtIsNull(donationId)
                .orElseThrow(() -> new ResourceNotFoundException("Donation not found"));

        if (callerRole == UserRole.PROVIDER) {
            organizationAccessService.requireActiveMember(donation.getProviderOrg().getId(), callerUserId);
        } else if (callerRole == UserRole.NGO) {
            requireCallerHasVerifiedNgoOrg(callerUserId);
        } else if (callerRole == UserRole.VOLUNTEER) {
            boolean assignedToDonation = volunteerAssignmentRepository
                    .findByVolunteerUserIdOrderByAssignedAtDesc(callerUserId)
                    .stream()
                    .anyMatch(a -> a.getClaim().getDonation().getId().equals(donationId));
            if (!assignedToDonation) {
                throw new ForbiddenActionException("You are not assigned to any claim for this donation");
            }
        }
        return DonationResponse.from(donation);
    }

    @Transactional(readOnly = true)
    public PageResponse<DonationResponse> getMyDonations(
            UUID callerUserId,
            UUID organizationId,
            DonationStatus status,
            int page,
            int size,
            String sortBy,
            String sortDir
    ) {
        List<UUID> providerOrgIds;
        if (organizationId != null) {
            organizationAccessService.requireActiveMember(organizationId, callerUserId);
            providerOrgIds = List.of(organizationId);
        } else {
            providerOrgIds = organizationMemberRepository
                    .findByUserIdAndActiveTrueAndDeletedAtIsNull(callerUserId)
                    .stream()
                    .map(OrganizationMember::getOrganization)
                    .filter(org -> org.getDeletedAt() == null && org.getOrganizationType() == OrganizationType.PROVIDER)
                    .map(Organization::getId)
                    .toList();
            if (providerOrgIds.isEmpty()) {
                return PageResponse.from(Page.empty());
            }
        }

        Pageable pageable = buildPageable(page, size, sortBy, sortDir, "createdAt", Sort.Direction.DESC);
        Page<DonationResponse> result = (status != null
                ? donationRepository.findByProviderOrgIdInAndStatusAndDeletedAtIsNull(providerOrgIds, status, pageable)
                : donationRepository.findByProviderOrgIdInAndDeletedAtIsNull(providerOrgIds, pageable))
                .map(DonationResponse::from);

        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public PageResponse<DonationResponse> searchDonations(
            UUID callerUserId,
            UserRole callerRole,
            String city,
            String state,
            FoodCategory foodCategory,
            DietaryType dietaryType,
            Integer minQuantity,
            String search,
            DonationStatus statusFilter,
            int page,
            int size,
            String sortBy,
            String sortDir
    ) {
        if (callerRole == UserRole.NGO) {
            requireCallerHasVerifiedNgoOrg(callerUserId);
        } else if (callerRole != UserRole.ADMIN) {
            throw new ForbiddenActionException("Only verified NGOs or ADMINs can discover donations");
        }

        List<DonationStatus> statuses;
        Instant activeAfter;
        if (callerRole == UserRole.ADMIN && statusFilter != null) {
            statuses = List.of(statusFilter);
            activeAfter = statusFilter == DonationStatus.EXPIRED ? null : Instant.now();
        } else {
            statuses = statusFilter != null && DISCOVERABLE_STATUSES.contains(statusFilter)
                    ? List.of(statusFilter)
                    : DISCOVERABLE_STATUSES;
            activeAfter = Instant.now();
        }

        Pageable pageable = buildPageable(page, size, sortBy, sortDir, "expiryAt", Sort.Direction.ASC);
        Page<DonationResponse> result = donationRepository.findAll(
                DonationSpecification.filterDonations(
                        statuses,
                        activeAfter,
                        city,
                        state,
                        foodCategory,
                        dietaryType,
                        minQuantity,
                        search
                ),
                pageable
        ).map(DonationResponse::from);

        return PageResponse.from(result);
    }

    @Transactional
    public int expireOverdueDonations() {
        Instant now = Instant.now();
        List<Donation> overdue = donationRepository.findExpiredActiveDonations(
                List.of(DonationStatus.AVAILABLE, DonationStatus.PARTIALLY_CLAIMED, DonationStatus.FULLY_CLAIMED),
                now
        );

        int transitioned = 0;
        for (Donation donation : overdue) {
            // Always expire any unpicked claims/deliveries so expired food cannot be picked up
            cancelUnpickedClaimsForDonation(donation, null, "Donation expired past expiryAt", ClaimStatus.EXPIRED);

            List<Claim> claims = claimRepository.findByDonationId(donation.getId());
            boolean hasActiveTransit = claims.stream()
                    .anyMatch(c -> c.getStatus() == ClaimStatus.PICKED_UP || c.getStatus() == ClaimStatus.DELIVERED);
            if (hasActiveTransit) {
                continue;
            }
            boolean hasVerifiedClaim = claims.stream().anyMatch(c -> c.getStatus() == ClaimStatus.VERIFIED);

            DonationStatus previous = donation.getStatus();
            DonationStatus terminalStatus = hasVerifiedClaim ? DonationStatus.COMPLETED : DonationStatus.EXPIRED;
            donation.setStatus(terminalStatus);
            donationRepository.save(donation);
            auditLogService.record(
                    "DONATION",
                    donation.getId(),
                    previous.name(),
                    terminalStatus.name(),
                    null,
                    hasVerifiedClaim
                            ? "Unclaimed remainder expired after partial verification"
                            : "Auto-expired by scheduler"
            );
            transitioned++;
        }
        return transitioned;
    }

    private void cancelUnpickedClaimsForDonation(
            Donation donation,
            User actor,
            String reason,
            ClaimStatus terminalClaimStatus
    ) {
        List<Claim> claims = claimRepository.findByDonationId(donation.getId());
        Instant now = Instant.now();

        for (Claim claim : claims) {
            if (claim.getStatus() != ClaimStatus.PENDING_APPROVAL
                    && claim.getStatus() != ClaimStatus.CLAIMED
                    && claim.getStatus() != ClaimStatus.VOLUNTEER_ASSIGNED) {
                continue;
            }
            ClaimStatus prevClaimStatus = claim.getStatus();
            claim.setStatus(terminalClaimStatus);
            claim.setCancelledAt(now);
            claim.setCancellationReason(reason);
            claimRepository.save(claim);

            deliveryRepository.findByClaimId(claim.getId()).ifPresent(delivery -> {
                if (delivery.getStatus() == DeliveryStatus.PENDING_ASSIGNMENT
                        || delivery.getStatus() == DeliveryStatus.ASSIGNED) {
                    delivery.setStatus(DeliveryStatus.CANCELLED);
                    delivery.setFailureReason(reason);
                    delivery.setPickupOtpHash(null);
                    delivery.setPickupOtpExpiresAt(null);
                    delivery.setDeliveryOtpHash(null);
                    delivery.setDeliveryOtpExpiresAt(null);
                    deliveryRepository.save(delivery);
                }
            });

            volunteerAssignmentRepository
                    .findByClaimIdAndStatusIn(claim.getId(), List.of(AssignmentStatus.ASSIGNED, AssignmentStatus.ACCEPTED))
                    .ifPresent(assignment -> {
                        assignment.setStatus(AssignmentStatus.CANCELLED);
                        assignment.setReleasedAt(now);
                        assignment.setReleaseReason(reason);
                        volunteerAssignmentRepository.save(assignment);

                        User volunteer = assignment.getVolunteerUser();
                        volunteerProfileRepository.findByUserIdAndDeletedAtIsNull(volunteer.getId())
                                .ifPresent(vp -> {
                                    if (vp.getAvailabilityStatus() == AvailabilityStatus.BUSY) {
                                        vp.setAvailabilityStatus(AvailabilityStatus.AVAILABLE);
                                        volunteerProfileRepository.save(vp);
                                    }
                                });
                        notificationService.send(
                                volunteer,
                                "DELIVERY_CANCELLED",
                                "Delivery Cancelled",
                                "Pickup for " + donation.getFoodName() + " was cancelled: " + reason,
                                "CLAIM",
                                claim.getId()
                        );
                    });

            notificationService.send(
                    claim.getClaimedByUser(),
                    "CLAIM_CANCELLED",
                    "Claim Closed",
                    "Your claim for " + donation.getFoodName() + " was closed: " + reason,
                    "CLAIM",
                    claim.getId()
            );
            auditLogService.record(
                    "CLAIM",
                    claim.getId(),
                    prevClaimStatus.name(),
                    terminalClaimStatus.name(),
                    actor,
                    reason
            );
        }
    }

    private Organization resolveVerifiedProviderOrg(UUID requestedOrgId, UUID callerUserId) {
        if (requestedOrgId != null) {
            return organizationAccessService.requireVerifiedProvider(requestedOrgId, callerUserId);
        }
        List<OrganizationMember> providerMemberships = organizationMemberRepository
                .findByUserIdAndActiveTrueAndDeletedAtIsNull(callerUserId)
                .stream()
                .filter(m -> m.getOrganization().getDeletedAt() == null
                        && m.getOrganization().getOrganizationType() == OrganizationType.PROVIDER)
                .toList();

        if (providerMemberships.isEmpty()) {
            throw new ForbiddenActionException("No active PROVIDER organization membership found");
        }
        if (providerMemberships.size() > 1) {
            throw new BusinessRuleException(
                    "organizationId is required when you belong to multiple PROVIDER organizations"
            );
        }
        return organizationAccessService.requireVerifiedProvider(
                providerMemberships.get(0).getOrganization().getId(),
                callerUserId
        );
    }

    private void requireCallerHasVerifiedNgoOrg(UUID callerUserId) {
        List<OrganizationMember> ngoMemberships = organizationMemberRepository
                .findByUserIdAndActiveTrueAndDeletedAtIsNull(callerUserId)
                .stream()
                .filter(m -> m.getOrganization().getDeletedAt() == null
                        && m.getOrganization().getOrganizationType() == OrganizationType.NGO)
                .toList();

        if (ngoMemberships.isEmpty()) {
            throw new ForbiddenActionException("No active NGO organization membership found");
        }
        boolean hasVerifiedNgo = ngoMemberships.stream()
                .anyMatch(m -> m.getOrganization().getVerificationStatus() == VerificationStatus.VERIFIED);
        if (!hasVerifiedNgo) {
            throw new AccountNotVerifiedException(
                    "Your NGO organization must be VERIFIED by Admin before discovering donations"
            );
        }
    }

    private void validateDonationFoodSafetyAndDates(
            FoodCategory foodCategory,
            Instant preparedAt,
            Instant expiryAt,
            Instant pickupDeadline,
            Boolean foodSafetyAccepted
    ) {
        if (!Boolean.TRUE.equals(foodSafetyAccepted)) {
            throw new BusinessRuleException("Food safety declaration and platform acceptance terms must be accepted");
        }

        Instant now = Instant.now();
        if (expiryAt == null || !expiryAt.isAfter(now)) {
            throw new BusinessRuleException("Expiry timestamp must be in the future");
        }
        if (pickupDeadline == null || !pickupDeadline.isAfter(now)) {
            throw new BusinessRuleException("Pickup deadline must be in the future");
        }
        if (pickupDeadline.isAfter(expiryAt)) {
            throw new BusinessRuleException("Pickup deadline cannot be later than expiry timestamp");
        }

        if (foodCategory == FoodCategory.COOKED_MEAL) {
            if (preparedAt == null) {
                throw new BusinessRuleException("Prepared time is required for COOKED_MEAL donations");
            }
            if (preparedAt.isBefore(now.minus(MAX_COOKED_MEAL_AGE_HOURS, ChronoUnit.HOURS))) {
                throw new BusinessRuleException(
                        "Cooked meals prepared more than " + MAX_COOKED_MEAL_AGE_HOURS
                                + " hours ago cannot be listed for food safety reasons"
                );
            }
        }

        if (preparedAt != null) {
            if (preparedAt.isAfter(now)) {
                throw new BusinessRuleException("Prepared time cannot be in the future");
            }
            if (!preparedAt.isBefore(expiryAt)) {
                throw new BusinessRuleException("Expiry timestamp must be after prepared time");
            }
        }
    }

    private Pageable buildPageable(
            int page,
            int size,
            String sortBy,
            String sortDir,
            String defaultSortField,
            Sort.Direction defaultDirection
    ) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);

        String field = (sortBy == null || sortBy.isBlank()) ? defaultSortField : sortBy.trim();
        if (!ALLOWED_SORT_FIELDS.contains(field)) {
            throw new BusinessRuleException("Unsupported sort field: " + field);
        }

        Sort.Direction direction = defaultDirection;
        if (sortDir != null && !sortDir.isBlank()) {
            direction = "desc".equalsIgnoreCase(sortDir.trim()) ? Sort.Direction.DESC : Sort.Direction.ASC;
        }
        return PageRequest.of(safePage, safeSize, Sort.by(direction, field));
    }

    private User findActiveUserOrThrow(UUID userId) {
        return userRepository.findByIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
    }

    private String normalizeOptional(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
