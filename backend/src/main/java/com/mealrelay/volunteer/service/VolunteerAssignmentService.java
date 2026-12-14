package com.mealrelay.volunteer.service;

import com.mealrelay.claim.entity.Claim;
import com.mealrelay.claim.enums.ClaimStatus;
import com.mealrelay.claim.repository.ClaimRepository;
import com.mealrelay.common.dto.PageResponse;
import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.common.exception.AccountNotVerifiedException;
import com.mealrelay.common.exception.DuplicateResourceException;
import com.mealrelay.common.exception.ForbiddenActionException;
import com.mealrelay.common.exception.InvalidStateTransitionException;
import com.mealrelay.common.exception.ResourceNotFoundException;
import com.mealrelay.delivery.entity.Delivery;
import com.mealrelay.delivery.enums.DeliveryStatus;
import com.mealrelay.delivery.repository.DeliveryRepository;
import com.mealrelay.donation.entity.Donation;
import com.mealrelay.donation.enums.DonationStatus;
import com.mealrelay.notification.service.AuditLogService;
import com.mealrelay.notification.service.NotificationService;
import com.mealrelay.organization.service.OrganizationAccessService;
import com.mealrelay.user.entity.User;
import com.mealrelay.user.enums.AccountStatus;
import com.mealrelay.user.enums.UserRole;
import com.mealrelay.user.repository.UserRepository;
import com.mealrelay.volunteer.dto.OpenDeliveryTaskResponse;
import com.mealrelay.volunteer.dto.VolunteerAssignmentResponse;
import com.mealrelay.volunteer.entity.VolunteerAssignment;
import com.mealrelay.volunteer.entity.VolunteerProfile;
import com.mealrelay.volunteer.enums.AssignmentMode;
import com.mealrelay.volunteer.enums.AssignmentStatus;
import com.mealrelay.volunteer.enums.AvailabilityStatus;
import com.mealrelay.volunteer.repository.VolunteerAssignmentRepository;
import com.mealrelay.volunteer.repository.VolunteerProfileRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages volunteer task discovery, assignment, acceptance, rejection/release, and history queries.
 */
