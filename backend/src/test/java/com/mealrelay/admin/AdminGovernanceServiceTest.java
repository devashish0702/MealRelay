package com.mealrelay.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mealrelay.admin.dto.AdminUserResponse;
import com.mealrelay.admin.dto.PlatformStatsResponse;
import com.mealrelay.admin.dto.UpdateUserStatusRequest;
import com.mealrelay.admin.service.AdminGovernanceService;
import com.mealrelay.auth.service.RefreshTokenService;
import com.mealrelay.claim.enums.ClaimStatus;
import com.mealrelay.claim.repository.ClaimRepository;
import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.common.exception.BusinessRuleException;
import com.mealrelay.delivery.enums.DeliveryStatus;
import com.mealrelay.delivery.repository.DeliveryRepository;
import com.mealrelay.donation.enums.DonationStatus;
import com.mealrelay.donation.repository.DonationRepository;
import com.mealrelay.notification.repository.WorkflowAuditLogRepository;
import com.mealrelay.notification.service.AuditLogService;
import com.mealrelay.notification.service.NotificationService;
import com.mealrelay.organization.repository.OrganizationRepository;
import com.mealrelay.user.entity.User;
import com.mealrelay.user.enums.AccountStatus;
import com.mealrelay.user.enums.UserRole;
import com.mealrelay.user.repository.UserRepository;
import com.mealrelay.volunteer.enums.AvailabilityStatus;
import com.mealrelay.volunteer.repository.VolunteerProfileRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdminGovernanceServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private OrganizationRepository organizationRepository;
    @Mock private VolunteerProfileRepository volunteerProfileRepository;
    @Mock private DonationRepository donationRepository;
    @Mock private ClaimRepository claimRepository;
    @Mock private DeliveryRepository deliveryRepository;
    @Mock private WorkflowAuditLogRepository workflowAuditLogRepository;
    @Mock private AuditLogService auditLogService;
    @Mock private NotificationService notificationService;
    @Mock private RefreshTokenService refreshTokenService;

    @InjectMocks
    private AdminGovernanceService adminGovernanceService;

    @Test
    void shouldPreventSelfSuspensionAndSuspendingAnotherAdmin() {
        UUID adminId = UUID.randomUUID();
        UUID otherAdminId = UUID.randomUUID();
        User admin = User.builder().id(adminId).role(UserRole.ADMIN).accountStatus(AccountStatus.ACTIVE).build();
        User otherAdmin = User.builder().id(otherAdminId).role(UserRole.ADMIN).accountStatus(AccountStatus.ACTIVE).build();

        assertThatThrownBy(() -> adminGovernanceService.updateUserStatus(
                adminId, adminId, new UpdateUserStatusRequest(AccountStatus.SUSPENDED, "Self test")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("own account");

        when(userRepository.findByIdAndDeletedAtIsNull(adminId)).thenReturn(Optional.of(admin));
        when(userRepository.findByIdAndDeletedAtIsNull(otherAdminId)).thenReturn(Optional.of(otherAdmin));

        assertThatThrownBy(() -> adminGovernanceService.updateUserStatus(
                otherAdminId, adminId, new UpdateUserStatusRequest(AccountStatus.SUSPENDED, "Test")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("ADMIN");
    }

    @Test
    void shouldSuspendTargetUserAndRecordAuditTrailAndNotification() {
        UUID adminId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        User admin = User.builder().id(adminId).role(UserRole.ADMIN).accountStatus(AccountStatus.ACTIVE).build();
        User target = User.builder()
                .id(targetId)
                .email("user@test.com")
                .fullName("Provider User")
                .phone("+91-9999999999")
                .role(UserRole.PROVIDER)
                .accountStatus(AccountStatus.ACTIVE)
                .build();

        when(userRepository.findByIdAndDeletedAtIsNull(adminId)).thenReturn(Optional.of(admin));
        when(userRepository.findByIdAndDeletedAtIsNull(targetId)).thenReturn(Optional.of(target));
        when(userRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AdminUserResponse resp = adminGovernanceService.updateUserStatus(
                targetId, adminId, new UpdateUserStatusRequest(AccountStatus.SUSPENDED, "Policy violation"));

        assertThat(resp.accountStatus()).isEqualTo(AccountStatus.SUSPENDED);
        verify(refreshTokenService).revokeAllForUser(targetId);
        verify(auditLogService).record("USER", targetId, "ACTIVE", "SUSPENDED", admin, "Policy violation");
        verify(notificationService).send(
                target,
                "ACCOUNT_STATUS_CHANGED",
                "Account Status Updated",
                "Your MealRelay account status is now SUSPENDED: Policy violation",
                "USER",
                targetId
        );
    }

    @Test
    void shouldComputePlatformStatsAndRatesAccurately() {
        when(userRepository.countByDeletedAtIsNull()).thenReturn(10L);
        when(userRepository.countByAccountStatusAndDeletedAtIsNull(AccountStatus.ACTIVE)).thenReturn(9L);
        when(userRepository.countByAccountStatusAndDeletedAtIsNull(AccountStatus.SUSPENDED)).thenReturn(1L);
        when(userRepository.countByRoleAndDeletedAtIsNull(UserRole.PROVIDER)).thenReturn(3L);
        when(userRepository.countByRoleAndDeletedAtIsNull(UserRole.NGO)).thenReturn(3L);
        when(userRepository.countByRoleAndDeletedAtIsNull(UserRole.VOLUNTEER)).thenReturn(3L);

        when(organizationRepository.countByDeletedAtIsNull()).thenReturn(6L);
        when(organizationRepository.countByVerificationStatusAndDeletedAtIsNull(VerificationStatus.PENDING)).thenReturn(1L);
        when(organizationRepository.countByVerificationStatusAndDeletedAtIsNull(VerificationStatus.VERIFIED)).thenReturn(4L);
        when(organizationRepository.countByVerificationStatusAndDeletedAtIsNull(VerificationStatus.REJECTED)).thenReturn(1L);

        when(volunteerProfileRepository.countByVerificationStatusAndDeletedAtIsNull(VerificationStatus.VERIFIED)).thenReturn(2L);
        when(volunteerProfileRepository.countByVerificationStatusAndAvailabilityStatusAndDeletedAtIsNull(
                VerificationStatus.VERIFIED, AvailabilityStatus.AVAILABLE)).thenReturn(1L);

        when(donationRepository.countByDeletedAtIsNull()).thenReturn(4L);
        when(donationRepository.countByStatusInAndDeletedAtIsNull(List.of(
                DonationStatus.AVAILABLE, DonationStatus.PARTIALLY_CLAIMED, DonationStatus.FULLY_CLAIMED))).thenReturn(1L);
        when(donationRepository.countByStatusAndDeletedAtIsNull(DonationStatus.COMPLETED)).thenReturn(2L);
        when(donationRepository.countByStatusAndDeletedAtIsNull(DonationStatus.EXPIRED)).thenReturn(1L);
        when(donationRepository.countByStatusAndDeletedAtIsNull(DonationStatus.CANCELLED)).thenReturn(0L);
        when(donationRepository.sumTotalQuantity()).thenReturn(200L);

        when(claimRepository.count()).thenReturn(5L);
        when(claimRepository.countByStatus(ClaimStatus.VERIFIED)).thenReturn(3L);
        when(claimRepository.sumClaimedQuantityByStatus(ClaimStatus.VERIFIED)).thenReturn(120L);

        when(deliveryRepository.count()).thenReturn(5L);
        when(deliveryRepository.countByStatus(DeliveryStatus.VERIFIED)).thenReturn(3L);
        when(deliveryRepository.countByStatus(DeliveryStatus.FAILED)).thenReturn(1L);

        PlatformStatsResponse stats = adminGovernanceService.getPlatformStats();

        assertThat(stats.totalUsers()).isEqualTo(10L);
        assertThat(stats.totalUnitsDonated()).isEqualTo(200L);
        assertThat(stats.totalUnitsRescued()).isEqualTo(120L);
        assertThat(stats.completionRatePercent()).isEqualTo(50.0);
        assertThat(stats.expiryRatePercent()).isEqualTo(25.0);
        assertThat(stats.verifiedDeliveries()).isEqualTo(3L);
        assertThat(stats.failedDeliveries()).isEqualTo(1L);
    }
}
