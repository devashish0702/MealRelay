package com.mealrelay.donation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mealrelay.claim.entity.Claim;
import com.mealrelay.claim.enums.ClaimStatus;
import com.mealrelay.claim.repository.ClaimRepository;
import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.common.exception.BusinessRuleException;
import com.mealrelay.common.exception.InvalidStateTransitionException;
import com.mealrelay.delivery.repository.DeliveryRepository;
import com.mealrelay.donation.dto.CreateDonationRequest;
import com.mealrelay.donation.dto.DonationResponse;
import com.mealrelay.donation.dto.UpdateDonationRequest;
import com.mealrelay.donation.entity.Donation;
import com.mealrelay.donation.enums.DietaryType;
import com.mealrelay.donation.enums.DonationStatus;
import com.mealrelay.donation.enums.FoodCategory;
import com.mealrelay.donation.enums.QuantityUnit;
import com.mealrelay.donation.repository.DonationRepository;
import com.mealrelay.donation.service.DonationService;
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
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DonationServiceTest {

    @Mock private DonationRepository donationRepository;
    @Mock private OrganizationMemberRepository organizationMemberRepository;
    @Mock private OrganizationAccessService organizationAccessService;
    @Mock private UserRepository userRepository;
    @Mock private ClaimRepository claimRepository;
    @Mock private DeliveryRepository deliveryRepository;
    @Mock private VolunteerAssignmentRepository volunteerAssignmentRepository;
    @Mock private VolunteerProfileRepository volunteerProfileRepository;
    @Mock private AuditLogService auditLogService;
    @Mock private NotificationService notificationService;

    @InjectMocks
    private DonationService donationService;

    @Test
    void shouldRejectCookedMealWithoutPreparedAtOrOlderThan12Hours() {
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        User user = User.builder().id(userId).role(UserRole.PROVIDER).build();
        Organization org = Organization.builder()
                .id(orgId)
                .name("Kitchen")
                .organizationType(OrganizationType.PROVIDER)
                .verificationStatus(VerificationStatus.VERIFIED)
                .build();

        when(userRepository.findByIdAndDeletedAtIsNull(userId)).thenReturn(Optional.of(user));
        when(organizationAccessService.requireVerifiedProvider(orgId, userId)).thenReturn(org);

        Instant now = Instant.now();
        CreateDonationRequest missingPreparedAt = new CreateDonationRequest(
                orgId, "Dal Fry", "Fresh", FoodCategory.COOKED_MEAL, DietaryType.VEG,
                50, QuantityUnit.SERVINGS, null, now.plus(4, ChronoUnit.HOURS),
                now.plus(3, ChronoUnit.HOURS), "10 Main St", "Pune", "Maharashtra",
                null, null, null, null, true
        );
        assertThatThrownBy(() -> donationService.createDonation(userId, missingPreparedAt))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Prepared time is required");

        CreateDonationRequest staleMeal = new CreateDonationRequest(
                orgId, "Dal Fry", "Old", FoodCategory.COOKED_MEAL, DietaryType.VEG,
                50, QuantityUnit.SERVINGS, now.minus(13, ChronoUnit.HOURS), now.plus(4, ChronoUnit.HOURS),
                now.plus(3, ChronoUnit.HOURS), "10 Main St", "Pune", "Maharashtra",
                null, null, null, null, true
        );
        assertThatThrownBy(() -> donationService.createDonation(userId, staleMeal))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("12 hours");
    }

    @Test
    void shouldRejectPickupDeadlineAfterExpiryAt() {
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        User user = User.builder().id(userId).role(UserRole.PROVIDER).build();
        Organization org = Organization.builder().id(orgId).name("Bakery").build();

        when(userRepository.findByIdAndDeletedAtIsNull(userId)).thenReturn(Optional.of(user));
        when(organizationAccessService.requireVerifiedProvider(orgId, userId)).thenReturn(org);

        Instant now = Instant.now();
        CreateDonationRequest badWindow = new CreateDonationRequest(
                orgId, "Bread Loaves", "Fresh", FoodCategory.BAKERY, DietaryType.VEG,
                20, QuantityUnit.BOXES, null, now.plus(2, ChronoUnit.HOURS),
                now.plus(4, ChronoUnit.HOURS), "10 Main St", "Pune", "Maharashtra",
                null, null, null, null, true
        );

        assertThatThrownBy(() -> donationService.createDonation(userId, badWindow))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Pickup deadline cannot be later than expiry");
    }

    @Test
    void shouldRejectReducingTotalQuantityBelowClaimedQuantityOnUpdate() {
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        UUID donationId = UUID.randomUUID();
        Instant now = Instant.now();

        Organization org = Organization.builder().id(orgId).name("Hotel").build();
        Donation existing = Donation.builder()
                .id(donationId)
                .providerOrg(org)
                .createdByUser(User.builder().id(userId).build())
                .foodName("Biryani")
                .foodCategory(FoodCategory.COOKED_MEAL)
                .totalQuantity(100)
                .availableQuantity(40) // 60 already claimed
                .quantityUnit(QuantityUnit.SERVINGS)
                .preparedAt(now.minus(1, ChronoUnit.HOURS))
                .pickupDeadline(now.plus(2, ChronoUnit.HOURS))
                .expiryAt(now.plus(4, ChronoUnit.HOURS))
                .status(DonationStatus.PARTIALLY_CLAIMED)
                .build();

        when(donationRepository.findByIdForUpdate(donationId)).thenReturn(Optional.of(existing));
        when(organizationAccessService.requireVerifiedProvider(orgId, userId)).thenReturn(org);
        when(claimRepository.existsByDonationIdAndStatusIn(any(), any())).thenReturn(false);

        UpdateDonationRequest badUpdate = new UpdateDonationRequest(
                "Biryani", null, FoodCategory.COOKED_MEAL, DietaryType.VEG,
                50, // < 60 already claimed
                QuantityUnit.SERVINGS, now.minus(1, ChronoUnit.HOURS),
                now.plus(4, ChronoUnit.HOURS), now.plus(2, ChronoUnit.HOURS),
                "10 Main St", "Pune", "Maharashtra", null, null, null, null, true
        );

        assertThatThrownBy(() -> donationService.updateDonation(donationId, userId, badUpdate))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("below already claimed quantity (60)");
    }

    @Test
    void shouldRecalculateAvailableQuantityAndStatusOnValidUpdate() {
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        UUID donationId = UUID.randomUUID();
        Instant now = Instant.now();

        User actor = User.builder().id(userId).build();
        Organization org = Organization.builder().id(orgId).name("Hotel").build();
        Donation existing = Donation.builder()
                .id(donationId)
                .providerOrg(org)
                .createdByUser(actor)
                .foodName("Biryani")
                .foodCategory(FoodCategory.COOKED_MEAL)
                .totalQuantity(100)
                .availableQuantity(40) // 60 already claimed
                .quantityUnit(QuantityUnit.SERVINGS)
                .preparedAt(now.minus(1, ChronoUnit.HOURS))
                .pickupDeadline(now.plus(2, ChronoUnit.HOURS))
                .expiryAt(now.plus(4, ChronoUnit.HOURS))
                .status(DonationStatus.PARTIALLY_CLAIMED)
                .build();

        when(donationRepository.findByIdForUpdate(donationId)).thenReturn(Optional.of(existing));
        when(organizationAccessService.requireVerifiedProvider(orgId, userId)).thenReturn(org);
        when(claimRepository.existsByDonationIdAndStatusIn(any(), any())).thenReturn(false);
        when(userRepository.findByIdAndDeletedAtIsNull(userId)).thenReturn(Optional.of(actor));
        when(donationRepository.save(any(Donation.class))).thenAnswer(inv -> inv.getArgument(0));

        // Reduce totalQuantity to 60 -> availableQuantity becomes 0 -> FULLY_CLAIMED (never > totalQuantity)
        UpdateDonationRequest req = new UpdateDonationRequest(
                "Biryani Updated", "Packed", FoodCategory.COOKED_MEAL, DietaryType.VEG,
                60, QuantityUnit.SERVINGS, now.minus(1, ChronoUnit.HOURS),
                now.plus(4, ChronoUnit.HOURS), now.plus(2, ChronoUnit.HOURS),
                "10 Main St", "Pune", "Maharashtra", null, null, null, null, true
        );

        DonationResponse response = donationService.updateDonation(donationId, userId, req);
        assertThat(response.totalQuantity()).isEqualTo(60);
        assertThat(response.availableQuantity()).isEqualTo(0);
        assertThat(response.availableQuantity()).isLessThanOrEqualTo(response.totalQuantity());
        assertThat(response.status()).isEqualTo(DonationStatus.FULLY_CLAIMED);
        verify(auditLogService).record(
                "DONATION", donationId, "PARTIALLY_CLAIMED", "FULLY_CLAIMED", actor, "Donation updated by Hotel");
    }

    @Test
    void shouldRejectUpdateOnExpiredDonation() {
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        UUID donationId = UUID.randomUUID();
        Instant now = Instant.now();

        Organization org = Organization.builder().id(orgId).name("Hotel").build();
        Donation expired = Donation.builder()
                .id(donationId)
                .providerOrg(org)
                .expiryAt(now.minus(10, ChronoUnit.MINUTES))
                .status(DonationStatus.AVAILABLE)
                .build();

        when(donationRepository.findByIdForUpdate(donationId)).thenReturn(Optional.of(expired));
        when(organizationAccessService.requireVerifiedProvider(orgId, userId)).thenReturn(org);

        UpdateDonationRequest req = new UpdateDonationRequest(
                "Biryani", null, FoodCategory.COOKED_MEAL, DietaryType.VEG,
                20, QuantityUnit.SERVINGS, now.minus(1, ChronoUnit.HOURS),
                now.plus(4, ChronoUnit.HOURS), now.plus(2, ChronoUnit.HOURS),
                "10 Main St", "Pune", "Maharashtra", null, null, null, null, true
        );

        assertThatThrownBy(() -> donationService.updateDonation(donationId, userId, req))
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void shouldExpireOverdueDonationsInSchedulerScan() {
        UUID donationId = UUID.randomUUID();
        Donation overdue = Donation.builder()
                .id(donationId)
                .foodName("Old Bread")
                .status(DonationStatus.AVAILABLE)
                .expiryAt(Instant.now().minus(5, ChronoUnit.MINUTES))
                .build();

        when(donationRepository.findExpiredActiveDonations(any(), any())).thenReturn(List.of(overdue));
        when(claimRepository.findByDonationId(donationId)).thenReturn(List.of());

        int count = donationService.expireOverdueDonations();
        assertThat(count).isEqualTo(1);
        assertThat(overdue.getStatus()).isEqualTo(DonationStatus.EXPIRED);
        verify(donationRepository).save(overdue);
    }

    @Test
    void shouldExpireUnpickedClaimAndCompleteDonationWhenPartialClaimWasVerified() {
        UUID donationId = UUID.randomUUID();
        User ngoUser = User.builder().id(UUID.randomUUID()).build();
        Donation overdue = Donation.builder()
                .id(donationId)
                .foodName("Half Rescued Buffet")
                .status(DonationStatus.PARTIALLY_CLAIMED)
                .expiryAt(Instant.now().minus(5, ChronoUnit.MINUTES))
                .build();

        Claim verifiedClaim = Claim.builder().id(UUID.randomUUID()).status(ClaimStatus.VERIFIED).build();
        Claim unpickedClaim = Claim.builder().id(UUID.randomUUID()).claimedByUser(ngoUser).status(ClaimStatus.CLAIMED).build();

        when(donationRepository.findExpiredActiveDonations(any(), any())).thenReturn(List.of(overdue));
        when(claimRepository.findByDonationId(donationId))
                .thenReturn(List.of(verifiedClaim, unpickedClaim))
                .thenReturn(List.of(verifiedClaim, unpickedClaim));
        when(deliveryRepository.findByClaimId(unpickedClaim.getId())).thenReturn(Optional.empty());

        int count = donationService.expireOverdueDonations();
        assertThat(count).isEqualTo(1);
        assertThat(unpickedClaim.getStatus()).isEqualTo(ClaimStatus.EXPIRED);
        assertThat(overdue.getStatus()).isEqualTo(DonationStatus.COMPLETED);
    }
}
