package com.mealrelay.claim.service;

import com.mealrelay.claim.dto.ClaimResponse;
import com.mealrelay.claim.dto.CreateClaimRequest;
import com.mealrelay.claim.entity.Claim;
import com.mealrelay.claim.enums.ClaimStatus;
import com.mealrelay.claim.repository.ClaimRepository;
import com.mealrelay.common.dto.PageResponse;
import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.common.exception.AccountNotVerifiedException;
import com.mealrelay.common.exception.BusinessRuleException;
import com.mealrelay.common.exception.DuplicateResourceException;
import com.mealrelay.common.exception.ForbiddenActionException;
import com.mealrelay.common.exception.InsufficientQuantityException;
import com.mealrelay.common.exception.InvalidStateTransitionException;
import com.mealrelay.common.exception.ResourceNotFoundException;
import com.mealrelay.delivery.entity.Delivery;
import com.mealrelay.delivery.enums.DeliveryStatus;
import com.mealrelay.delivery.repository.DeliveryRepository;
import com.mealrelay.donation.entity.Donation;
import com.mealrelay.donation.enums.ClaimApprovalPolicy;
import com.mealrelay.donation.enums.DonationStatus;
import com.mealrelay.donation.repository.DonationRepository;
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
import com.mealrelay.volunteer.enums.AssignmentStatus;
import com.mealrelay.volunteer.enums.AvailabilityStatus;
import com.mealrelay.volunteer.repository.VolunteerAssignmentRepository;
import com.mealrelay.volunteer.repository.VolunteerProfileRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Concurrency-safe business service managing NGO food claims, provider approvals, and cancellations.
 */
