package com.mealrelay.organization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.common.exception.AccountNotVerifiedException;
import com.mealrelay.common.exception.ForbiddenActionException;
import com.mealrelay.organization.entity.Organization;
import com.mealrelay.organization.entity.OrganizationMember;
import com.mealrelay.organization.enums.MemberRole;
import com.mealrelay.organization.enums.OrganizationType;
import com.mealrelay.organization.repository.OrganizationMemberRepository;
import com.mealrelay.organization.repository.OrganizationRepository;
import com.mealrelay.organization.service.OrganizationAccessService;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrganizationAccessServiceTest {

    @Mock private OrganizationRepository organizationRepository;
    @Mock private OrganizationMemberRepository organizationMemberRepository;

    @InjectMocks
    private OrganizationAccessService accessService;

    @Test
    void shouldRejectPendingProviderFromPublishingDonations() {
        UUID orgId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Organization pendingProvider = Organization.builder()
                .id(orgId)
                .organizationType(OrganizationType.PROVIDER)
                .verificationStatus(VerificationStatus.PENDING)
                .build();
        OrganizationMember member = OrganizationMember.builder()
                .organization(pendingProvider)
                .memberRole(MemberRole.OWNER)
                .active(true)
                .build();

        when(organizationRepository.findByIdAndDeletedAtIsNull(orgId)).thenReturn(Optional.of(pendingProvider));
        when(organizationMemberRepository.findByOrganizationIdAndUserIdAndActiveTrueAndDeletedAtIsNull(orgId, userId))
                .thenReturn(Optional.of(member));

        assertThatThrownBy(() -> accessService.requireVerifiedProvider(orgId, userId))
                .isInstanceOf(AccountNotVerifiedException.class)
                .hasMessageContaining("PENDING");
    }

    @Test
    void shouldRejectRejectedNgoFromClaimingDonations() {
        UUID orgId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Organization rejectedNgo = Organization.builder()
                .id(orgId)
                .organizationType(OrganizationType.NGO)
                .verificationStatus(VerificationStatus.REJECTED)
                .build();
        OrganizationMember member = OrganizationMember.builder()
                .organization(rejectedNgo)
                .memberRole(MemberRole.COORDINATOR)
                .active(true)
                .build();

        when(organizationRepository.findByIdAndDeletedAtIsNull(orgId)).thenReturn(Optional.of(rejectedNgo));
        when(organizationMemberRepository.findByOrganizationIdAndUserIdAndActiveTrueAndDeletedAtIsNull(orgId, userId))
                .thenReturn(Optional.of(member));

        assertThatThrownBy(() -> accessService.requireVerifiedNgo(orgId, userId))
                .isInstanceOf(AccountNotVerifiedException.class)
                .hasMessageContaining("REJECTED");
    }

    @Test
    void shouldRejectVerifiedProviderCallingNgoGate() {
        UUID orgId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Organization verifiedProvider = Organization.builder()
                .id(orgId)
                .organizationType(OrganizationType.PROVIDER)
                .verificationStatus(VerificationStatus.VERIFIED)
                .build();
        OrganizationMember member = OrganizationMember.builder()
                .organization(verifiedProvider)
                .memberRole(MemberRole.OWNER)
                .active(true)
                .build();

        when(organizationRepository.findByIdAndDeletedAtIsNull(orgId)).thenReturn(Optional.of(verifiedProvider));
        when(organizationMemberRepository.findByOrganizationIdAndUserIdAndActiveTrueAndDeletedAtIsNull(orgId, userId))
                .thenReturn(Optional.of(member));

        assertThatThrownBy(() -> accessService.requireVerifiedNgo(orgId, userId))
                .isInstanceOf(ForbiddenActionException.class)
                .hasMessageContaining("NGO");
    }

    @Test
    void shouldAllowVerifiedProviderAndVerifiedNgo() {
        UUID provId = UUID.randomUUID();
        UUID ngoId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Organization verifiedProvider = Organization.builder()
                .id(provId)
                .organizationType(OrganizationType.PROVIDER)
                .verificationStatus(VerificationStatus.VERIFIED)
                .build();
        Organization verifiedNgo = Organization.builder()
                .id(ngoId)
                .organizationType(OrganizationType.NGO)
                .verificationStatus(VerificationStatus.VERIFIED)
                .build();

        when(organizationRepository.findByIdAndDeletedAtIsNull(provId)).thenReturn(Optional.of(verifiedProvider));
        when(organizationMemberRepository.findByOrganizationIdAndUserIdAndActiveTrueAndDeletedAtIsNull(provId, userId))
                .thenReturn(Optional.of(OrganizationMember.builder().organization(verifiedProvider).build()));

        when(organizationRepository.findByIdAndDeletedAtIsNull(ngoId)).thenReturn(Optional.of(verifiedNgo));
        when(organizationMemberRepository.findByOrganizationIdAndUserIdAndActiveTrueAndDeletedAtIsNull(ngoId, userId))
                .thenReturn(Optional.of(OrganizationMember.builder().organization(verifiedNgo).build()));

        assertThat(accessService.requireVerifiedProvider(provId, userId).getId()).isEqualTo(provId);
        assertThat(accessService.requireVerifiedNgo(ngoId, userId).getId()).isEqualTo(ngoId);
    }
}
