package com.mealrelay.delivery.service;

import com.mealrelay.claim.entity.Claim;
import com.mealrelay.claim.enums.ClaimStatus;
import com.mealrelay.claim.repository.ClaimRepository;
import com.mealrelay.common.dto.PageResponse;
import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.common.exception.AccountNotVerifiedException;
import com.mealrelay.common.exception.DuplicateResourceException;
import com.mealrelay.common.exception.ForbiddenActionException;
import com.mealrelay.common.exception.InvalidOtpException;
import com.mealrelay.common.exception.InvalidStateTransitionException;
import com.mealrelay.common.exception.MealRelayException;
import com.mealrelay.common.exception.ResourceNotFoundException;
import com.mealrelay.common.security.OtpService;
import com.mealrelay.delivery.dto.DeliverRequest;
import com.mealrelay.delivery.dto.DeliveryResponse;
import com.mealrelay.delivery.dto.FailDeliveryRequest;
import com.mealrelay.delivery.dto.IssuedOtpResponse;
import com.mealrelay.delivery.dto.PickupOtpRequest;
import com.mealrelay.delivery.dto.VerifyDeliveryRequest;
import com.mealrelay.delivery.entity.Delivery;
import com.mealrelay.delivery.enums.DeliveryStatus;
import com.mealrelay.delivery.repository.DeliveryRepository;
import com.mealrelay.donation.entity.Donation;
import com.mealrelay.donation.enums.DonationStatus;
import com.mealrelay.donation.repository.DonationRepository;
import com.mealrelay.notification.service.AuditLogService;
import com.mealrelay.notification.service.NotificationService;
import com.mealrelay.organization.repository.OrganizationMemberRepository;
import com.mealrelay.organization.service.OrganizationAccessService;
import com.mealrelay.user.entity.User;
import com.mealrelay.user.enums.AccountStatus;
import com.mealrelay.user.enums.UserRole;
import com.mealrelay.user.repository.UserRepository;
import com.mealrelay.volunteer.entity.VolunteerAssignment;
import com.mealrelay.volunteer.entity.VolunteerProfile;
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
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages the physical chain-of-custody delivery lifecycle and cryptographic OTP verification.
 */
@Service
@RequiredArgsConstructor
public class DeliveryService {

    private static final int MAX_PAGE_SIZE = 100;

    private final DeliveryRepository deliveryRepository;
    private final ClaimRepository claimRepository;
    private final DonationRepository donationRepository;
    private final VolunteerAssignmentRepository volunteerAssignmentRepository;
    private final VolunteerProfileRepository volunteerProfileRepository;
    private final OrganizationMemberRepository organizationMemberRepository;
    private final OrganizationAccessService organizationAccessService;
    private final UserRepository userRepository;
    private final OtpService otpService;
    private final AuditLogService auditLogService;
    private final NotificationService notificationService;

