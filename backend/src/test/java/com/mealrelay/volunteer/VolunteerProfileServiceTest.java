package com.mealrelay.volunteer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.common.exception.AccountNotVerifiedException;
import com.mealrelay.common.exception.BusinessRuleException;
import com.mealrelay.common.exception.ForbiddenActionException;
import com.mealrelay.common.exception.InvalidStateTransitionException;
import com.mealrelay.notification.service.AuditLogService;
import com.mealrelay.notification.service.NotificationService;
import com.mealrelay.organization.entity.Organization;
import com.mealrelay.organization.entity.OrganizationMember;
import com.mealrelay.organization.enums.OrganizationType;
import com.mealrelay.organization.repository.OrganizationMemberRepository;
import com.mealrelay.user.entity.User;
import com.mealrelay.user.enums.AccountStatus;
import com.mealrelay.user.enums.UserRole;
import com.mealrelay.user.repository.UserRepository;
import com.mealrelay.volunteer.dto.AvailableVolunteerResponse;
import com.mealrelay.volunteer.dto.UpdateAvailabilityRequest;
import com.mealrelay.volunteer.dto.UpdateVolunteerProfileRequest;
import com.mealrelay.volunteer.dto.VolunteerProfileResponse;
import com.mealrelay.volunteer.entity.VolunteerProfile;
import com.mealrelay.volunteer.enums.AvailabilityStatus;
import com.mealrelay.volunteer.enums.VehicleType;
import com.mealrelay.volunteer.repository.VolunteerProfileRepository;
import com.mealrelay.volunteer.service.VolunteerProfileService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class VolunteerProfileServiceTest {

    @Mock private VolunteerProfileRepository volunteerProfileRepository;
    @Mock private UserRepository userRepository;
    @Mock private OrganizationMemberRepository organizationMemberRepository;
    @Mock private AuditLogService auditLogService;
    @Mock private NotificationService notificationService;

    @InjectMocks
    private VolunteerProfileService volunteerProfileService;

    @Test
    void shouldRejectAvailabilityToggleWhenUnverified() {
        UUID userId = UUID.randomUUID();
        VolunteerProfile profile = buildProfile(userId, VerificationStatus.PENDING, AvailabilityStatus.OFFLINE);
        when(volunteerProfileRepository.findByUserIdForUpdate(userId)).thenReturn(Optional.of(profile));

        assertThatThrownBy(() -> volunteerProfileService.updateAvailability(
                userId, new UpdateAvailabilityRequest(AvailabilityStatus.AVAILABLE)))
                .isInstanceOf(AccountNotVerifiedException.class)
                .hasMessageContaining("PENDING");
    }

    @Test
    void shouldRejectSettingBusyDirectlyOrTogglingWhileBusy() {
        UUID userId = UUID.randomUUID();
        VolunteerProfile availableProfile = buildProfile(userId, VerificationStatus.VERIFIED, AvailabilityStatus.AVAILABLE);
        when(volunteerProfileRepository.findByUserIdForUpdate(userId)).thenReturn(Optional.of(availableProfile));

        assertThatThrownBy(() -> volunteerProfileService.updateAvailability(
                userId, new UpdateAvailabilityRequest(AvailabilityStatus.BUSY)))
                .isInstanceOf(BusinessRuleException.class);

        VolunteerProfile busyProfile = buildProfile(userId, VerificationStatus.VERIFIED, AvailabilityStatus.BUSY);
        when(volunteerProfileRepository.findByUserIdForUpdate(userId)).thenReturn(Optional.of(busyProfile));

        assertThatThrownBy(() -> volunteerProfileService.updateAvailability(
                userId, new UpdateAvailabilityRequest(AvailabilityStatus.OFFLINE)))
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessageContaining("BUSY");
    }

    @Test
    void shouldUpdateAvailabilityAndRecordAuditLogWhenVerified() {
        UUID userId = UUID.randomUUID();
        VolunteerProfile profile = buildProfile(userId, VerificationStatus.VERIFIED, AvailabilityStatus.OFFLINE);
        when(volunteerProfileRepository.findByUserIdForUpdate(userId)).thenReturn(Optional.of(profile));
        when(volunteerProfileRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        VolunteerProfileResponse response = volunteerProfileService.updateAvailability(
                userId, new UpdateAvailabilityRequest(AvailabilityStatus.AVAILABLE));

        assertThat(response.availabilityStatus()).isEqualTo(AvailabilityStatus.AVAILABLE);
        verify(auditLogService).record(
                "VOLUNTEER_PROFILE",
                profile.getId(),
                "OFFLINE",
                "AVAILABLE",
                profile.getUser(),
                "Volunteer availability updated"
        );
    }

    @Test
    void shouldUpdateProfileFields() {
        UUID userId = UUID.randomUUID();
        VolunteerProfile profile = buildProfile(userId, VerificationStatus.PENDING, AvailabilityStatus.OFFLINE);
        when(volunteerProfileRepository.findByUserIdAndDeletedAtIsNull(userId)).thenReturn(Optional.of(profile));
        when(volunteerProfileRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        VolunteerProfileResponse updated = volunteerProfileService.updateMyProfile(
                userId,
                new UpdateVolunteerProfileRequest(
                        "Mumbai",
                        "400001",
                        new BigDecimal("19.076000"),
                        new BigDecimal("72.877700"),
                        VehicleType.CAR,
                        new BigDecimal("45.00")
                )
        );

        assertThat(updated.city()).isEqualTo("Mumbai");
        assertThat(updated.vehicleType()).isEqualTo(VehicleType.CAR);
        assertThat(updated.maxCapacityKg()).isEqualByComparingTo("45.00");
    }

    @Test
    void shouldAllowVerifiedNgoToListAvailableVolunteersAndBlockUnverifiedNgo() {
        UUID ngoUserId = UUID.randomUUID();
        Organization unverifiedOrg = Organization.builder()
                .id(UUID.randomUUID())
                .organizationType(OrganizationType.NGO)
                .verificationStatus(VerificationStatus.PENDING)
                .build();
        when(organizationMemberRepository.findByUserIdAndActiveTrueAndDeletedAtIsNull(ngoUserId))
                .thenReturn(List.of(OrganizationMember.builder().organization(unverifiedOrg).active(true).build()));

        assertThatThrownBy(() -> volunteerProfileService.listAvailableVolunteers(ngoUserId, UserRole.NGO, "Pune"))
                .isInstanceOf(AccountNotVerifiedException.class);

        assertThatThrownBy(() -> volunteerProfileService.listAvailableVolunteers(ngoUserId, UserRole.PROVIDER, "Pune"))
                .isInstanceOf(ForbiddenActionException.class);

        Organization verifiedOrg = Organization.builder()
                .id(UUID.randomUUID())
                .organizationType(OrganizationType.NGO)
                .verificationStatus(VerificationStatus.VERIFIED)
                .build();
        VolunteerProfile vp = buildProfile(UUID.randomUUID(), VerificationStatus.VERIFIED, AvailabilityStatus.AVAILABLE);
        when(organizationMemberRepository.findByUserIdAndActiveTrueAndDeletedAtIsNull(ngoUserId))
                .thenReturn(List.of(OrganizationMember.builder().organization(verifiedOrg).active(true).build()));
        when(volunteerProfileRepository.findByCityIgnoreCaseAndAvailabilityStatusAndVerificationStatusAndDeletedAtIsNull(
                "Pune", AvailabilityStatus.AVAILABLE, VerificationStatus.VERIFIED))
                .thenReturn(List.of(vp));

        List<AvailableVolunteerResponse> results = volunteerProfileService.listAvailableVolunteers(ngoUserId, UserRole.NGO, "Pune");
        assertThat(results).hasSize(1);
        assertThat(results.get(0).city()).isEqualTo("Pune");
    }

    @Test
    void shouldVerifyAndRejectVolunteerProfile() {
        UUID adminId = UUID.randomUUID();
        User admin = User.builder().id(adminId).role(UserRole.ADMIN).accountStatus(AccountStatus.ACTIVE).build();
        VolunteerProfile profile = buildProfile(UUID.randomUUID(), VerificationStatus.PENDING, AvailabilityStatus.OFFLINE);

        when(userRepository.findByIdAndDeletedAtIsNull(adminId)).thenReturn(Optional.of(admin));
        when(volunteerProfileRepository.findByIdAndDeletedAtIsNull(profile.getId())).thenReturn(Optional.of(profile));
        when(volunteerProfileRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        VolunteerProfileResponse verified = volunteerProfileService.verifyVolunteer(profile.getId(), adminId);
        assertThat(verified.verificationStatus()).isEqualTo(VerificationStatus.VERIFIED);
        assertThat(verified.verifiedAt()).isNotNull();

        VolunteerProfile second = buildProfile(UUID.randomUUID(), VerificationStatus.PENDING, AvailabilityStatus.OFFLINE);
        when(volunteerProfileRepository.findByIdAndDeletedAtIsNull(second.getId())).thenReturn(Optional.of(second));

        VolunteerProfileResponse rejected = volunteerProfileService.rejectVolunteer(second.getId(), adminId, "ID blurry");
        assertThat(rejected.verificationStatus()).isEqualTo(VerificationStatus.REJECTED);
        assertThat(rejected.rejectionReason()).isEqualTo("ID blurry");
    }

    private VolunteerProfile buildProfile(UUID userId, VerificationStatus verStatus, AvailabilityStatus availStatus) {
        User user = User.builder()
                .id(userId)
                .email("vol-" + userId + "@test.com")
                .fullName("Volunteer User")
                .phone("+91-9999999999")
                .role(UserRole.VOLUNTEER)
                .accountStatus(AccountStatus.ACTIVE)
                .build();
        return VolunteerProfile.builder()
                .id(UUID.randomUUID())
                .user(user)
                .city("Pune")
                .pincode("411001")
                .vehicleType(VehicleType.TWO_WHEELER)
                .maxCapacityKg(new BigDecimal("15.00"))
                .verificationStatus(verStatus)
                .availabilityStatus(availStatus)
                .completedDeliveriesCount(0)
                .build();
    }
}
