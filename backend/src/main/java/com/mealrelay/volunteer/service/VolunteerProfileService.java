package com.mealrelay.volunteer.service;

import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.common.exception.AccountNotVerifiedException;
import com.mealrelay.common.exception.BusinessRuleException;
import com.mealrelay.common.exception.ForbiddenActionException;
import com.mealrelay.common.exception.InvalidStateTransitionException;
import com.mealrelay.common.exception.ResourceNotFoundException;
import com.mealrelay.notification.service.AuditLogService;
import com.mealrelay.notification.service.NotificationService;
import com.mealrelay.organization.entity.OrganizationMember;
import com.mealrelay.organization.enums.OrganizationType;
import com.mealrelay.organization.repository.OrganizationMemberRepository;
import com.mealrelay.user.entity.User;
import com.mealrelay.user.enums.UserRole;
import com.mealrelay.user.repository.UserRepository;
import com.mealrelay.volunteer.dto.AvailableVolunteerResponse;
import com.mealrelay.volunteer.dto.UpdateAvailabilityRequest;
import com.mealrelay.volunteer.dto.UpdateVolunteerProfileRequest;
import com.mealrelay.volunteer.dto.VolunteerProfileResponse;
import com.mealrelay.volunteer.entity.VolunteerProfile;
import com.mealrelay.volunteer.enums.AvailabilityStatus;
import com.mealrelay.volunteer.repository.VolunteerProfileRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages volunteer profiles, availability state transitions, and admin verification of volunteers.
 */
@Service
@RequiredArgsConstructor
public class VolunteerProfileService {

    private final VolunteerProfileRepository volunteerProfileRepository;
    private final UserRepository userRepository;
    private final OrganizationMemberRepository organizationMemberRepository;
    private final AuditLogService auditLogService;
    private final NotificationService notificationService;

    @Transactional(readOnly = true)
    public VolunteerProfileResponse getMyProfile(UUID userId) {
        VolunteerProfile profile = volunteerProfileRepository.findByUserIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Volunteer profile not found"));
        return VolunteerProfileResponse.from(profile);
    }

    @Transactional
    public VolunteerProfileResponse updateMyProfile(UUID userId, UpdateVolunteerProfileRequest request) {
        VolunteerProfile profile = volunteerProfileRepository.findByUserIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Volunteer profile not found"));

        profile.setCity(request.city().trim());
        profile.setPincode(request.pincode().trim());
        profile.setLatitude(request.latitude());
        profile.setLongitude(request.longitude());
        profile.setVehicleType(request.vehicleType());
        profile.setMaxCapacityKg(request.maxCapacityKg());

        return VolunteerProfileResponse.from(volunteerProfileRepository.save(profile));
    }

