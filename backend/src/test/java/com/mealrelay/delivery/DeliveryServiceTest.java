package com.mealrelay.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mealrelay.claim.entity.Claim;
import com.mealrelay.claim.enums.ClaimStatus;
import com.mealrelay.claim.repository.ClaimRepository;
import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.common.exception.ForbiddenActionException;
import com.mealrelay.common.exception.InvalidOtpException;
import com.mealrelay.common.exception.InvalidStateTransitionException;
import com.mealrelay.common.exception.MealRelayException;
import com.mealrelay.common.security.OtpService;
import com.mealrelay.delivery.dto.DeliverRequest;
import com.mealrelay.delivery.dto.DeliveryResponse;
import com.mealrelay.delivery.dto.IssuedOtpResponse;
import com.mealrelay.delivery.dto.PickupOtpRequest;
import com.mealrelay.delivery.dto.VerifyDeliveryRequest;
import com.mealrelay.delivery.entity.Delivery;
import com.mealrelay.delivery.enums.DeliveryStatus;
import com.mealrelay.delivery.repository.DeliveryRepository;
import com.mealrelay.delivery.service.DeliveryService;
import com.mealrelay.donation.entity.Donation;
import com.mealrelay.donation.enums.DonationStatus;
import com.mealrelay.donation.enums.QuantityUnit;
import com.mealrelay.donation.repository.DonationRepository;
import com.mealrelay.notification.service.AuditLogService;
import com.mealrelay.notification.service.NotificationService;
import com.mealrelay.organization.entity.Organization;
import com.mealrelay.organization.enums.OrganizationType;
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
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@ExtendWith(MockitoExtension.class)
class DeliveryServiceTest {

    @Mock private DeliveryRepository deliveryRepository;
    @Mock private ClaimRepository claimRepository;
    @Mock private DonationRepository donationRepository;
    @Mock private VolunteerAssignmentRepository volunteerAssignmentRepository;
    @Mock private VolunteerProfileRepository volunteerProfileRepository;
    @Mock private OrganizationMemberRepository organizationMemberRepository;
    @Mock private OrganizationAccessService organizationAccessService;
    @Mock private UserRepository userRepository;
    @Mock private AuditLogService auditLogService;
    @Mock private NotificationService notificationService;

    private OtpService otpService;
    private DeliveryService deliveryService;

    @BeforeEach
    void setUp() {
        otpService = new OtpService(new BCryptPasswordEncoder());
        deliveryService = new DeliveryService(
                deliveryRepository,
                claimRepository,
                donationRepository,
                volunteerAssignmentRepository,
                volunteerProfileRepository,
                organizationMemberRepository,
                organizationAccessService,
                userRepository,
                otpService,
                auditLogService,
                notificationService
        );
    }