    @Transactional
    public DeliveryResponse createDelivery(UUID claimId, UUID callerUserId, UserRole callerRole) {
        Claim claim = claimRepository.findByIdForUpdate(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found"));
        Donation donation = claim.getDonation();

        if (callerRole == UserRole.NGO) {
            organizationAccessService.requireVerifiedNgo(claim.getNgoOrg().getId(), callerUserId);
        } else if (callerRole == UserRole.PROVIDER) {
            organizationAccessService.requireVerifiedProvider(donation.getProviderOrg().getId(), callerUserId);
        } else if (callerRole != UserRole.ADMIN) {
            throw new ForbiddenActionException("Not authorized to create a delivery record");
        }

        if (claim.getStatus() != ClaimStatus.CLAIMED) {
            throw new InvalidStateTransitionException(
                    "Delivery can only be created for claims in CLAIMED status (current: " + claim.getStatus() + ")"
            );
        }

        Instant now = Instant.now();
        if (donation.getStatus() == DonationStatus.CANCELLED
                || donation.getStatus() == DonationStatus.EXPIRED
                || !donation.getExpiryAt().isAfter(now)) {
            throw new InvalidStateTransitionException("Cannot create delivery for an expired or cancelled donation");
        }

        if (deliveryRepository.findByClaimId(claimId).isPresent()) {
            throw new DuplicateResourceException("Delivery record already exists for this claim");
        }

        User actor = findActiveUserOrThrow(callerUserId);
        Delivery saved = deliveryRepository.save(Delivery.builder()
                .claim(claim)
                .status(DeliveryStatus.PENDING_ASSIGNMENT)
                .build());

        auditLogService.record(
                "DELIVERY",
                saved.getId(),
                null,
                DeliveryStatus.PENDING_ASSIGNMENT.name(),
                actor,
                "Delivery record created for claim " + claim.getId()
        );
        return DeliveryResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<DeliveryResponse> getMyDeliveries(
            UUID callerUserId,
            DeliveryStatus status,
            int page,
            int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        Page<Delivery> result = status != null
                ? deliveryRepository.findByVolunteerUserIdAndStatusInOrderByCreatedAtDesc(
                        callerUserId, List.of(status), pageable)
                : deliveryRepository.findByVolunteerUserIdOrderByCreatedAtDesc(callerUserId, pageable);
        return PageResponse.from(result.map(DeliveryResponse::from));
    }

    @Transactional(readOnly = true)
    public DeliveryResponse getDeliveryById(UUID deliveryId, UUID callerUserId, UserRole callerRole) {
        Delivery delivery = deliveryRepository.findWithDetailsById(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery not found"));

        if (callerRole != UserRole.ADMIN) {
            Claim claim = delivery.getClaim();
            boolean isAssignedVolunteer = delivery.getVolunteerUser() != null
                    && delivery.getVolunteerUser().getId().equals(callerUserId);
            boolean isNgoMember = organizationMemberRepository
                    .findByOrganizationIdAndUserIdAndActiveTrueAndDeletedAtIsNull(
                            claim.getNgoOrg().getId(), callerUserId)
                    .isPresent();
            boolean isProviderMember = organizationMemberRepository
                    .findByOrganizationIdAndUserIdAndActiveTrueAndDeletedAtIsNull(
                            claim.getDonation().getProviderOrg().getId(), callerUserId)
                    .isPresent();

            if (!isAssignedVolunteer && !isNgoMember && !isProviderMember) {
                throw new ForbiddenActionException("You do not have permission to view this delivery");
            }
        }
        return DeliveryResponse.from(delivery);
    }

    @Transactional
    public IssuedOtpResponse issuePickupOtp(UUID deliveryId, UUID callerUserId, UserRole callerRole) {
        Delivery delivery = deliveryRepository.findByIdForUpdate(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery not found"));
        Claim claim = delivery.getClaim();
        Donation donation = claim.getDonation();

        if (callerRole != UserRole.ADMIN) {
            organizationAccessService.requireVerifiedProvider(donation.getProviderOrg().getId(), callerUserId);
        }

        if (delivery.getStatus() != DeliveryStatus.ASSIGNED) {
            throw new InvalidStateTransitionException(
                    "Pickup OTP can only be issued when delivery is ASSIGNED (current: " + delivery.getStatus() + ")"
            );
        }

        Instant now = Instant.now();
        validateDonationActiveAndUnexpired(donation, now);

        if (callerRole != UserRole.ADMIN && delivery.getPickupOtpAttempts() >= OtpService.MAX_OTP_ATTEMPTS) {
            throw new MealRelayException(
                    HttpStatus.CONFLICT,
                    "OTP_LOCKED",
                    "Pickup OTP verification is locked after maximum failed attempts. Contact an administrator."
            );
        }

        String rawOtp = otpService.generateRawOtp();
        Instant expiresAt = otpService.computeExpiry(now, donation.getExpiryAt());

        delivery.setPickupOtpHash(otpService.hashOtp(rawOtp));
        delivery.setPickupOtpExpiresAt(expiresAt);
        deliveryRepository.save(delivery);

        User actor = findActiveUserOrThrow(callerUserId);
        auditLogService.record(
                "DELIVERY",
                delivery.getId(),
                delivery.getStatus().name(),
                delivery.getStatus().name(),
                actor,
                "Pickup OTP issued/regenerated"
        );

        return new IssuedOtpResponse(delivery.getId(), "PICKUP", rawOtp, expiresAt, OtpService.MAX_OTP_ATTEMPTS);
    }

    @Transactional
    public IssuedOtpResponse issueDeliveryOtp(UUID deliveryId, UUID callerUserId, UserRole callerRole) {
        Delivery delivery = deliveryRepository.findByIdForUpdate(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery not found"));
        Claim claim = delivery.getClaim();
        Donation donation = claim.getDonation();

        if (callerRole != UserRole.ADMIN) {
            organizationAccessService.requireVerifiedNgo(claim.getNgoOrg().getId(), callerUserId);
        }

        if (delivery.getStatus() != DeliveryStatus.ASSIGNED
                && delivery.getStatus() != DeliveryStatus.PICKED_UP
                && delivery.getStatus() != DeliveryStatus.IN_TRANSIT
                && delivery.getStatus() != DeliveryStatus.DELIVERED) {
            throw new InvalidStateTransitionException(
                    "Delivery OTP cannot be issued in status " + delivery.getStatus()
            );
        }

        Instant now = Instant.now();
        if (donation.getStatus() == DonationStatus.CANCELLED || donation.getStatus() == DonationStatus.EXPIRED) {
            throw new InvalidStateTransitionException("Cannot issue OTP for a cancelled or expired donation");
        }
        if ((delivery.getStatus() == DeliveryStatus.ASSIGNED
                || delivery.getStatus() == DeliveryStatus.PICKED_UP
                || delivery.getStatus() == DeliveryStatus.IN_TRANSIT)
                && !donation.getExpiryAt().isAfter(now)) {
            throw new InvalidStateTransitionException("Donation has expired and can no longer be delivered");
        }

        if (callerRole != UserRole.ADMIN && delivery.getDeliveryOtpAttempts() >= OtpService.MAX_OTP_ATTEMPTS) {
            throw new MealRelayException(
                    HttpStatus.CONFLICT,
                    "OTP_LOCKED",
                    "Delivery OTP verification is locked after maximum failed attempts. Contact an administrator."
            );
        }

        String rawOtp = otpService.generateRawOtp();
        Instant baseExpiry = otpService.computeExpiry(now, null);
        Instant expiresAt = (delivery.getStatus() != DeliveryStatus.DELIVERED && donation.getExpiryAt().isBefore(baseExpiry))
                ? donation.getExpiryAt()
                : baseExpiry;

        delivery.setDeliveryOtpHash(otpService.hashOtp(rawOtp));
        delivery.setDeliveryOtpExpiresAt(expiresAt);
        deliveryRepository.save(delivery);

        User actor = findActiveUserOrThrow(callerUserId);
        auditLogService.record(
                "DELIVERY",
                delivery.getId(),
                delivery.getStatus().name(),
                delivery.getStatus().name(),
                actor,
                "Delivery OTP issued/regenerated"
        );

        return new IssuedOtpResponse(delivery.getId(), "DELIVERY", rawOtp, expiresAt, OtpService.MAX_OTP_ATTEMPTS);
    }

    @Transactional(noRollbackFor = InvalidOtpException.class)
    public DeliveryResponse verifyPickup(UUID deliveryId, UUID callerUserId, PickupOtpRequest request) {
        Delivery delivery = deliveryRepository.findByIdForUpdate(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery not found"));
        VolunteerProfile volunteerProfile = requireAssignedVerifiedVolunteer(delivery, callerUserId);

        if (delivery.getStatus() != DeliveryStatus.ASSIGNED) {
            throw new InvalidStateTransitionException(
                    "Pickup can only be verified when delivery is ASSIGNED (current: " + delivery.getStatus() + ")"
            );
        }

        Instant now = Instant.now();
        Claim claim = claimRepository.findByIdForUpdate(delivery.getClaim().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found"));
        Donation donation = claim.getDonation();
        validateDonationActiveAndUnexpired(donation, now);

        if (delivery.getPickupOtpAttempts() >= OtpService.MAX_OTP_ATTEMPTS) {
            throw new MealRelayException(
                    HttpStatus.CONFLICT,
                    "OTP_LOCKED",
                    "Pickup OTP locked after " + OtpService.MAX_OTP_ATTEMPTS + " failed attempts"
            );
        }
        if (delivery.getPickupOtpHash() == null) {
            throw new InvalidStateTransitionException(
                    "Pickup OTP has not been issued by the Provider yet"
            );
        }
        if (delivery.getPickupOtpExpiresAt() == null || !delivery.getPickupOtpExpiresAt().isAfter(now)) {
            throw new MealRelayException(
                    HttpStatus.CONFLICT,
                    "OTP_EXPIRED",
                    "Pickup OTP has expired; ask the Provider to generate a new OTP"
            );
        }

        if (!otpService.matches(request.pickupOtp(), delivery.getPickupOtpHash())) {
            int nextAttempts = delivery.getPickupOtpAttempts() + 1;
            delivery.setPickupOtpAttempts(nextAttempts);
            deliveryRepository.save(delivery);

            if (nextAttempts >= OtpService.MAX_OTP_ATTEMPTS) {
                notificationService.send(
                        donation.getCreatedByUser(),
                        "OTP_LOCKED",
                        "Pickup OTP Locked",
                        "Pickup OTP verification reached maximum failed attempts for delivery " + delivery.getId()
                                + ". Admin intervention is required.",
                        "DELIVERY",
                        delivery.getId()
                );
            }
            int remaining = Math.max(0, OtpService.MAX_OTP_ATTEMPTS - nextAttempts);
            throw new InvalidOtpException("Invalid pickup OTP (" + remaining + " attempts remaining)");
        }

        delivery.setStatus(DeliveryStatus.PICKED_UP);
        delivery.setPickedUpAt(now);
        delivery.setPickupNotes(normalizeOptional(request.pickupNotes()));
        delivery.setPickupOtpHash(null);
        delivery.setPickupOtpExpiresAt(null);
        Delivery savedDelivery = deliveryRepository.save(delivery);

        ClaimStatus prevClaimStatus = claim.getStatus();
        claim.setStatus(ClaimStatus.PICKED_UP);
        claimRepository.save(claim);

        VolunteerAssignment assignment = delivery.getActiveAssignment();
        if (assignment != null && assignment.getStatus() != AssignmentStatus.IN_PROGRESS) {
            AssignmentStatus prevAssignStatus = assignment.getStatus();
            assignment.setStatus(AssignmentStatus.IN_PROGRESS);
            if (assignment.getAcceptedAt() == null) {
                assignment.setAcceptedAt(now);
            }
            volunteerAssignmentRepository.save(assignment);
            auditLogService.record(
                    "VOLUNTEER_ASSIGNMENT",
                    assignment.getId(),
                    prevAssignStatus.name(),
                    AssignmentStatus.IN_PROGRESS.name(),
                    volunteerProfile.getUser(),
                    "Food picked up via OTP verification"
            );
        }

        auditLogService.record(
                "DELIVERY",
                savedDelivery.getId(),
                DeliveryStatus.ASSIGNED.name(),
                DeliveryStatus.PICKED_UP.name(),
                volunteerProfile.getUser(),
                "Pickup OTP verified"
        );
        auditLogService.record(
                "CLAIM",
                claim.getId(),
                prevClaimStatus.name(),
                ClaimStatus.PICKED_UP.name(),
                volunteerProfile.getUser(),
                "Claim picked up by volunteer"
        );

        notificationService.send(
                donation.getCreatedByUser(),
                "DELIVERY_PICKED_UP",
                "Donation Picked Up",
                volunteerProfile.getUser().getFullName() + " picked up " + donation.getFoodName(),
                "DELIVERY",
                savedDelivery.getId()
        );
        notificationService.send(
                claim.getClaimedByUser(),
                "DELIVERY_PICKED_UP",
                "Volunteer En Route",
                volunteerProfile.getUser().getFullName() + " has picked up " + donation.getFoodName()
                        + " and is heading to " + claim.getNgoOrg().getName(),
                "DELIVERY",
                savedDelivery.getId()
        );

        return DeliveryResponse.from(savedDelivery);
    }

    @Transactional
    public DeliveryResponse markInTransit(UUID deliveryId, UUID callerUserId) {
        Delivery delivery = deliveryRepository.findByIdForUpdate(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery not found"));
        VolunteerProfile volunteerProfile = requireAssignedVerifiedVolunteer(delivery, callerUserId);

        if (delivery.getStatus() != DeliveryStatus.PICKED_UP) {
            throw new InvalidStateTransitionException(
                    "Delivery can only transition to IN_TRANSIT from PICKED_UP (current: " + delivery.getStatus() + ")"
            );
        }

        Instant now = Instant.now();
        validateDonationActiveAndUnexpired(delivery.getClaim().getDonation(), now);

        delivery.setStatus(DeliveryStatus.IN_TRANSIT);
        Delivery saved = deliveryRepository.save(delivery);

        auditLogService.record(
                "DELIVERY",
                saved.getId(),
                DeliveryStatus.PICKED_UP.name(),
                DeliveryStatus.IN_TRANSIT.name(),
                volunteerProfile.getUser(),
                "Volunteer marked delivery in transit"
        );
        notificationService.send(
                saved.getClaim().getClaimedByUser(),
                "DELIVERY_IN_TRANSIT",
                "Delivery In Transit",
                volunteerProfile.getUser().getFullName() + " is on the way with "
                        + saved.getClaim().getDonation().getFoodName(),
                "DELIVERY",
                saved.getId()
        );
        return DeliveryResponse.from(saved);
    }

    @Transactional
    public DeliveryResponse markDelivered(UUID deliveryId, UUID callerUserId, DeliverRequest request) {
        Delivery delivery = deliveryRepository.findByIdForUpdate(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery not found"));
        VolunteerProfile volunteerProfile = requireAssignedVerifiedVolunteer(delivery, callerUserId);

        if (delivery.getStatus() != DeliveryStatus.PICKED_UP
                && delivery.getStatus() != DeliveryStatus.IN_TRANSIT) {
            throw new InvalidStateTransitionException(
                    "Delivery can only be marked DELIVERED from PICKED_UP or IN_TRANSIT (current: "
                            + delivery.getStatus() + ")"
            );
        }

        Instant now = Instant.now();
        Claim claim = claimRepository.findByIdForUpdate(delivery.getClaim().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found"));
        Donation donation = claim.getDonation();
        validateDonationActiveAndUnexpired(donation, now);

        DeliveryStatus prevDeliveryStatus = delivery.getStatus();
        delivery.setStatus(DeliveryStatus.DELIVERED);
        delivery.setDeliveredAt(now);
        if (request != null && normalizeOptional(request.deliveryNotes()) != null) {
            delivery.setDeliveryNotes(normalizeOptional(request.deliveryNotes()));
        }
        Delivery savedDelivery = deliveryRepository.save(delivery);

        ClaimStatus prevClaimStatus = claim.getStatus();
        claim.setStatus(ClaimStatus.DELIVERED);
        claimRepository.save(claim);

        auditLogService.record(
                "DELIVERY",
                savedDelivery.getId(),
                prevDeliveryStatus.name(),
                DeliveryStatus.DELIVERED.name(),
                volunteerProfile.getUser(),
                "Food delivered to NGO location"
        );
        auditLogService.record(
                "CLAIM",
                claim.getId(),
                prevClaimStatus.name(),
                ClaimStatus.DELIVERED.name(),
                volunteerProfile.getUser(),
                "Claim marked as delivered awaiting NGO verification"
        );

        notificationService.send(
                claim.getClaimedByUser(),
                "DELIVERY_ARRIVED",
                "Food Arrived — Verify Delivery",
                volunteerProfile.getUser().getFullName() + " marked " + donation.getFoodName()
                        + " as delivered. Please verify receipt with Delivery OTP.",
                "DELIVERY",
                savedDelivery.getId()
        );

        return DeliveryResponse.from(savedDelivery);
    }

    @Transactional(noRollbackFor = InvalidOtpException.class)
    public DeliveryResponse verifyDelivery(
            UUID deliveryId,
            UUID callerUserId,
            UserRole callerRole,
            VerifyDeliveryRequest request
    ) {
        Delivery delivery = deliveryRepository.findByIdForUpdate(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery not found"));
        Claim claim = claimRepository.findByIdForUpdate(delivery.getClaim().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found"));
        Donation donation = donationRepository.findByIdForUpdate(claim.getDonation().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Donation not found"));

        if (callerRole != UserRole.ADMIN) {
            organizationAccessService.requireVerifiedNgo(claim.getNgoOrg().getId(), callerUserId);
        }

        if (delivery.getStatus() != DeliveryStatus.DELIVERED) {
            throw new InvalidStateTransitionException(
                    "Delivery can only be verified when in DELIVERED status (current: " + delivery.getStatus() + ")"
            );
        }
        if (donation.getStatus() == DonationStatus.CANCELLED) {
            throw new InvalidStateTransitionException("Cannot verify a cancelled donation");
        }

        Instant now = Instant.now();
        if (delivery.getDeliveryOtpAttempts() >= OtpService.MAX_OTP_ATTEMPTS) {
            throw new MealRelayException(
                    HttpStatus.CONFLICT,
                    "OTP_LOCKED",
                    "Delivery OTP locked after " + OtpService.MAX_OTP_ATTEMPTS + " failed attempts"
            );
        }
        if (delivery.getDeliveryOtpHash() == null) {
            throw new InvalidStateTransitionException(
                    "Delivery OTP has not been issued yet. Generate a delivery OTP first."
            );
        }
        if (delivery.getDeliveryOtpExpiresAt() == null || !delivery.getDeliveryOtpExpiresAt().isAfter(now)) {
            throw new MealRelayException(
                    HttpStatus.CONFLICT,
                    "OTP_EXPIRED",
                    "Delivery OTP has expired; generate a fresh delivery OTP"
            );
        }

        if (!otpService.matches(request.deliveryOtp(), delivery.getDeliveryOtpHash())) {
            int nextAttempts = delivery.getDeliveryOtpAttempts() + 1;
            delivery.setDeliveryOtpAttempts(nextAttempts);
            deliveryRepository.save(delivery);

            if (nextAttempts >= OtpService.MAX_OTP_ATTEMPTS) {
                notificationService.send(
                        claim.getClaimedByUser(),
                        "OTP_LOCKED",
                        "Delivery OTP Locked",
                        "Delivery OTP verification reached maximum failed attempts for delivery " + delivery.getId()
                                + ". Admin intervention is required.",
                        "DELIVERY",
                        delivery.getId()
                );
            }
            int remaining = Math.max(0, OtpService.MAX_OTP_ATTEMPTS - nextAttempts);
            throw new InvalidOtpException("Invalid delivery OTP (" + remaining + " attempts remaining)");
        }

        User verifier = findActiveUserOrThrow(callerUserId);

        delivery.setStatus(DeliveryStatus.VERIFIED);
        delivery.setVerifiedAt(now);
        delivery.setVerifiedByUser(verifier);
        if (normalizeOptional(request.notes()) != null) {
            delivery.setDeliveryNotes(normalizeOptional(request.notes()));
        }
        delivery.setDeliveryOtpHash(null);
        delivery.setDeliveryOtpExpiresAt(null);
        Delivery savedDelivery = deliveryRepository.save(delivery);

        ClaimStatus prevClaimStatus = claim.getStatus();
        claim.setStatus(ClaimStatus.VERIFIED);
        Claim savedClaim = claimRepository.save(claim);

        VolunteerAssignment assignment = delivery.getActiveAssignment();
        if (assignment != null) {
            AssignmentStatus prevAssignStatus = assignment.getStatus();
            assignment.setStatus(AssignmentStatus.COMPLETED);
            volunteerAssignmentRepository.save(assignment);
            auditLogService.record(
                    "VOLUNTEER_ASSIGNMENT",
                    assignment.getId(),
                    prevAssignStatus.name(),
                    AssignmentStatus.COMPLETED.name(),
                    verifier,
                    "Delivery verified by NGO"
            );
        }

        User volunteer = delivery.getVolunteerUser();
        if (volunteer != null) {
            volunteerProfileRepository.findByUserIdForUpdate(volunteer.getId())
                    .ifPresent(vp -> {
                        if (vp.getAvailabilityStatus() == AvailabilityStatus.BUSY) {
                            vp.setAvailabilityStatus(AvailabilityStatus.AVAILABLE);
                        }
                        vp.setCompletedDeliveriesCount(vp.getCompletedDeliveriesCount() + 1);
                        volunteerProfileRepository.save(vp);
                    });
            notificationService.send(
                    volunteer,
                    "DELIVERY_VERIFIED",
                    "Delivery Verified",
                    "Thank you! Delivery of " + donation.getFoodName() + " to " + claim.getNgoOrg().getName()
                            + " has been verified.",
                    "DELIVERY",
                    savedDelivery.getId()
            );
        }

        auditLogService.record(
                "DELIVERY",
                savedDelivery.getId(),
                DeliveryStatus.DELIVERED.name(),
                DeliveryStatus.VERIFIED.name(),
                verifier,
                "Delivery OTP verified"
        );
        auditLogService.record(
                "CLAIM",
                savedClaim.getId(),
                prevClaimStatus.name(),
                ClaimStatus.VERIFIED.name(),
                verifier,
                "Claim verified upon delivery completion"
        );

        completeDonationIfAllClaimsVerified(donation, savedClaim, verifier);

        notificationService.send(
                donation.getCreatedByUser(),
                "DELIVERY_VERIFIED",
                "Food Safely Delivered",
                claim.getNgoOrg().getName() + " verified delivery of " + savedClaim.getClaimedQuantity() + " "
                        + donation.getQuantityUnit() + " of " + donation.getFoodName(),
                "DELIVERY",
                savedDelivery.getId()
        );

        return DeliveryResponse.from(savedDelivery);
    }

    @Transactional
    public DeliveryResponse failDelivery(
            UUID deliveryId,
            UUID callerUserId,
            UserRole callerRole,
            FailDeliveryRequest request
    ) {
        Delivery delivery = deliveryRepository.findByIdForUpdate(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("Delivery not found"));
        User actor = findActiveUserOrThrow(callerUserId);

        if (callerRole != UserRole.ADMIN) {
            requireAssignedVerifiedVolunteer(delivery, callerUserId);
        }

        if (delivery.getStatus() == DeliveryStatus.VERIFIED
                || delivery.getStatus() == DeliveryStatus.CANCELLED
                || delivery.getStatus() == DeliveryStatus.FAILED) {
            throw new InvalidStateTransitionException(
                    "Delivery in terminal status " + delivery.getStatus() + " cannot be marked FAILED"
            );
        }

        Instant now = Instant.now();
        DeliveryStatus prevStatus = delivery.getStatus();
        String reason = request.failureReason().trim();

        delivery.setStatus(DeliveryStatus.FAILED);
        delivery.setFailureReason(reason);
        delivery.setPickupOtpHash(null);
        delivery.setPickupOtpExpiresAt(null);
        delivery.setDeliveryOtpHash(null);
        delivery.setDeliveryOtpExpiresAt(null);
        Delivery savedDelivery = deliveryRepository.save(delivery);

        VolunteerAssignment assignment = delivery.getActiveAssignment();
        if (assignment != null && (assignment.getStatus() == AssignmentStatus.ASSIGNED
                || assignment.getStatus() == AssignmentStatus.ACCEPTED
                || assignment.getStatus() == AssignmentStatus.IN_PROGRESS)) {
            AssignmentStatus prevAssignStatus = assignment.getStatus();
            assignment.setStatus(AssignmentStatus.CANCELLED);
            assignment.setReleasedAt(now);
            assignment.setReleaseReason(reason);
            volunteerAssignmentRepository.save(assignment);
            auditLogService.record(
                    "VOLUNTEER_ASSIGNMENT",
                    assignment.getId(),
                    prevAssignStatus.name(),
                    AssignmentStatus.CANCELLED.name(),
                    actor,
                    "Delivery failed: " + reason
            );
        }

        if (delivery.getVolunteerUser() != null) {
            volunteerProfileRepository.findByUserIdForUpdate(delivery.getVolunteerUser().getId())
                    .ifPresent(vp -> {
                        if (vp.getAvailabilityStatus() == AvailabilityStatus.BUSY) {
                            vp.setAvailabilityStatus(AvailabilityStatus.AVAILABLE);
                            volunteerProfileRepository.save(vp);
                        }
                    });
        }

        Claim claim = delivery.getClaim();
        auditLogService.record(
                "DELIVERY",
                savedDelivery.getId(),
                prevStatus.name(),
                DeliveryStatus.FAILED.name(),
                actor,
                reason
        );

        notificationService.send(
                claim.getClaimedByUser(),
                "DELIVERY_FAILED",
                "Delivery Failed",
                "Delivery for " + claim.getDonation().getFoodName() + " failed: " + reason,
                "DELIVERY",
                savedDelivery.getId()
        );
        notificationService.send(
                claim.getDonation().getCreatedByUser(),
                "DELIVERY_FAILED",
                "Delivery Failed",
                "Delivery for " + claim.getDonation().getFoodName() + " failed: " + reason,
                "DELIVERY",
                savedDelivery.getId()
        );

        return DeliveryResponse.from(savedDelivery);
    }

    private VolunteerProfile requireAssignedVerifiedVolunteer(Delivery delivery, UUID callerUserId) {
        if (delivery.getVolunteerUser() == null || !delivery.getVolunteerUser().getId().equals(callerUserId)) {
            throw new ForbiddenActionException("You are not the assigned volunteer for this delivery");
        }
        VolunteerProfile profile = volunteerProfileRepository.findByUserIdForUpdate(callerUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Volunteer profile not found"));
        if (profile.getUser().getAccountStatus() != AccountStatus.ACTIVE) {
            throw new ForbiddenActionException("ACCOUNT_SUSPENDED", "Volunteer account is suspended");
        }
        if (profile.getVerificationStatus() != VerificationStatus.VERIFIED) {
            throw new AccountNotVerifiedException(
                    "Volunteer account verification status is " + profile.getVerificationStatus()
            );
        }
        return profile;
    }

    private void validateDonationActiveAndUnexpired(Donation donation, Instant now) {
        if (donation.getStatus() == DonationStatus.CANCELLED
                || donation.getStatus() == DonationStatus.EXPIRED
                || donation.getStatus() == DonationStatus.COMPLETED
                || !donation.getExpiryAt().isAfter(now)) {
            throw new InvalidStateTransitionException("Donation is expired or no longer active");
        }
    }

    private void completeDonationIfAllClaimsVerified(Donation donation, Claim justVerifiedClaim, User actor) {
        if (donation.getAvailableQuantity() != 0
                || donation.getStatus() == DonationStatus.COMPLETED
                || donation.getStatus() == DonationStatus.CANCELLED
                || donation.getStatus() == DonationStatus.EXPIRED) {
            return;
        }

        List<Claim> allClaims = claimRepository.findByDonationId(donation.getId());
        boolean hasVerified = false;
        boolean hasUnfinished = false;
        for (Claim c : allClaims) {
            ClaimStatus st = c.getId().equals(justVerifiedClaim.getId()) ? ClaimStatus.VERIFIED : c.getStatus();
            if (st == ClaimStatus.VERIFIED) {
                hasVerified = true;
            } else if (st == ClaimStatus.PENDING_APPROVAL
                    || st == ClaimStatus.CLAIMED
                    || st == ClaimStatus.VOLUNTEER_ASSIGNED
                    || st == ClaimStatus.PICKED_UP
                    || st == ClaimStatus.DELIVERED) {
                hasUnfinished = true;
                break;
            }
        }

        if (hasVerified && !hasUnfinished) {
            DonationStatus prevStatus = donation.getStatus();
            donation.setStatus(DonationStatus.COMPLETED);
            donationRepository.save(donation);
            auditLogService.record(
                    "DONATION",
                    donation.getId(),
                    prevStatus.name(),
                    DonationStatus.COMPLETED.name(),
                    actor,
                    "All claimed portions verified as delivered"
            );
            notificationService.send(
                    donation.getCreatedByUser(),
                    "DONATION_COMPLETED",
                    "Donation Rescue Completed",
                    "All deliveries for " + donation.getFoodName() + " have been verified!",
                    "DONATION",
                    donation.getId()
            );
        }
    }

    private User findActiveUserOrThrow(UUID userId) {
        return userRepository.findByIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
    }

    private String normalizeOptional(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