@Service
@RequiredArgsConstructor
public class VolunteerAssignmentService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final List<AssignmentStatus> ACTIVE_ASSIGNMENT_STATUSES = List.of(
            AssignmentStatus.ASSIGNED,
            AssignmentStatus.ACCEPTED,
            AssignmentStatus.IN_PROGRESS
    );

    private final VolunteerAssignmentRepository volunteerAssignmentRepository;
    private final VolunteerProfileRepository volunteerProfileRepository;
    private final ClaimRepository claimRepository;
    private final DeliveryRepository deliveryRepository;
    private final UserRepository userRepository;
    private final OrganizationAccessService organizationAccessService;
    private final AuditLogService auditLogService;
    private final NotificationService notificationService;

    @Transactional(readOnly = true)
    public PageResponse<OpenDeliveryTaskResponse> getOpenTasks(
            UUID callerUserId,
            String city,
            int page,
            int size
    ) {
        VolunteerProfile profile = volunteerProfileRepository.findByUserIdAndDeletedAtIsNull(callerUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Volunteer profile not found"));
        if (profile.getVerificationStatus() != VerificationStatus.VERIFIED) {
            throw new AccountNotVerifiedException("Volunteer account must be VERIFIED to view open tasks");
        }

        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        String cityFilter = (city == null || city.isBlank()) ? null : city.trim();
        Page<OpenDeliveryTaskResponse> result = deliveryRepository
                .findOpenTasks(DeliveryStatus.PENDING_ASSIGNMENT, ClaimStatus.CLAIMED, Instant.now(), cityFilter, pageable)
                .map(OpenDeliveryTaskResponse::from);

        return PageResponse.from(result);
    }

    @Transactional
    public VolunteerAssignmentResponse acceptTask(UUID claimOrAssignmentId, UUID callerUserId) {
        Optional<VolunteerAssignment> existingAssignment =
                volunteerAssignmentRepository.findByIdForUpdate(claimOrAssignmentId);
        if (existingAssignment.isPresent()) {
            return confirmAssignedTask(existingAssignment.get(), callerUserId);
        }

        Claim claim = claimRepository.findByIdForUpdate(claimOrAssignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Claim or assignment not found"));

        // Check if this volunteer already has an ASSIGNED assignment for this claim
        Optional<VolunteerAssignment> assignedToClaim = volunteerAssignmentRepository
                .findByClaimIdAndStatusIn(claim.getId(), List.of(AssignmentStatus.ASSIGNED))
                .filter(a -> a.getVolunteerUser().getId().equals(callerUserId));
        if (assignedToClaim.isPresent()) {
            return confirmAssignedTask(assignedToClaim.get(), callerUserId);
        }

        VolunteerProfile volunteerProfile = requireVerifiedAvailableVolunteer(callerUserId);
        validateClaimEligibleForAssignment(claim);

        if (volunteerAssignmentRepository.findByClaimIdAndStatusIn(claim.getId(), ACTIVE_ASSIGNMENT_STATUSES).isPresent()) {
            throw new DuplicateResourceException("An active volunteer assignment already exists for this claim");
        }

        Delivery delivery = deliveryRepository.findByClaimId(claim.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Delivery record not found for claim"));
        if (delivery.getStatus() != DeliveryStatus.PENDING_ASSIGNMENT) {
            throw new InvalidStateTransitionException(
                    "Delivery is in status " + delivery.getStatus() + " and cannot be accepted"
            );
        }

        Instant now = Instant.now();
        VolunteerAssignment savedAssignment = volunteerAssignmentRepository.save(VolunteerAssignment.builder()
                .claim(claim)
                .volunteerUser(volunteerProfile.getUser())
                .assignedByUser(volunteerProfile.getUser())
                .assignmentMode(AssignmentMode.SELF_ACCEPTED)
                .status(AssignmentStatus.ACCEPTED)
                .assignedAt(now)
                .acceptedAt(now)
                .build());

        bindAssignmentToClaimAndDelivery(claim, delivery, savedAssignment, volunteerProfile, volunteerProfile.getUser());
        return VolunteerAssignmentResponse.from(savedAssignment, delivery);
    }

    @Transactional
    public VolunteerAssignmentResponse assignVolunteer(
            UUID claimId,
            UUID callerUserId,
            UserRole callerRole,
            UUID volunteerUserId
    ) {
        Claim claim = claimRepository.findByIdForUpdate(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found"));

        if (callerRole != UserRole.ADMIN) {
            organizationAccessService.requireVerifiedNgo(claim.getNgoOrg().getId(), callerUserId);
        }

        validateClaimEligibleForAssignment(claim);

        if (volunteerAssignmentRepository.findByClaimIdAndStatusIn(claimId, ACTIVE_ASSIGNMENT_STATUSES).isPresent()) {
            throw new DuplicateResourceException("An active volunteer assignment already exists for this claim");
        }

        VolunteerProfile volunteerProfile = requireVerifiedAvailableVolunteer(volunteerUserId);

        Delivery delivery = deliveryRepository.findByClaimId(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery record not found for claim"));
        if (delivery.getStatus() != DeliveryStatus.PENDING_ASSIGNMENT) {
            throw new InvalidStateTransitionException(
                    "Delivery is in status " + delivery.getStatus() + " and cannot be assigned"
            );
        }

        User assigner = userRepository.findByIdAndDeletedAtIsNull(callerUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Assigning user not found"));
        AssignmentMode mode = callerRole == UserRole.ADMIN
                ? AssignmentMode.ADMIN_ASSIGNED
                : AssignmentMode.NGO_ASSIGNED;

        VolunteerAssignment savedAssignment = volunteerAssignmentRepository.save(VolunteerAssignment.builder()
                .claim(claim)
                .volunteerUser(volunteerProfile.getUser())
                .assignedByUser(assigner)
                .assignmentMode(mode)
                .status(AssignmentStatus.ASSIGNED)
                .assignedAt(Instant.now())
                .build());

        bindAssignmentToClaimAndDelivery(claim, delivery, savedAssignment, volunteerProfile, assigner);

        notificationService.send(
                volunteerProfile.getUser(),
                "VOLUNTEER_ASSIGNED",
                "New Delivery Assigned",
                "You have been assigned to deliver " + claim.getDonation().getFoodName()
                        + " to " + claim.getNgoOrg().getName() + ". Please accept or reject this task.",
                "VOLUNTEER_ASSIGNMENT",
                savedAssignment.getId()
        );

        return VolunteerAssignmentResponse.from(savedAssignment, delivery);
    }

    @Transactional
    public VolunteerAssignmentResponse rejectAssignment(UUID assignmentId, UUID callerUserId, String reason) {
        return unassignTask(assignmentId, callerUserId, reason, true);
    }

    @Transactional
    public VolunteerAssignmentResponse releaseAssignment(UUID assignmentId, UUID callerUserId, String reason) {
        return unassignTask(assignmentId, callerUserId, reason, false);
    }

    @Transactional(readOnly = true)
    public PageResponse<VolunteerAssignmentResponse> getActiveAssignments(UUID callerUserId, int page, int size) {
        return fetchAssignmentsByStatuses(callerUserId, ACTIVE_ASSIGNMENT_STATUSES, page, size);
    }

    @Transactional(readOnly = true)
    public PageResponse<VolunteerAssignmentResponse> getCompletedAssignments(UUID callerUserId, int page, int size) {
        return fetchAssignmentsByStatuses(callerUserId, List.of(AssignmentStatus.COMPLETED), page, size);
    }

    @Transactional(readOnly = true)
    public PageResponse<VolunteerAssignmentResponse> getAllAssignments(UUID callerUserId, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        Page<VolunteerAssignmentResponse> result = volunteerAssignmentRepository
                .findByVolunteerUserIdOrderByAssignedAtDesc(callerUserId, pageable)
                .map(a -> VolunteerAssignmentResponse.from(
                        a,
                        deliveryRepository.findByClaimId(a.getClaim().getId()).orElse(null)
                ));
        return PageResponse.from(result);
    }

    private PageResponse<VolunteerAssignmentResponse> fetchAssignmentsByStatuses(
            UUID callerUserId,
            List<AssignmentStatus> statuses,
            int page,
            int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        Page<VolunteerAssignmentResponse> result = volunteerAssignmentRepository
                .findByVolunteerUserIdAndStatusInOrderByAssignedAtDesc(callerUserId, statuses, pageable)
                .map(a -> VolunteerAssignmentResponse.from(
                        a,
                        deliveryRepository.findByClaimId(a.getClaim().getId()).orElse(null)
                ));
        return PageResponse.from(result);
    }

    private VolunteerAssignmentResponse confirmAssignedTask(VolunteerAssignment assignment, UUID callerUserId) {
        if (!assignment.getVolunteerUser().getId().equals(callerUserId)) {
            throw new ForbiddenActionException("You are not authorized to accept another volunteer's assignment");
        }
        VolunteerProfile profile = volunteerProfileRepository.findByUserIdAndDeletedAtIsNull(callerUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Volunteer profile not found"));
        if (profile.getVerificationStatus() != VerificationStatus.VERIFIED) {
            throw new AccountNotVerifiedException("Volunteer account must be VERIFIED");
        }
        if (assignment.getStatus() != AssignmentStatus.ASSIGNED) {
            throw new InvalidStateTransitionException(
                    "Only ASSIGNED tasks can be accepted (current: " + assignment.getStatus() + ")"
            );
        }

        Claim claim = assignment.getClaim();
        Donation donation = claim.getDonation();
        if (claim.getStatus() != ClaimStatus.VOLUNTEER_ASSIGNED
                || donation.getStatus() == DonationStatus.CANCELLED
                || donation.getStatus() == DonationStatus.EXPIRED
                || !donation.getExpiryAt().isAfter(Instant.now())) {
            throw new InvalidStateTransitionException("Assigned claim is no longer active or has expired");
        }

        assignment.setStatus(AssignmentStatus.ACCEPTED);
        assignment.setAcceptedAt(Instant.now());
        VolunteerAssignment saved = volunteerAssignmentRepository.save(assignment);

        Delivery delivery = deliveryRepository.findByClaimId(claim.getId()).orElse(null);

        auditLogService.record(
                "VOLUNTEER_ASSIGNMENT",
                saved.getId(),
                AssignmentStatus.ASSIGNED.name(),
                AssignmentStatus.ACCEPTED.name(),
                profile.getUser(),
                "Assigned volunteer confirmed acceptance"
        );
        notificationService.send(
                claim.getClaimedByUser(),
                "VOLUNTEER_ACCEPTED",
                "Volunteer Confirmed Task",
                profile.getUser().getFullName() + " accepted the delivery for " + donation.getFoodName(),
                "CLAIM",
                claim.getId()
        );
        return VolunteerAssignmentResponse.from(saved, delivery);
    }

    private VolunteerAssignmentResponse unassignTask(
            UUID assignmentId,
            UUID callerUserId,
            String reason,
            boolean rejectOnlyAssigned
    ) {
        VolunteerAssignment assignment = volunteerAssignmentRepository.findByIdForUpdate(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Volunteer assignment not found"));

        if (!assignment.getVolunteerUser().getId().equals(callerUserId)) {
            throw new ForbiddenActionException("You are not authorized to modify another volunteer's assignment");
        }

        VolunteerProfile profile = volunteerProfileRepository.findByUserIdForUpdate(callerUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Volunteer profile not found"));
        if (profile.getVerificationStatus() != VerificationStatus.VERIFIED) {
            throw new AccountNotVerifiedException("Volunteer account must be VERIFIED");
        }

        if (rejectOnlyAssigned && assignment.getStatus() != AssignmentStatus.ASSIGNED) {
            throw new InvalidStateTransitionException(
                    "Only ASSIGNED tasks can be rejected (current: " + assignment.getStatus() + ")"
            );
        }
        if (!rejectOnlyAssigned
                && assignment.getStatus() != AssignmentStatus.ASSIGNED
                && assignment.getStatus() != AssignmentStatus.ACCEPTED) {
            throw new InvalidStateTransitionException(
                    "Cannot release assignment after pickup has started (current: " + assignment.getStatus() + ")"
            );
        }

        Claim claim = claimRepository.findByIdForUpdate(assignment.getClaim().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found"));
        Delivery delivery = deliveryRepository.findByClaimId(claim.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Delivery not found"));

        if (delivery.getStatus() != DeliveryStatus.PENDING_ASSIGNMENT
                && delivery.getStatus() != DeliveryStatus.ASSIGNED) {
            throw new InvalidStateTransitionException(
                    "Cannot release task when delivery is in status " + delivery.getStatus()
            );
        }

        AssignmentStatus prevStatus = assignment.getStatus();
        AssignmentStatus nextStatus = rejectOnlyAssigned ? AssignmentStatus.CANCELLED : AssignmentStatus.RELEASED;

        assignment.setStatus(nextStatus);
        assignment.setReleasedAt(Instant.now());
        assignment.setReleaseReason(reason.trim());
        VolunteerAssignment savedAssignment = volunteerAssignmentRepository.save(assignment);

        claim.setStatus(ClaimStatus.CLAIMED);
        claimRepository.save(claim);

        delivery.setStatus(DeliveryStatus.PENDING_ASSIGNMENT);
        delivery.setActiveAssignment(null);
        delivery.setVolunteerUser(null);
        delivery.setPickupOtpHash(null);
        delivery.setPickupOtpExpiresAt(null);
        delivery.setDeliveryOtpHash(null);
        delivery.setDeliveryOtpExpiresAt(null);
        Delivery savedDelivery = deliveryRepository.save(delivery);

        if (profile.getAvailabilityStatus() == AvailabilityStatus.BUSY) {
            profile.setAvailabilityStatus(AvailabilityStatus.AVAILABLE);
            volunteerProfileRepository.save(profile);
        }

        auditLogService.record(
                "VOLUNTEER_ASSIGNMENT",
                savedAssignment.getId(),
                prevStatus.name(),
                nextStatus.name(),
                profile.getUser(),
                reason.trim()
        );
        auditLogService.record(
                "CLAIM",
                claim.getId(),
                ClaimStatus.VOLUNTEER_ASSIGNED.name(),
                ClaimStatus.CLAIMED.name(),
                profile.getUser(),
                "Returned to open volunteer pool: " + reason.trim()
        );

        notificationService.send(
                claim.getClaimedByUser(),
                "VOLUNTEER_UNASSIGNED",
                rejectOnlyAssigned ? "Volunteer Rejected Assignment" : "Volunteer Released Assignment",
                "Delivery task for " + claim.getDonation().getFoodName() + " is back in the open pool: " + reason.trim(),
                "CLAIM",
                claim.getId()
        );
        notificationService.send(
                claim.getDonation().getCreatedByUser(),
                "VOLUNTEER_UNASSIGNED",
                "Volunteer Reassignment Needed",
                "Volunteer unassigned from " + claim.getDonation().getFoodName() + ": " + reason.trim(),
                "CLAIM",
                claim.getId()
        );

        return VolunteerAssignmentResponse.from(savedAssignment, savedDelivery);
    }

    private VolunteerProfile requireVerifiedAvailableVolunteer(UUID volunteerUserId) {
        VolunteerProfile profile = volunteerProfileRepository.findByUserIdForUpdate(volunteerUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Volunteer profile not found"));

        if (profile.getUser().getAccountStatus() != AccountStatus.ACTIVE) {
            throw new ForbiddenActionException("ACCOUNT_SUSPENDED", "Volunteer user account is suspended");
        }
        if (profile.getVerificationStatus() != VerificationStatus.VERIFIED) {
            throw new AccountNotVerifiedException(
                    "Volunteer account verification status is " + profile.getVerificationStatus()
            );
        }
        if (profile.getAvailabilityStatus() != AvailabilityStatus.AVAILABLE) {
            throw new InvalidStateTransitionException(
                    "Volunteer is not AVAILABLE (current status: " + profile.getAvailabilityStatus() + ")"
            );
        }
        if (volunteerAssignmentRepository.existsByVolunteerUserIdAndStatusIn(volunteerUserId, ACTIVE_ASSIGNMENT_STATUSES)) {
            throw new DuplicateResourceException("Volunteer already has an active delivery assignment");
        }
        return profile;
    }

    private void validateClaimEligibleForAssignment(Claim claim) {
        if (claim.getStatus() != ClaimStatus.CLAIMED) {
            throw new InvalidStateTransitionException(
                    "Claim must be in CLAIMED status for volunteer assignment (current: " + claim.getStatus() + ")"
            );
        }
        Donation donation = claim.getDonation();
        if (donation.getStatus() == DonationStatus.CANCELLED
                || donation.getStatus() == DonationStatus.EXPIRED
                || donation.getStatus() == DonationStatus.COMPLETED
                || !donation.getExpiryAt().isAfter(Instant.now())) {
            throw new InvalidStateTransitionException("Donation is expired or no longer active");
        }
    }

    private void bindAssignmentToClaimAndDelivery(
            Claim claim,
            Delivery delivery,
            VolunteerAssignment assignment,
            VolunteerProfile volunteerProfile,
            User actor
    ) {
        claim.setStatus(ClaimStatus.VOLUNTEER_ASSIGNED);
        claimRepository.save(claim);

        delivery.setActiveAssignment(assignment);
        delivery.setVolunteerUser(volunteerProfile.getUser());
        delivery.setStatus(DeliveryStatus.ASSIGNED);
        delivery.setPickupOtpHash(null);
        delivery.setPickupOtpExpiresAt(null);
        delivery.setDeliveryOtpHash(null);
        delivery.setDeliveryOtpExpiresAt(null);
        deliveryRepository.save(delivery);

        volunteerProfile.setAvailabilityStatus(AvailabilityStatus.BUSY);
        volunteerProfileRepository.save(volunteerProfile);

        auditLogService.record(
                "VOLUNTEER_ASSIGNMENT",
                assignment.getId(),
                null,
                assignment.getStatus().name(),
                actor,
                "Assigned volunteer " + volunteerProfile.getUser().getEmail() + " via " + assignment.getAssignmentMode()
        );
        auditLogService.record(
                "CLAIM",
                claim.getId(),
                ClaimStatus.CLAIMED.name(),
                ClaimStatus.VOLUNTEER_ASSIGNED.name(),
                actor,
                "Volunteer assigned"
        );

        notificationService.send(
                claim.getDonation().getCreatedByUser(),
                "VOLUNTEER_ASSIGNED",
                "Volunteer Assigned for Pickup",
                volunteerProfile.getUser().getFullName() + " will pick up " + claim.getDonation().getFoodName()
                        + ". Generate Pickup OTP when ready for handoff.",
                "DELIVERY",
                delivery.getId()
        );
        notificationService.send(
                claim.getClaimedByUser(),
                "VOLUNTEER_ASSIGNED",
                "Volunteer Assigned to Your Claim",
                volunteerProfile.getUser().getFullName() + " is assigned to deliver "
                        + claim.getDonation().getFoodName() + ".",
                "DELIVERY",
                delivery.getId()
        );
    }
}
