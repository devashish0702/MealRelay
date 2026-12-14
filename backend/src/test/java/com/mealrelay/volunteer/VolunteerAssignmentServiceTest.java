package com.mealrelay.volunteer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mealrelay.claim.entity.Claim;
import com.mealrelay.claim.enums.ClaimStatus;
import com.mealrelay.claim.repository.ClaimRepository;
import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.common.exception.AccountNotVerifiedException;
import com.mealrelay.common.exception.DuplicateResourceException;
import com.mealrelay.common.exception.ForbiddenActionException;
import com.mealrelay.common.exception.InvalidStateTransitionException;
import com.mealrelay.delivery.entity.Delivery;
import com.mealrelay.delivery.enums.DeliveryStatus;
import com.mealrelay.delivery.repository.DeliveryRepository;
import com.mealrelay.donation.entity.Donation;
import com.mealrelay.donation.enums.DonationStatus;
import com.mealrelay.donation.enums.QuantityUnit;
import com.mealrelay.notification.service.AuditLogService;
import com.mealrelay.notification.service.NotificationService;
import com.mealrelay.organization.entity.Organization;
import com.mealrelay.organization.enums.OrganizationType;
import com.mealrelay.organization.service.OrganizationAccessService;
import com.mealrelay.user.entity.User;
import com.mealrelay.user.enums.AccountStatus;
import com.mealrelay.user.enums.UserRole;
import com.mealrelay.user.repository.UserRepository;
import com.mealrelay.volunteer.dto.VolunteerAssignmentResponse;
import com.mealrelay.volunteer.entity.VolunteerAssignment;
import com.mealrelay.volunteer.entity.VolunteerProfile;
import com.mealrelay.volunteer.enums.AssignmentMode;
import com.mealrelay.volunteer.enums.AssignmentStatus;
import com.mealrelay.volunteer.enums.AvailabilityStatus;
import com.mealrelay.volunteer.repository.VolunteerAssignmentRepository;
import com.mealrelay.volunteer.repository.VolunteerProfileRepository;
import com.mealrelay.volunteer.service.VolunteerAssignmentService;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class VolunteerAssignmentServiceTest {

    @Mock private VolunteerAssignmentRepository volunteerAssignmentRepository;
    @Mock private VolunteerProfileRepository volunteerProfileRepository;
    @Mock private ClaimRepository claimRepository;
    @Mock private DeliveryRepository deliveryRepository;
    @Mock private UserRepository userRepository;
    @Mock private OrganizationAccessService organizationAccessService;
    @Mock private AuditLogService auditLogService;
    @Mock private NotificationService notificationService;

    @InjectMocks
    private VolunteerAssignmentService volunteerAssignmentService;

    @Test
    void shouldSelfAcceptOpenValidClaimAndGenerateOtpsOnDelivery() {
        UUID volUserId = UUID.randomUUID();
        VolunteerProfile profile = buildVolunteer(volUserId, VerificationStatus.VERIFIED, AvailabilityStatus.AVAILABLE);
        Claim claim = buildClaim(ClaimStatus.CLAIMED, DonationStatus.FULLY_CLAIMED, Instant.now().plus(4, ChronoUnit.HOURS));
        Delivery delivery = buildDelivery(claim, DeliveryStatus.PENDING_ASSIGNMENT);
        delivery.setPickupOtpAttempts(2);
        delivery.setDeliveryOtpAttempts(3);

        when(volunteerAssignmentRepository.findByIdForUpdate(claim.getId())).thenReturn(Optional.empty());
        when(claimRepository.findByIdForUpdate(claim.getId())).thenReturn(Optional.of(claim));
        when(volunteerProfileRepository.findByUserIdForUpdate(volUserId)).thenReturn(Optional.of(profile));
        when(volunteerAssignmentRepository.existsByVolunteerUserIdAndStatusIn(any(), any())).thenReturn(false);
        when(volunteerAssignmentRepository.findByClaimIdAndStatusIn(any(), any())).thenReturn(Optional.empty());
        when(deliveryRepository.findByClaimId(claim.getId())).thenReturn(Optional.of(delivery));
        when(volunteerAssignmentRepository.save(any())).thenAnswer(inv -> {
            VolunteerAssignment a = inv.getArgument(0);
            a.setId(UUID.randomUUID());
            return a;
        });

        VolunteerAssignmentResponse resp = volunteerAssignmentService.acceptTask(claim.getId(), volUserId);

        assertThat(resp.status()).isEqualTo(AssignmentStatus.ACCEPTED);
        assertThat(resp.assignmentMode()).isEqualTo(AssignmentMode.SELF_ACCEPTED);
        assertThat(resp.deliveryStatus()).isEqualTo(DeliveryStatus.ASSIGNED);
        assertThat(claim.getStatus()).isEqualTo(ClaimStatus.VOLUNTEER_ASSIGNED);
        assertThat(profile.getAvailabilityStatus()).isEqualTo(AvailabilityStatus.BUSY);
        assertThat(delivery.getPickupOtpHash()).isNull();
        assertThat(delivery.getDeliveryOtpHash()).isNull();
        assertThat(delivery.getPickupOtpAttempts()).isEqualTo(2);
        assertThat(delivery.getDeliveryOtpAttempts()).isEqualTo(3);
    }

    @Test
    void shouldRejectClaimNotInClaimedStatusOrExpiredDonation() {
        UUID volUserId = UUID.randomUUID();
        VolunteerProfile profile = buildVolunteer(volUserId, VerificationStatus.VERIFIED, AvailabilityStatus.AVAILABLE);

        Claim pendingApproval = buildClaim(ClaimStatus.PENDING_APPROVAL, DonationStatus.AVAILABLE, Instant.now().plus(3, ChronoUnit.HOURS));
        when(volunteerAssignmentRepository.findByIdForUpdate(pendingApproval.getId())).thenReturn(Optional.empty());
        when(claimRepository.findByIdForUpdate(pendingApproval.getId())).thenReturn(Optional.of(pendingApproval));
        when(volunteerProfileRepository.findByUserIdForUpdate(volUserId)).thenReturn(Optional.of(profile));
        when(volunteerAssignmentRepository.existsByVolunteerUserIdAndStatusIn(any(), any())).thenReturn(false);

        assertThatThrownBy(() -> volunteerAssignmentService.acceptTask(pendingApproval.getId(), volUserId))
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessageContaining("CLAIMED");

        Claim expiredClaim = buildClaim(ClaimStatus.CLAIMED, DonationStatus.AVAILABLE, Instant.now().minus(10, ChronoUnit.MINUTES));
        when(volunteerAssignmentRepository.findByIdForUpdate(expiredClaim.getId())).thenReturn(Optional.empty());
        when(claimRepository.findByIdForUpdate(expiredClaim.getId())).thenReturn(Optional.of(expiredClaim));

        assertThatThrownBy(() -> volunteerAssignmentService.acceptTask(expiredClaim.getId(), volUserId))
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void shouldBlockOfflineOrUnverifiedOrDuplicateActiveAssignment() {
        UUID volUserId = UUID.randomUUID();
        Claim claim = buildClaim(ClaimStatus.CLAIMED, DonationStatus.PARTIALLY_CLAIMED, Instant.now().plus(3, ChronoUnit.HOURS));
        when(volunteerAssignmentRepository.findByIdForUpdate(claim.getId())).thenReturn(Optional.empty());
        when(claimRepository.findByIdForUpdate(claim.getId())).thenReturn(Optional.of(claim));

        VolunteerProfile unverified = buildVolunteer(volUserId, VerificationStatus.PENDING, AvailabilityStatus.OFFLINE);
        when(volunteerProfileRepository.findByUserIdForUpdate(volUserId)).thenReturn(Optional.of(unverified));
        assertThatThrownBy(() -> volunteerAssignmentService.acceptTask(claim.getId(), volUserId))
                .isInstanceOf(AccountNotVerifiedException.class);

        VolunteerProfile offline = buildVolunteer(volUserId, VerificationStatus.VERIFIED, AvailabilityStatus.OFFLINE);
        when(volunteerProfileRepository.findByUserIdForUpdate(volUserId)).thenReturn(Optional.of(offline));
        assertThatThrownBy(() -> volunteerAssignmentService.acceptTask(claim.getId(), volUserId))
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessageContaining("AVAILABLE");

        VolunteerProfile available = buildVolunteer(volUserId, VerificationStatus.VERIFIED, AvailabilityStatus.AVAILABLE);
        when(volunteerProfileRepository.findByUserIdForUpdate(volUserId)).thenReturn(Optional.of(available));
        when(volunteerAssignmentRepository.existsByVolunteerUserIdAndStatusIn(any(), any())).thenReturn(true);
        assertThatThrownBy(() -> volunteerAssignmentService.acceptTask(claim.getId(), volUserId))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void shouldBlockUnauthorizedVolunteerFromRejectingOrReleasingAnotherVolunteersTask() {
        UUID assigneeId = UUID.randomUUID();
        UUID intruderId = UUID.randomUUID();
        Claim claim = buildClaim(ClaimStatus.VOLUNTEER_ASSIGNED, DonationStatus.FULLY_CLAIMED, Instant.now().plus(3, ChronoUnit.HOURS));
        VolunteerAssignment assignment = VolunteerAssignment.builder()
                .id(UUID.randomUUID())
                .claim(claim)
                .volunteerUser(User.builder().id(assigneeId).build())
                .status(AssignmentStatus.ASSIGNED)
                .build();

        when(volunteerAssignmentRepository.findByIdForUpdate(assignment.getId())).thenReturn(Optional.of(assignment));

        assertThatThrownBy(() -> volunteerAssignmentService.rejectAssignment(assignment.getId(), intruderId, "Cannot make it"))
                .isInstanceOf(ForbiddenActionException.class);
    }

    @Test
    void shouldClearOtpsAndReopenClaimOnReleaseBeforePickup() {
        UUID volUserId = UUID.randomUUID();
        VolunteerProfile profile = buildVolunteer(volUserId, VerificationStatus.VERIFIED, AvailabilityStatus.BUSY);
        Claim claim = buildClaim(ClaimStatus.VOLUNTEER_ASSIGNED, DonationStatus.FULLY_CLAIMED, Instant.now().plus(3, ChronoUnit.HOURS));
        Delivery delivery = buildDelivery(claim, DeliveryStatus.ASSIGNED);
        delivery.setPickupOtpHash("hashed-pickup");
        delivery.setDeliveryOtpHash("hashed-delivery");
        delivery.setPickupOtpAttempts(2);
        delivery.setDeliveryOtpAttempts(3);

        VolunteerAssignment assignment = VolunteerAssignment.builder()
                .id(UUID.randomUUID())
                .claim(claim)
                .volunteerUser(profile.getUser())
                .assignmentMode(AssignmentMode.SELF_ACCEPTED)
                .status(AssignmentStatus.ACCEPTED)
                .build();
        delivery.setActiveAssignment(assignment);
        delivery.setVolunteerUser(profile.getUser());

        when(volunteerAssignmentRepository.findByIdForUpdate(assignment.getId())).thenReturn(Optional.of(assignment));
        when(volunteerProfileRepository.findByUserIdForUpdate(volUserId)).thenReturn(Optional.of(profile));
        when(claimRepository.findByIdForUpdate(claim.getId())).thenReturn(Optional.of(claim));
        when(deliveryRepository.findByClaimId(claim.getId())).thenReturn(Optional.of(delivery));
        when(volunteerAssignmentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(deliveryRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        VolunteerAssignmentResponse resp = volunteerAssignmentService.releaseAssignment(assignment.getId(), volUserId, "Bike punctured");

        assertThat(resp.status()).isEqualTo(AssignmentStatus.RELEASED);
        assertThat(claim.getStatus()).isEqualTo(ClaimStatus.CLAIMED);
        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.PENDING_ASSIGNMENT);
        assertThat(delivery.getPickupOtpHash()).isNull();
        assertThat(delivery.getDeliveryOtpHash()).isNull();
        assertThat(delivery.getPickupOtpExpiresAt()).isNull();
        assertThat(delivery.getDeliveryOtpExpiresAt()).isNull();
        assertThat(delivery.getPickupOtpAttempts()).isEqualTo(2);
        assertThat(delivery.getDeliveryOtpAttempts()).isEqualTo(3);
        assertThat(delivery.getActiveAssignment()).isNull();
        assertThat(profile.getAvailabilityStatus()).isEqualTo(AvailabilityStatus.AVAILABLE);
        verify(claimRepository).save(claim);
    }

    private VolunteerProfile buildVolunteer(UUID userId, VerificationStatus ver, AvailabilityStatus avail) {
        User u = User.builder()
                .id(userId)
                .email("vol-" + userId + "@test.com")
                .fullName("Vol")
                .role(UserRole.VOLUNTEER)
                .accountStatus(AccountStatus.ACTIVE)
                .build();
        return VolunteerProfile.builder()
                .id(UUID.randomUUID())
                .user(u)
                .city("Pune")
                .pincode("411001")
                .verificationStatus(ver)
                .availabilityStatus(avail)
                .build();
    }

    private Claim buildClaim(ClaimStatus status, DonationStatus donationStatus, Instant expiryAt) {
        Organization providerOrg = Organization.builder().id(UUID.randomUUID()).name("Kitchen").organizationType(OrganizationType.PROVIDER).build();
        Organization ngoOrg = Organization.builder().id(UUID.randomUUID()).name("Shelter").address("22 FC Rd").organizationType(OrganizationType.NGO).build();
        User providerUser = User.builder().id(UUID.randomUUID()).build();
        User ngoUser = User.builder().id(UUID.randomUUID()).build();
        Donation donation = Donation.builder()
                .id(UUID.randomUUID())
                .providerOrg(providerOrg)
                .createdByUser(providerUser)
                .foodName("Meals")
                .quantityUnit(QuantityUnit.SERVINGS)
                .pickupAddress("10 MG Rd")
                .pickupDeadline(expiryAt.minus(1, ChronoUnit.HOURS))
                .expiryAt(expiryAt)
                .status(donationStatus)
                .build();
        return Claim.builder()
                .id(UUID.randomUUID())
                .donation(donation)
                .ngoOrg(ngoOrg)
                .claimedByUser(ngoUser)
                .claimedQuantity(20)
                .status(status)
                .build();
    }

    private Delivery buildDelivery(Claim claim, DeliveryStatus status) {
        return Delivery.builder()
                .id(UUID.randomUUID())
                .claim(claim)
                .status(status)
                .build();
    }
}