    @Test
    void shouldIssueHashedPickupOtpAndVerifyPickupTransitioningClaimAndAssignment() {
        TestGraph g = buildGraph(DeliveryStatus.ASSIGNED, ClaimStatus.VOLUNTEER_ASSIGNED, DonationStatus.FULLY_CLAIMED, 0);
        when(deliveryRepository.findByIdForUpdate(g.delivery.getId())).thenReturn(Optional.of(g.delivery));
        when(claimRepository.findByIdForUpdate(g.claim.getId())).thenReturn(Optional.of(g.claim));
        when(userRepository.findByIdAndDeletedAtIsNull(g.providerUser.getId())).thenReturn(Optional.of(g.providerUser));
        when(volunteerProfileRepository.findByUserIdForUpdate(g.volunteerUser.getId())).thenReturn(Optional.of(g.volunteerProfile));
        when(deliveryRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        IssuedOtpResponse issued = deliveryService.issuePickupOtp(g.delivery.getId(), g.providerUser.getId(), UserRole.PROVIDER);
        assertThat(issued.otp()).matches("\\d{6}");
        assertThat(g.delivery.getPickupOtpHash()).isNotEqualTo(issued.otp());
        assertThat(otpService.matches(issued.otp(), g.delivery.getPickupOtpHash())).isTrue();

        DeliveryResponse pickedUp = deliveryService.verifyPickup(
                g.delivery.getId(), g.volunteerUser.getId(), new PickupOtpRequest(issued.otp(), "Hot containers"));

        assertThat(pickedUp.status()).isEqualTo(DeliveryStatus.PICKED_UP);
        assertThat(pickedUp.pickedUpAt()).isNotNull();
        assertThat(g.claim.getStatus()).isEqualTo(ClaimStatus.PICKED_UP);
        assertThat(g.assignment.getStatus()).isEqualTo(AssignmentStatus.IN_PROGRESS);
        assertThat(g.delivery.getPickupOtpHash()).isNull();
    }

    @Test
    void shouldIncrementAttemptsAndLockAfterFiveFailedOtps() {
        TestGraph g = buildGraph(DeliveryStatus.ASSIGNED, ClaimStatus.VOLUNTEER_ASSIGNED, DonationStatus.FULLY_CLAIMED, 0);
        g.delivery.setPickupOtpHash(otpService.hashOtp("111222"));
        g.delivery.setPickupOtpExpiresAt(Instant.now().plus(30, ChronoUnit.MINUTES));

        when(deliveryRepository.findByIdForUpdate(g.delivery.getId())).thenReturn(Optional.of(g.delivery));
        when(claimRepository.findByIdForUpdate(g.claim.getId())).thenReturn(Optional.of(g.claim));
        when(volunteerProfileRepository.findByUserIdForUpdate(g.volunteerUser.getId())).thenReturn(Optional.of(g.volunteerProfile));
        when(deliveryRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        for (int attempt = 1; attempt <= 5; attempt++) {
            int remaining = 5 - attempt;
            assertThatThrownBy(() -> deliveryService.verifyPickup(
                    g.delivery.getId(), g.volunteerUser.getId(), new PickupOtpRequest("999999", null)))
                    .isInstanceOf(InvalidOtpException.class)
                    .hasMessageContaining(remaining + " attempts remaining");
        }
        assertThat(g.delivery.getPickupOtpAttempts()).isEqualTo(5);

        // Even with the right OTP, attempt #6 is locked with 409 OTP_LOCKED
        assertThatThrownBy(() -> deliveryService.verifyPickup(
                g.delivery.getId(), g.volunteerUser.getId(), new PickupOtpRequest("111222", null)))
                .isInstanceOf(MealRelayException.class)
                .extracting("errorCode")
                .isEqualTo("OTP_LOCKED");
    }

    @Test
    void shouldPreservePickupAttemptBudgetWhenOtpIsRegenerated() {
        TestGraph g = buildGraph(DeliveryStatus.ASSIGNED, ClaimStatus.VOLUNTEER_ASSIGNED, DonationStatus.FULLY_CLAIMED, 0);
        g.delivery.setPickupOtpAttempts(4);

        when(deliveryRepository.findByIdForUpdate(g.delivery.getId())).thenReturn(Optional.of(g.delivery));
        when(claimRepository.findByIdForUpdate(g.claim.getId())).thenReturn(Optional.of(g.claim));
        when(userRepository.findByIdAndDeletedAtIsNull(g.providerUser.getId())).thenReturn(Optional.of(g.providerUser));
        when(volunteerProfileRepository.findByUserIdForUpdate(g.volunteerUser.getId())).thenReturn(Optional.of(g.volunteerProfile));
        when(deliveryRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        deliveryService.issuePickupOtp(g.delivery.getId(), g.providerUser.getId(), UserRole.PROVIDER);
        assertThat(g.delivery.getPickupOtpAttempts()).isEqualTo(4);

        assertThatThrownBy(() -> deliveryService.verifyPickup(
                g.delivery.getId(), g.volunteerUser.getId(), new PickupOtpRequest("not-the-otp", null)))
                .isInstanceOf(InvalidOtpException.class);
        assertThat(g.delivery.getPickupOtpAttempts()).isEqualTo(5);

        assertThatThrownBy(() -> deliveryService.issuePickupOtp(
                g.delivery.getId(), g.providerUser.getId(), UserRole.PROVIDER))
                .isInstanceOf(MealRelayException.class)
                .extracting("errorCode")
                .isEqualTo("OTP_LOCKED");
    }

    @Test
    void shouldPreserveDeliveryAttemptBudgetWhenOtpIsRegenerated() {
        TestGraph g = buildGraph(DeliveryStatus.DELIVERED, ClaimStatus.DELIVERED, DonationStatus.FULLY_CLAIMED, 0);
        g.delivery.setDeliveryOtpAttempts(3);

        when(deliveryRepository.findByIdForUpdate(g.delivery.getId())).thenReturn(Optional.of(g.delivery));
        when(userRepository.findByIdAndDeletedAtIsNull(g.ngoUser.getId())).thenReturn(Optional.of(g.ngoUser));
        when(deliveryRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        deliveryService.issueDeliveryOtp(g.delivery.getId(), g.ngoUser.getId(), UserRole.NGO);

        assertThat(g.delivery.getDeliveryOtpAttempts()).isEqualTo(3);
    }

    @Test
    void shouldRejectExpiredOtpAndNonAssignedVolunteer() {
        TestGraph g = buildGraph(DeliveryStatus.ASSIGNED, ClaimStatus.VOLUNTEER_ASSIGNED, DonationStatus.FULLY_CLAIMED, 0);
        g.delivery.setPickupOtpHash(otpService.hashOtp("123456"));
        g.delivery.setPickupOtpExpiresAt(Instant.now().minus(1, ChronoUnit.MINUTES));

        when(deliveryRepository.findByIdForUpdate(g.delivery.getId())).thenReturn(Optional.of(g.delivery));
        when(claimRepository.findByIdForUpdate(g.claim.getId())).thenReturn(Optional.of(g.claim));
        when(volunteerProfileRepository.findByUserIdForUpdate(g.volunteerUser.getId())).thenReturn(Optional.of(g.volunteerProfile));

        UUID wrongVolunteerId = UUID.randomUUID();
        assertThatThrownBy(() -> deliveryService.verifyPickup(
                g.delivery.getId(), wrongVolunteerId, new PickupOtpRequest("123456", null)))
                .isInstanceOf(ForbiddenActionException.class);

        assertThatThrownBy(() -> deliveryService.verifyPickup(
                g.delivery.getId(), g.volunteerUser.getId(), new PickupOtpRequest("123456", null)))
                .isInstanceOf(MealRelayException.class)
                .extracting("errorCode")
                .isEqualTo("OTP_EXPIRED");
    }

    @Test
    void shouldRejectExpiredDeliveryOtp() {
        TestGraph g = buildGraph(DeliveryStatus.DELIVERED, ClaimStatus.DELIVERED, DonationStatus.FULLY_CLAIMED, 0);
        g.delivery.setDeliveryOtpHash(otpService.hashOtp("123456"));
        g.delivery.setDeliveryOtpExpiresAt(Instant.now().minus(1, ChronoUnit.MINUTES));

        when(deliveryRepository.findByIdForUpdate(g.delivery.getId())).thenReturn(Optional.of(g.delivery));
        when(claimRepository.findByIdForUpdate(g.claim.getId())).thenReturn(Optional.of(g.claim));
        when(donationRepository.findByIdForUpdate(g.donation.getId())).thenReturn(Optional.of(g.donation));

        assertThatThrownBy(() -> deliveryService.verifyDelivery(
                g.delivery.getId(),
                g.ngoUser.getId(),
                UserRole.NGO,
                new VerifyDeliveryRequest("123456", null)
        ))
                .isInstanceOf(MealRelayException.class)
                .extracting("errorCode")
                .isEqualTo("OTP_EXPIRED");
    }

    @Test
    void shouldCompleteParentDonationOnlyWhenAllClaimsVerifiedAndAvailableQuantityZero() {
        TestGraph g = buildGraph(DeliveryStatus.DELIVERED, ClaimStatus.DELIVERED, DonationStatus.FULLY_CLAIMED, 0);
        g.delivery.setDeliveredAt(Instant.now());
        String rawDeliveryOtp = "654321";
        g.delivery.setDeliveryOtpHash(otpService.hashOtp(rawDeliveryOtp));
        g.delivery.setDeliveryOtpExpiresAt(Instant.now().plus(30, ChronoUnit.MINUTES));

        when(deliveryRepository.findByIdForUpdate(g.delivery.getId())).thenReturn(Optional.of(g.delivery));
        when(claimRepository.findByIdForUpdate(g.claim.getId())).thenReturn(Optional.of(g.claim));
        when(donationRepository.findByIdForUpdate(g.donation.getId())).thenReturn(Optional.of(g.donation));
        when(userRepository.findByIdAndDeletedAtIsNull(g.ngoUser.getId())).thenReturn(Optional.of(g.ngoUser));
        when(volunteerProfileRepository.findByUserIdForUpdate(g.volunteerUser.getId())).thenReturn(Optional.of(g.volunteerProfile));
        when(claimRepository.findByDonationId(g.donation.getId())).thenReturn(List.of(g.claim));
        when(deliveryRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(claimRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        DeliveryResponse verified = deliveryService.verifyDelivery(
                g.delivery.getId(), g.ngoUser.getId(), UserRole.NGO, new VerifyDeliveryRequest(rawDeliveryOtp, "Received fresh"));

        assertThat(verified.status()).isEqualTo(DeliveryStatus.VERIFIED);
        assertThat(verified.verifiedAt()).isNotNull();
        assertThat(g.claim.getStatus()).isEqualTo(ClaimStatus.VERIFIED);
        assertThat(g.assignment.getStatus()).isEqualTo(AssignmentStatus.COMPLETED);
        assertThat(g.volunteerProfile.getAvailabilityStatus()).isEqualTo(AvailabilityStatus.AVAILABLE);
        assertThat(g.volunteerProfile.getCompletedDeliveriesCount()).isEqualTo(1);
        assertThat(g.donation.getStatus()).isEqualTo(DonationStatus.COMPLETED);
        verify(donationRepository).save(g.donation);

        // Repeated verification on VERIFIED delivery is rejected
        assertThatThrownBy(() -> deliveryService.verifyDelivery(
                g.delivery.getId(), g.ngoUser.getId(), UserRole.NGO, new VerifyDeliveryRequest(rawDeliveryOtp, null)))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void shouldRejectDeliverWhenNotPickedUpYet() {
        TestGraph g = buildGraph(DeliveryStatus.ASSIGNED, ClaimStatus.VOLUNTEER_ASSIGNED, DonationStatus.FULLY_CLAIMED, 0);
        when(deliveryRepository.findByIdForUpdate(g.delivery.getId())).thenReturn(Optional.of(g.delivery));
        when(volunteerProfileRepository.findByUserIdForUpdate(g.volunteerUser.getId())).thenReturn(Optional.of(g.volunteerProfile));

        assertThatThrownBy(() -> deliveryService.markDelivered(
                g.delivery.getId(), g.volunteerUser.getId(), new DeliverRequest("Arrived")))
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessageContaining("PICKED_UP");
    }

    private TestGraph buildGraph(
            DeliveryStatus deliveryStatus,
            ClaimStatus claimStatus,
            DonationStatus donationStatus,
            int availableQty
    ) {
        User providerUser = User.builder().id(UUID.randomUUID()).fullName("Chef").role(UserRole.PROVIDER).accountStatus(AccountStatus.ACTIVE).build();
        User ngoUser = User.builder().id(UUID.randomUUID()).fullName("Shelter Lead").role(UserRole.NGO).accountStatus(AccountStatus.ACTIVE).build();
        User volunteerUser = User.builder().id(UUID.randomUUID()).fullName("Rider").role(UserRole.VOLUNTEER).accountStatus(AccountStatus.ACTIVE).build();

        Organization providerOrg = Organization.builder().id(UUID.randomUUID()).name("Kitchen").organizationType(OrganizationType.PROVIDER).verificationStatus(VerificationStatus.VERIFIED).build();
        Organization ngoOrg = Organization.builder().id(UUID.randomUUID()).name("Shelter").address("22 FC Rd").organizationType(OrganizationType.NGO).verificationStatus(VerificationStatus.VERIFIED).build();

        VolunteerProfile vp = VolunteerProfile.builder()
                .id(UUID.randomUUID())
                .user(volunteerUser)
                .verificationStatus(VerificationStatus.VERIFIED)
                .availabilityStatus(AvailabilityStatus.BUSY)
                .completedDeliveriesCount(0)
                .build();

        Donation donation = Donation.builder()
                .id(UUID.randomUUID())
                .providerOrg(providerOrg)
                .createdByUser(providerUser)
                .foodName("Biryani")
                .totalQuantity(50)
                .availableQuantity(availableQty)
                .quantityUnit(QuantityUnit.SERVINGS)
                .pickupAddress("10 MG Rd")
                .expiryAt(Instant.now().plus(5, ChronoUnit.HOURS))
                .status(donationStatus)
                .build();

        Claim claim = Claim.builder()
                .id(UUID.randomUUID())
                .donation(donation)
                .ngoOrg(ngoOrg)
                .claimedByUser(ngoUser)
                .claimedQuantity(50 - availableQty)
                .status(claimStatus)
                .build();

        VolunteerAssignment assignment = VolunteerAssignment.builder()
                .id(UUID.randomUUID())
                .claim(claim)
                .volunteerUser(volunteerUser)
                .status(deliveryStatus == DeliveryStatus.ASSIGNED ? AssignmentStatus.ACCEPTED : AssignmentStatus.IN_PROGRESS)
                .build();

        Delivery delivery = Delivery.builder()
                .id(UUID.randomUUID())
                .claim(claim)
                .activeAssignment(assignment)
                .volunteerUser(volunteerUser)
                .status(deliveryStatus)
                .pickupOtpAttempts(0)
                .deliveryOtpAttempts(0)
                .build();

        return new TestGraph(providerUser, ngoUser, volunteerUser, vp, donation, claim, assignment, delivery);
    }

    private record TestGraph(
            User providerUser,
            User ngoUser,
            User volunteerUser,
            VolunteerProfile volunteerProfile,
            Donation donation,
            Claim claim,
            VolunteerAssignment assignment,
            Delivery delivery
    ) {
    }
}