@Service
@RequiredArgsConstructor
public class ClaimService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final List<ClaimStatus> ACTIVE_CLAIM_STATUSES = List.of(
            ClaimStatus.PENDING_APPROVAL,
            ClaimStatus.CLAIMED,
            ClaimStatus.VOLUNTEER_ASSIGNED,
            ClaimStatus.PICKED_UP,
            ClaimStatus.DELIVERED
    );

    private final ClaimRepository claimRepository;
    private final DonationRepository donationRepository;
    private final DeliveryRepository deliveryRepository;
    private final VolunteerAssignmentRepository volunteerAssignmentRepository;
    private final VolunteerProfileRepository volunteerProfileRepository;
    private final OrganizationMemberRepository organizationMemberRepository;
    private final OrganizationAccessService organizationAccessService;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final NotificationService notificationService;

    @Transactional
    public ClaimResponse createClaim(UUID donationId, UUID callerUserId, CreateClaimRequest request) {
        User caller = findActiveUserOrThrow(callerUserId);
        Organization ngoOrg = resolveVerifiedNgoOrg(request.organizationId(), callerUserId);

        // Acquire row-level PESSIMISTIC_WRITE lock to prevent concurrent over-claiming
        Donation donation = donationRepository.findByIdForUpdate(donationId)
                .orElseThrow(() -> new ResourceNotFoundException("Donation not found"));

        validateDonationClaimable(donation, request.claimedQuantity());

        if (claimRepository.existsByDonationIdAndNgoOrgIdAndStatusIn(
                donationId,
                ngoOrg.getId(),
                ACTIVE_CLAIM_STATUSES
        )) {
            throw new DuplicateResourceException("An active claim already exists for this donation and NGO");
        }

        int remaining = donation.getAvailableQuantity() - request.claimedQuantity();
        DonationStatus previousDonationStatus = donation.getStatus();
        DonationStatus nextDonationStatus = remaining == 0
                ? DonationStatus.FULLY_CLAIMED
                : DonationStatus.PARTIALLY_CLAIMED;

        donation.setAvailableQuantity(remaining);
        donation.setStatus(nextDonationStatus);
        donationRepository.save(donation);

        boolean autoApprove = donation.getApprovalPolicy() == ClaimApprovalPolicy.AUTO_APPROVE;
        ClaimStatus initialClaimStatus = autoApprove ? ClaimStatus.CLAIMED : ClaimStatus.PENDING_APPROVAL;

        Claim savedClaim = claimRepository.save(Claim.builder()
                .donation(donation)
                .ngoOrg(ngoOrg)
                .claimedByUser(caller)
                .claimedQuantity(request.claimedQuantity())
                .status(initialClaimStatus)
                .notes(normalizeOptional(request.notes()))
                .claimedAt(Instant.now())
                .build());

        Delivery savedDelivery = null;
        if (autoApprove) {
            savedDelivery = deliveryRepository.save(Delivery.builder()
                    .claim(savedClaim)
                    .status(DeliveryStatus.PENDING_ASSIGNMENT)
                    .build());
        }

        auditLogService.record(
                "CLAIM",
                savedClaim.getId(),
                null,
                initialClaimStatus.name(),
                caller,
                ngoOrg.getName() + " claimed " + request.claimedQuantity() + " " + donation.getQuantityUnit()
        );
        if (previousDonationStatus != nextDonationStatus) {
            auditLogService.record(
                    "DONATION",
                    donation.getId(),
                    previousDonationStatus.name(),
                    nextDonationStatus.name(),
                    caller,
                    "Remaining quantity updated to " + remaining
            );
        }

        String notifMessage = autoApprove
                ? ngoOrg.getName() + " claimed " + request.claimedQuantity() + " " + donation.getQuantityUnit() + " of " + donation.getFoodName()
                : ngoOrg.getName() + " requested approval to claim " + request.claimedQuantity() + " " + donation.getQuantityUnit() + " of " + donation.getFoodName();
        notificationService.send(
                donation.getCreatedByUser(),
                "CLAIM_CREATED",
                autoApprove ? "New Claim Received" : "Claim Awaiting Approval",
                notifMessage,
                "CLAIM",
                savedClaim.getId()
        );

        return ClaimResponse.from(savedClaim, savedDelivery, false, true);
    }

    @Transactional
    public ClaimResponse approveClaim(UUID claimId, UUID callerUserId) {
        Claim claim = claimRepository.findByIdForUpdate(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found"));
        Donation donation = claim.getDonation();

        organizationAccessService.requireVerifiedProvider(donation.getProviderOrg().getId(), callerUserId);

        if (claim.getStatus() != ClaimStatus.PENDING_APPROVAL) {
            throw new InvalidStateTransitionException(
                    "Only claims in PENDING_APPROVAL status can be approved (current: " + claim.getStatus() + ")"
            );
        }
        if (donation.getStatus() == DonationStatus.CANCELLED
                || donation.getStatus() == DonationStatus.EXPIRED
                || !donation.getExpiryAt().isAfter(Instant.now())) {
            throw new InvalidStateTransitionException("Cannot approve claim on an expired or cancelled donation");
        }

        claim.setStatus(ClaimStatus.CLAIMED);
        Claim savedClaim = claimRepository.save(claim);

        Delivery delivery = deliveryRepository.findByClaimId(savedClaim.getId())
                .orElseGet(() -> deliveryRepository.save(Delivery.builder()
                        .claim(savedClaim)
                        .status(DeliveryStatus.PENDING_ASSIGNMENT)
                        .build()));

        User actor = findActiveUserOrThrow(callerUserId);
        auditLogService.record(
                "CLAIM",
                savedClaim.getId(),
                ClaimStatus.PENDING_APPROVAL.name(),
                ClaimStatus.CLAIMED.name(),
                actor,
                "Claim approved by provider"
        );
        notificationService.send(
                savedClaim.getClaimedByUser(),
                "CLAIM_APPROVED",
                "Claim Approved",
                "Your claim for " + donation.getFoodName() + " was approved by " + donation.getProviderOrg().getName(),
                "CLAIM",
                savedClaim.getId()
        );

        return ClaimResponse.from(savedClaim, delivery, true, false);
    }

    @Transactional
    public ClaimResponse rejectClaim(UUID claimId, UUID callerUserId, String reason) {
        Claim claim = claimRepository.findByIdForUpdate(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found"));
        Donation donation = donationRepository.findByIdForUpdate(claim.getDonation().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Donation not found"));

        organizationAccessService.requireActiveMember(donation.getProviderOrg().getId(), callerUserId);

        if (claim.getStatus() != ClaimStatus.PENDING_APPROVAL) {
            throw new InvalidStateTransitionException(
                    "Only claims in PENDING_APPROVAL status can be rejected (current: " + claim.getStatus() + ")"
            );
        }

        User actor = findActiveUserOrThrow(callerUserId);
        claim.setStatus(ClaimStatus.REJECTED);
        claim.setCancelledAt(Instant.now());
        claim.setCancellationReason(reason.trim());
        Claim savedClaim = claimRepository.save(claim);

        restoreDonationQuantityIfEligible(donation, savedClaim.getClaimedQuantity(), actor, "Claim rejected by provider");

        auditLogService.record(
                "CLAIM",
                savedClaim.getId(),
                ClaimStatus.PENDING_APPROVAL.name(),
                ClaimStatus.REJECTED.name(),
                actor,
                reason.trim()
        );
        notificationService.send(
                savedClaim.getClaimedByUser(),
                "CLAIM_REJECTED",
                "Claim Rejected",
                "Your claim for " + donation.getFoodName() + " was rejected: " + reason.trim(),
                "CLAIM",
                savedClaim.getId()
        );

        return ClaimResponse.from(savedClaim, null, true, false);
    }

    @Transactional
    public ClaimResponse cancelClaim(UUID claimId, UUID callerUserId, UserRole callerRole, String reason) {
        Claim claim = claimRepository.findByIdForUpdate(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found"));
        Donation donation = donationRepository.findByIdForUpdate(claim.getDonation().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Donation not found"));

        if (callerRole != UserRole.ADMIN) {
            organizationAccessService.requireActiveMember(claim.getNgoOrg().getId(), callerUserId);
        }

        if (claim.getStatus() != ClaimStatus.PENDING_APPROVAL
                && claim.getStatus() != ClaimStatus.CLAIMED
                && claim.getStatus() != ClaimStatus.VOLUNTEER_ASSIGNED) {
            throw new InvalidStateTransitionException(
                    "Claim in status " + claim.getStatus() + " cannot be cancelled"
            );
        }

        User actor = findActiveUserOrThrow(callerUserId);
        ClaimStatus previousStatus = claim.getStatus();
        Instant now = Instant.now();

        claim.setStatus(ClaimStatus.CANCELLED);
        claim.setCancelledAt(now);
        claim.setCancellationReason(reason.trim());
        Claim savedClaim = claimRepository.save(claim);

        Delivery delivery = deliveryRepository.findByClaimId(savedClaim.getId()).orElse(null);
        if (delivery != null && (delivery.getStatus() == DeliveryStatus.PENDING_ASSIGNMENT
                || delivery.getStatus() == DeliveryStatus.ASSIGNED)) {
            delivery.setStatus(DeliveryStatus.CANCELLED);
            delivery.setFailureReason(reason.trim());
            delivery.setPickupOtpHash(null);
            delivery.setPickupOtpExpiresAt(null);
            delivery.setDeliveryOtpHash(null);
            delivery.setDeliveryOtpExpiresAt(null);
            delivery = deliveryRepository.save(delivery);
        }

        volunteerAssignmentRepository
                .findByClaimIdAndStatusIn(savedClaim.getId(), List.of(AssignmentStatus.ASSIGNED, AssignmentStatus.ACCEPTED))
                .ifPresent(assignment -> {
                    assignment.setStatus(AssignmentStatus.CANCELLED);
                    assignment.setReleasedAt(now);
                    assignment.setReleaseReason(reason.trim());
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
                            "Claim for " + donation.getFoodName() + " was cancelled by NGO: " + reason.trim(),
                            "CLAIM",
                            savedClaim.getId()
                    );
                });

        restoreDonationQuantityIfEligible(donation, savedClaim.getClaimedQuantity(), actor, "Claim cancelled by NGO");

        auditLogService.record(
                "CLAIM",
                savedClaim.getId(),
                previousStatus.name(),
                ClaimStatus.CANCELLED.name(),
                actor,
                reason.trim()
        );
        notificationService.send(
                donation.getCreatedByUser(),
                "CLAIM_CANCELLED",
                "NGO Cancelled Claim",
                claim.getNgoOrg().getName() + " cancelled their claim for " + donation.getFoodName(),
                "CLAIM",
                savedClaim.getId()
        );

        return ClaimResponse.from(savedClaim, delivery, false, true);
    }

    @Transactional(readOnly = true)
    public PageResponse<ClaimResponse> getMyClaims(
            UUID callerUserId,
            UUID organizationId,
            ClaimStatus status,
            int page,
            int size
    ) {
        List<UUID> ngoOrgIds;
        if (organizationId != null) {
            organizationAccessService.requireActiveMember(organizationId, callerUserId);
            ngoOrgIds = List.of(organizationId);
        } else {
            ngoOrgIds = organizationMemberRepository
                    .findByUserIdAndActiveTrueAndDeletedAtIsNull(callerUserId)
                    .stream()
                    .map(OrganizationMember::getOrganization)
                    .filter(org -> org.getDeletedAt() == null && org.getOrganizationType() == OrganizationType.NGO)
                    .map(Organization::getId)
                    .toList();
            if (ngoOrgIds.isEmpty()) {
                return PageResponse.from(Page.empty());
            }
        }

        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        Page<Claim> claimsPage = status != null
                ? claimRepository.findByNgoOrgIdInAndStatusOrderByCreatedAtDesc(ngoOrgIds, status, pageable)
                : claimRepository.findByNgoOrgIdInOrderByCreatedAtDesc(ngoOrgIds, pageable);

        return PageResponse.from(claimsPage.map(c -> {
            Delivery delivery = deliveryRepository.findByClaimId(c.getId()).orElse(null);
            return ClaimResponse.from(c, delivery, false, true);
        }));
    }

    @Transactional(readOnly = true)
    public PageResponse<ClaimResponse> getClaimsForDonation(
            UUID donationId,
            UUID callerUserId,
            UserRole callerRole,
            int page,
            int size
    ) {
        Donation donation = donationRepository.findWithDetailsByIdAndDeletedAtIsNull(donationId)
                .orElseThrow(() -> new ResourceNotFoundException("Donation not found"));

        boolean isAdmin = callerRole == UserRole.ADMIN;
        if (!isAdmin) {
            organizationAccessService.requireActiveMember(donation.getProviderOrg().getId(), callerUserId);
        }

        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        Page<Claim> claimsPage = claimRepository.findByDonationIdOrderByCreatedAtDesc(donationId, pageable);

        return PageResponse.from(claimsPage.map(c -> {
            Delivery delivery = deliveryRepository.findByClaimId(c.getId()).orElse(null);
            return ClaimResponse.from(c, delivery, true, isAdmin);
        }));
    }

    @Transactional(readOnly = true)
    public ClaimResponse getClaimById(UUID claimId, UUID callerUserId, UserRole callerRole) {
        Claim claim = claimRepository.findWithDetailsById(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found"));
        Delivery delivery = deliveryRepository.findByClaimId(claimId).orElse(null);

        if (callerRole == UserRole.ADMIN) {
            return ClaimResponse.from(claim, delivery, true, true);
        }

        boolean isNgoMember = organizationMemberRepository
                .findByOrganizationIdAndUserIdAndActiveTrueAndDeletedAtIsNull(claim.getNgoOrg().getId(), callerUserId)
                .isPresent();
        if (isNgoMember) {
            return ClaimResponse.from(claim, delivery, false, true);
        }

        boolean isProviderMember = organizationMemberRepository
                .findByOrganizationIdAndUserIdAndActiveTrueAndDeletedAtIsNull(
                        claim.getDonation().getProviderOrg().getId(), callerUserId)
                .isPresent();
        if (isProviderMember) {
            return ClaimResponse.from(claim, delivery, true, false);
        }

        if (delivery != null && delivery.getVolunteerUser() != null
                && delivery.getVolunteerUser().getId().equals(callerUserId)) {
            return ClaimResponse.from(claim, delivery, false, false);
        }

        throw new ForbiddenActionException("You do not have permission to view this claim");
    }

    private void validateDonationClaimable(Donation donation, int requestedQuantity) {
        if (donation.getStatus() == DonationStatus.CANCELLED
                || donation.getStatus() == DonationStatus.EXPIRED
                || donation.getStatus() == DonationStatus.COMPLETED) {
            throw new InvalidStateTransitionException(
                    "Donation in status " + donation.getStatus() + " cannot be claimed"
            );
        }

        Instant now = Instant.now();
        if (!donation.getExpiryAt().isAfter(now) || !donation.getPickupDeadline().isAfter(now)) {
            throw new InvalidStateTransitionException("Donation has expired or passed its pickup deadline");
        }

        if (donation.getAvailableQuantity() <= 0 || donation.getStatus() == DonationStatus.FULLY_CLAIMED) {
            throw new InsufficientQuantityException("Donation quantity is no longer available");
        }

        if (requestedQuantity > donation.getAvailableQuantity()) {
            throw new InsufficientQuantityException(
                    "Requested quantity (" + requestedQuantity + ") exceeds available quantity ("
                            + donation.getAvailableQuantity() + ")"
            );
        }
    }

    private void restoreDonationQuantityIfEligible(
            Donation donation,
            int quantityToRestore,
            User actor,
            String remarks
    ) {
        if (donation.getStatus() == DonationStatus.CANCELLED
                || donation.getStatus() == DonationStatus.EXPIRED
                || donation.getStatus() == DonationStatus.COMPLETED
                || !donation.getExpiryAt().isAfter(Instant.now())) {
            return;
        }

        int restored = Math.min(donation.getAvailableQuantity() + quantityToRestore, donation.getTotalQuantity());
        DonationStatus prevStatus = donation.getStatus();
        DonationStatus nextStatus = restored >= donation.getTotalQuantity()
                ? DonationStatus.AVAILABLE
                : DonationStatus.PARTIALLY_CLAIMED;

        donation.setAvailableQuantity(restored);
        donation.setStatus(nextStatus);
        donationRepository.save(donation);

        if (prevStatus != nextStatus) {
            auditLogService.record(
                    "DONATION",
                    donation.getId(),
                    prevStatus.name(),
                    nextStatus.name(),
                    actor,
                    remarks + "; restored availableQuantity=" + restored
            );
        }
    }

    private Organization resolveVerifiedNgoOrg(UUID requestedOrgId, UUID callerUserId) {
        if (requestedOrgId != null) {
            return organizationAccessService.requireVerifiedNgo(requestedOrgId, callerUserId);
        }
        List<OrganizationMember> ngoMemberships = organizationMemberRepository
                .findByUserIdAndActiveTrueAndDeletedAtIsNull(callerUserId)
                .stream()
                .filter(m -> m.getOrganization().getDeletedAt() == null
                        && m.getOrganization().getOrganizationType() == OrganizationType.NGO)
                .toList();

        if (ngoMemberships.isEmpty()) {
            throw new ForbiddenActionException("No active NGO organization membership found");
        }
        if (ngoMemberships.size() > 1) {
            throw new BusinessRuleException(
                    "organizationId is required when you belong to multiple NGO organizations"
            );
        }
        return organizationAccessService.requireVerifiedNgo(
                ngoMemberships.get(0).getOrganization().getId(),
                callerUserId
        );
    }

    private User findActiveUserOrThrow(UUID userId) {
        return userRepository.findByIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
    }

    private String normalizeOptional(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
