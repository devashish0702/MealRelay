package com.mealrelay.claim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mealrelay.claim.dto.ClaimResponse;
import com.mealrelay.claim.dto.CreateClaimRequest;
import com.mealrelay.claim.entity.Claim;
import com.mealrelay.claim.enums.ClaimStatus;
import com.mealrelay.claim.repository.ClaimRepository;
import com.mealrelay.claim.service.ClaimService;
import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.common.exception.InsufficientQuantityException;
import com.mealrelay.common.exception.InvalidStateTransitionException;
import com.mealrelay.delivery.entity.Delivery;
import com.mealrelay.delivery.enums.DeliveryStatus;
import com.mealrelay.delivery.repository.DeliveryRepository;
import com.mealrelay.donation.entity.Donation;
import com.mealrelay.donation.enums.ClaimApprovalPolicy;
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
import com.mealrelay.user.enums.UserRole;
import com.mealrelay.user.repository.UserRepository;
import com.mealrelay.volunteer.repository.VolunteerAssignmentRepository;
import com.mealrelay.volunteer.repository.VolunteerProfileRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ClaimServiceTest {

    @Mock private ClaimRepository claimRepository;
    @Mock private DonationRepository donationRepository;
    @Mock private DeliveryRepository deliveryRepository;
    @Mock private VolunteerAssignmentRepository volunteerAssignmentRepository;
    @Mock private VolunteerProfileRepository volunteerProfileRepository;
    @Mock private OrganizationMemberRepository organizationMemberRepository;
    @Mock private OrganizationAccessService organizationAccessService;
    @Mock private UserRepository userRepository;
    @Mock private AuditLogService auditLogService;
    @Mock private NotificationService notificationService;

    @InjectMocks
    private ClaimService claimService;

    @Test
    void shouldRejectClaimWhenRequestedQuantityExceedsAvailable() {
        UUID donationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID ngoOrgId = UUID.randomUUID();
        Instant now = Instant.now();

        User ngoUser = User.builder().id(userId).role(UserRole.NGO).build();
        Organization ngoOrg = Organization.builder()
                .id(ngoOrgId)
                .organizationType(OrganizationType.NGO)
                .verificationStatus(VerificationStatus.VERIFIED)
                .build();
        Donation donation = Donation.builder()
                .id(donationId)
                .totalQuantity(50)
                .availableQuantity(15)
                .status(DonationStatus.PARTIALLY_CLAIMED)
                .pickupDeadline(now.plus(2, ChronoUnit.HOURS))
                .expiryAt(now.plus(4, ChronoUnit.HOURS))
                .build();

        when(userRepository.findByIdAndDeletedAtIsNull(userId)).thenReturn(Optional.of(ngoUser));
        when(organizationAccessService.requireVerifiedNgo(ngoOrgId, userId)).thenReturn(ngoOrg);
        when(donationRepository.findByIdForUpdate(donationId)).thenReturn(Optional.of(donation));

        assertThatThrownBy(() -> claimService.createClaim(donationId, userId, new CreateClaimRequest(ngoOrgId, 20, null)))
                .isInstanceOf(InsufficientQuantityException.class)
                .hasMessageContaining("exceeds available quantity (15)");

        verify(claimRepository, never()).save(any());
    }

    @Test
    void shouldRejectClaimOnExpiredOrCancelledDonation() {
        UUID donationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID ngoOrgId = UUID.randomUUID();
        Instant now = Instant.now();

        User ngoUser = User.builder().id(userId).role(UserRole.NGO).build();
        Organization ngoOrg = Organization.builder().id(ngoOrgId).build();
        Donation expiredDonation = Donation.builder()
                .id(donationId)
                .totalQuantity(50)
                .availableQuantity(50)
                .status(DonationStatus.AVAILABLE)
                .pickupDeadline(now.minus(1, ChronoUnit.HOURS))
                .expiryAt(now.minus(10, ChronoUnit.MINUTES))
                .build();

        when(userRepository.findByIdAndDeletedAtIsNull(userId)).thenReturn(Optional.of(ngoUser));
        when(organizationAccessService.requireVerifiedNgo(ngoOrgId, userId)).thenReturn(ngoOrg);
        when(donationRepository.findByIdForUpdate(donationId)).thenReturn(Optional.of(expiredDonation));

        assertThatThrownBy(() -> claimService.createClaim(donationId, userId, new CreateClaimRequest(ngoOrgId, 10, null)))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void shouldNotRestoreQuantityWhenCancellingClaimOnAlreadyExpiredDonation() {
        UUID claimId = UUID.randomUUID();
        UUID donationId = UUID.randomUUID();
        UUID ngoOrgId = UUID.randomUUID();
        UUID ngoUserId = UUID.randomUUID();
        Instant past = Instant.now().minus(30, ChronoUnit.MINUTES);

        User ngoUser = User.builder().id(ngoUserId).role(UserRole.NGO).build();
        User providerUser = User.builder().id(UUID.randomUUID()).role(UserRole.PROVIDER).build();
        Organization providerOrg = Organization.builder().id(UUID.randomUUID()).name("Hotel").build();
        Organization ngoOrg = Organization.builder().id(ngoOrgId).name("Shelter").build();

        Donation expiredDonation = Donation.builder()
                .id(donationId)
                .providerOrg(providerOrg)
                .createdByUser(providerUser)
                .foodName("Salad")
                .totalQuantity(50)
                .availableQuantity(30)
                .quantityUnit(QuantityUnit.SERVINGS)
                .expiryAt(past)
                .status(DonationStatus.EXPIRED)
                .build();

        Claim claim = Claim.builder()
                .id(claimId)
                .donation(expiredDonation)
                .ngoOrg(ngoOrg)
                .claimedByUser(ngoUser)
                .claimedQuantity(20)
                .status(ClaimStatus.CLAIMED)
                .build();

        when(claimRepository.findByIdForUpdate(claimId)).thenReturn(Optional.of(claim));
        when(donationRepository.findByIdForUpdate(donationId)).thenReturn(Optional.of(expiredDonation));
        when(userRepository.findByIdAndDeletedAtIsNull(ngoUserId)).thenReturn(Optional.of(ngoUser));
        when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> inv.getArgument(0));
        when(deliveryRepository.findByClaimId(claimId)).thenReturn(Optional.empty());
        when(volunteerAssignmentRepository.findByClaimIdAndStatusIn(any(), any())).thenReturn(Optional.empty());

        ClaimResponse response = claimService.cancelClaim(claimId, ngoUserId, UserRole.NGO, "Expired");

        assertThat(response.status()).isEqualTo(ClaimStatus.CANCELLED);
        assertThat(expiredDonation.getAvailableQuantity()).isEqualTo(30); // Not restored to expired donation
        assertThat(expiredDonation.getStatus()).isEqualTo(DonationStatus.EXPIRED);
    }

    @Test
    void shouldRejectCancellingPickedUpClaim() {
        UUID claimId = UUID.randomUUID();
        UUID donationId = UUID.randomUUID();
        UUID ngoOrgId = UUID.randomUUID();
        UUID ngoUserId = UUID.randomUUID();

        Donation donation = Donation.builder().id(donationId).build();
        Organization ngoOrg = Organization.builder().id(ngoOrgId).build();
        Claim pickedUp = Claim.builder()
                .id(claimId)
                .donation(donation)
                .ngoOrg(ngoOrg)
                .status(ClaimStatus.PICKED_UP)
                .build();

        when(claimRepository.findByIdForUpdate(claimId)).thenReturn(Optional.of(pickedUp));
        when(donationRepository.findByIdForUpdate(donationId)).thenReturn(Optional.of(donation));

        assertThatThrownBy(() -> claimService.cancelClaim(claimId, ngoUserId, UserRole.NGO, "Too late"))
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessageContaining("PICKED_UP");
    }

    @Test
    void shouldHoldDeliveryCreationUntilProviderApprovesWhenApprovalRequired() {
        UUID donationId = UUID.randomUUID();
        UUID ngoUserId = UUID.randomUUID();
        UUID ngoOrgId = UUID.randomUUID();
        Instant now = Instant.now();

        User ngoUser = User.builder().id(ngoUserId).role(UserRole.NGO).build();
        User provUser = User.builder().id(UUID.randomUUID()).role(UserRole.PROVIDER).build();
        Organization providerOrg = Organization.builder().id(UUID.randomUUID()).name("Hotel").build();
        Organization ngoOrg = Organization.builder().id(ngoOrgId).name("Shelter").build();

        Donation donation = Donation.builder()
                .id(donationId)
                .providerOrg(providerOrg)
                .createdByUser(provUser)
                .foodName("Meals")
                .totalQuantity(50)
                .availableQuantity(50)
                .quantityUnit(QuantityUnit.SERVINGS)
                .pickupDeadline(now.plus(3, ChronoUnit.HOURS))
                .expiryAt(now.plus(5, ChronoUnit.HOURS))
                .approvalPolicy(ClaimApprovalPolicy.PROVIDER_APPROVAL_REQUIRED)
                .status(DonationStatus.AVAILABLE)
                .build();

        when(userRepository.findByIdAndDeletedAtIsNull(ngoUserId)).thenReturn(Optional.of(ngoUser));
        when(organizationAccessService.requireVerifiedNgo(ngoOrgId, ngoUserId)).thenReturn(ngoOrg);
        when(donationRepository.findByIdForUpdate(donationId)).thenReturn(Optional.of(donation));
        when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> {
            Claim c = inv.getArgument(0);
            c.setId(UUID.randomUUID());
            return c;
        });

        ClaimResponse response = claimService.createClaim(donationId, ngoUserId, new CreateClaimRequest(ngoOrgId, 20, "Need 20"));

        assertThat(response.status()).isEqualTo(ClaimStatus.PENDING_APPROVAL);
        assertThat(response.deliveryId()).isNull();
        assertThat(response.remainingDonationQuantity()).isEqualTo(30);
        verify(deliveryRepository, never()).save(any(Delivery.class));
    }
}
