package com.mealrelay.organization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.common.exception.BusinessRuleException;
import com.mealrelay.notification.service.AuditLogService;
import com.mealrelay.notification.service.NotificationService;
import com.mealrelay.organization.dto.OrganizationResponse;
import com.mealrelay.organization.dto.UpdateOrganizationRequest;
import com.mealrelay.organization.entity.Organization;
import com.mealrelay.organization.entity.OrganizationMember;
import com.mealrelay.organization.enums.MemberRole;
import com.mealrelay.organization.enums.OrganizationType;
import com.mealrelay.organization.enums.ProviderSubtype;
import com.mealrelay.organization.repository.OrganizationMemberRepository;
import com.mealrelay.organization.repository.OrganizationRepository;
import com.mealrelay.organization.service.OrganizationAccessService;
import com.mealrelay.organization.service.OrganizationService;
import com.mealrelay.user.entity.User;
import com.mealrelay.user.enums.UserRole;
import com.mealrelay.user.repository.UserRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrganizationServiceTest {

    @Mock private OrganizationRepository organizationRepository;
    @Mock private OrganizationMemberRepository organizationMemberRepository;
    @Mock private UserRepository userRepository;
    @Mock private OrganizationAccessService organizationAccessService;
    @Mock private AuditLogService auditLogService;
    @Mock private NotificationService notificationService;

    @InjectMocks
    private OrganizationService organizationService;

    @Test
    void shouldResetVerificationStatusWhenPermitChangesOnVerifiedOrg() {
        UUID orgId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        User ownerUser = User.builder().id(userId).email("owner@hotel.test").role(UserRole.PROVIDER).build();
        Organization org = Organization.builder()
                .id(orgId)
                .name("Grand Hotel")
                .organizationType(OrganizationType.PROVIDER)
                .providerSubtype(ProviderSubtype.HOTEL)
                .registrationOrPermitNumber("FSSAI-OLD")
                .address("Old St")
                .city("Pune")
                .pincode("411001")
                .verificationStatus(VerificationStatus.VERIFIED)
                .build();
        OrganizationMember manager = OrganizationMember.builder()
                .organization(org)
                .user(ownerUser)
                .memberRole(MemberRole.OWNER)
                .active(true)
                .build();

        when(organizationAccessService.requireManagerMember(orgId, userId)).thenReturn(manager);
        when(organizationRepository.existsByRegistrationOrPermitNumberAndDeletedAtIsNull("FSSAI-NEW"))
                .thenReturn(false);
        when(organizationRepository.save(any(Organization.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateOrganizationRequest request = new UpdateOrganizationRequest(
                "Grand Hotel Updated",
                ProviderSubtype.HOTEL,
                "FSSAI-NEW",
                "New St",
                "Pune",
                "411001",
                null,
                null,
                null,
                null,
                "08:00-22:00"
        );

        OrganizationResponse response = organizationService.updateOrganization(orgId, userId, request);

        assertThat(response.verificationStatus()).isEqualTo(VerificationStatus.PENDING);
        verify(auditLogService).record(
                "ORGANIZATION",
                orgId,
                "VERIFIED",
                "PENDING",
                ownerUser,
                "Verification reset after registration/permit number change"
        );
    }

    @Test
    void shouldPreventRemovingLastOwner() {
        UUID orgId = UUID.randomUUID();
        UUID memberId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Organization org = Organization.builder().id(orgId).organizationType(OrganizationType.NGO).build();
        User ownerUser = User.builder().id(userId).role(UserRole.NGO).build();
        OrganizationMember owner = OrganizationMember.builder()
                .id(memberId)
                .organization(org)
                .user(ownerUser)
                .memberRole(MemberRole.OWNER)
                .active(true)
                .build();

        when(organizationAccessService.requireManagerMember(orgId, userId)).thenReturn(owner);
        when(organizationMemberRepository.findById(memberId)).thenReturn(Optional.of(owner));
        when(organizationMemberRepository.countByOrganizationIdAndMemberRoleAndActiveTrueAndDeletedAtIsNull(
                orgId, MemberRole.OWNER)).thenReturn(1L);

        assertThatThrownBy(() -> organizationService.removeMember(orgId, memberId, userId))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("last active OWNER");
    }
}