    @Transactional
    public VolunteerProfileResponse updateAvailability(UUID userId, UpdateAvailabilityRequest request) {
        VolunteerProfile profile = volunteerProfileRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Volunteer profile not found"));

        if (profile.getVerificationStatus() != VerificationStatus.VERIFIED) {
            throw new AccountNotVerifiedException(
                    "Volunteer account verification status is " + profile.getVerificationStatus()
                            + ". Admin verification is required."
            );
        }

        if (request.availabilityStatus() == AvailabilityStatus.BUSY) {
            throw new BusinessRuleException("BUSY status is managed automatically by active delivery assignments");
        }

        if (profile.getAvailabilityStatus() == AvailabilityStatus.BUSY) {
            throw new InvalidStateTransitionException(
                    "Cannot change availability while BUSY on an active delivery"
            );
        }

        AvailabilityStatus previous = profile.getAvailabilityStatus();
        profile.setAvailabilityStatus(request.availabilityStatus());
        VolunteerProfile saved = volunteerProfileRepository.save(profile);

        if (previous != request.availabilityStatus()) {
            auditLogService.record(
                    "VOLUNTEER_PROFILE",
                    saved.getId(),
                    previous.name(),
                    request.availabilityStatus().name(),
                    saved.getUser(),
                    "Volunteer availability updated"
            );
        }
        return VolunteerProfileResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<AvailableVolunteerResponse> listAvailableVolunteers(
            UUID callerUserId,
            UserRole callerRole,
            String city
    ) {
        if (callerRole == UserRole.NGO) {
            List<OrganizationMember> ngoMemberships = organizationMemberRepository
                    .findByUserIdAndActiveTrueAndDeletedAtIsNull(callerUserId)
                    .stream()
                    .filter(m -> m.getOrganization().getDeletedAt() == null
                            && m.getOrganization().getOrganizationType() == OrganizationType.NGO)
                    .toList();
            if (ngoMemberships.isEmpty()) {
                throw new ForbiddenActionException("No active NGO organization membership found");
            }
            boolean hasVerified = ngoMemberships.stream()
                    .anyMatch(m -> m.getOrganization().getVerificationStatus() == VerificationStatus.VERIFIED);
            if (!hasVerified) {
                throw new AccountNotVerifiedException("Verified NGO organization required to view volunteers");
            }
        } else if (callerRole != UserRole.ADMIN) {
            throw new ForbiddenActionException("Only verified NGOs or ADMINs can list available volunteers");
        }

        if (city != null && !city.isBlank()) {
            return volunteerProfileRepository
                    .findByCityIgnoreCaseAndAvailabilityStatusAndVerificationStatusAndDeletedAtIsNull(
                            city.trim(),
                            AvailabilityStatus.AVAILABLE,
                            VerificationStatus.VERIFIED
                    )
                    .stream()
                    .map(AvailableVolunteerResponse::from)
                    .toList();
        }

        return volunteerProfileRepository.findAll()
                .stream()
                .filter(vp -> vp.getDeletedAt() == null
                        && vp.getVerificationStatus() == VerificationStatus.VERIFIED
                        && vp.getAvailabilityStatus() == AvailabilityStatus.AVAILABLE)
                .map(AvailableVolunteerResponse::from)
                .toList();
    }

    @Transactional
    public VolunteerProfileResponse verifyVolunteer(UUID volunteerProfileId, UUID adminUserId) {
        User admin = userRepository.findByIdAndDeletedAtIsNull(adminUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found"));
        VolunteerProfile profile = volunteerProfileRepository.findByIdAndDeletedAtIsNull(volunteerProfileId)
                .orElseThrow(() -> new ResourceNotFoundException("Volunteer profile not found"));

        if (profile.getVerificationStatus() == VerificationStatus.VERIFIED) {
            throw new InvalidStateTransitionException("Volunteer profile is already VERIFIED");
        }

        VerificationStatus previous = profile.getVerificationStatus();
        profile.setVerificationStatus(VerificationStatus.VERIFIED);
        profile.setVerifiedByAdmin(admin);
        profile.setVerifiedAt(Instant.now());
        profile.setRejectionReason(null);
        VolunteerProfile saved = volunteerProfileRepository.save(profile);

        auditLogService.record(
                "VOLUNTEER_PROFILE",
                saved.getId(),
                previous.name(),
                VerificationStatus.VERIFIED.name(),
                admin,
                "Volunteer profile verified by admin"
        );
        notificationService.send(
                saved.getUser(),
                "VOLUNTEER_VERIFIED",
                "Volunteer Profile Verified",
                "Your volunteer account has been verified. You can now set yourself AVAILABLE and accept deliveries.",
                "VOLUNTEER_PROFILE",
                saved.getId()
        );
        return VolunteerProfileResponse.from(saved);
    }

    @Transactional
    public VolunteerProfileResponse rejectVolunteer(UUID volunteerProfileId, UUID adminUserId, String reason) {
        User admin = userRepository.findByIdAndDeletedAtIsNull(adminUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found"));
        VolunteerProfile profile = volunteerProfileRepository.findByIdAndDeletedAtIsNull(volunteerProfileId)
                .orElseThrow(() -> new ResourceNotFoundException("Volunteer profile not found"));

        if (profile.getVerificationStatus() == VerificationStatus.REJECTED) {
            throw new InvalidStateTransitionException("Volunteer profile is already REJECTED");
        }

        VerificationStatus previous = profile.getVerificationStatus();
        profile.setVerificationStatus(VerificationStatus.REJECTED);
        profile.setVerifiedByAdmin(admin);
        profile.setVerifiedAt(Instant.now());
        profile.setRejectionReason(reason.trim());
        VolunteerProfile saved = volunteerProfileRepository.save(profile);

        auditLogService.record(
                "VOLUNTEER_PROFILE",
                saved.getId(),
                previous.name(),
                VerificationStatus.REJECTED.name(),
                admin,
                reason.trim()
        );
        notificationService.send(
                saved.getUser(),
                "VOLUNTEER_REJECTED",
                "Volunteer Verification Rejected",
                "Your volunteer verification was rejected: " + reason.trim(),
                "VOLUNTEER_PROFILE",
                saved.getId()
        );
        return VolunteerProfileResponse.from(saved);
    }
}
