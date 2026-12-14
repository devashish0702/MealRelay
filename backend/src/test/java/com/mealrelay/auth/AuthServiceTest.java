package com.mealrelay.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mealrelay.auth.dto.AuthTokenResponse;
import com.mealrelay.auth.dto.OrganizationRegistrationRequest;
import com.mealrelay.auth.dto.RegisterRequest;
import com.mealrelay.auth.service.AuthService;
import com.mealrelay.auth.service.JwtTokenService;
import com.mealrelay.auth.service.RefreshTokenService;
import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.common.exception.DuplicateResourceException;
import com.mealrelay.common.exception.ForbiddenActionException;
import com.mealrelay.organization.entity.Organization;
import com.mealrelay.organization.entity.OrganizationMember;
import com.mealrelay.organization.enums.ProviderSubtype;
import com.mealrelay.organization.repository.OrganizationMemberRepository;
import com.mealrelay.organization.repository.OrganizationRepository;
import com.mealrelay.user.entity.User;
import com.mealrelay.user.enums.UserRole;
import com.mealrelay.user.repository.UserRepository;
import com.mealrelay.volunteer.repository.VolunteerProfileRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private OrganizationRepository organizationRepository;
    @Mock private OrganizationMemberRepository organizationMemberRepository;
    @Mock private VolunteerProfileRepository volunteerProfileRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private JwtTokenService jwtTokenService;
    @Mock private RefreshTokenService refreshTokenService;

    @InjectMocks
    private AuthService authService;

    @Test
    void shouldRejectPublicAdminRegistration() {
        RegisterRequest adminRequest = new RegisterRequest(
                "admin@mealrelay.test",
                "StrongPass!123",
                "Fake Admin",
                "+91-9876543210",
                UserRole.ADMIN,
                null,
                null
        );

        assertThatThrownBy(() -> authService.register(adminRequest))
                .isInstanceOf(ForbiddenActionException.class)
                .hasMessageContaining("ADMIN");

        verify(userRepository, never()).save(any());
    }

    @Test
    void shouldRejectDuplicateEmailRegistration() {
        RegisterRequest request = sampleProviderRequest();
        when(userRepository.existsByEmailIgnoreCaseAndDeletedAtIsNull("chef@hotel.test")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(DuplicateResourceException.class);

        verify(userRepository, never()).save(any());
    }

    @Test
    void shouldHashPasswordAndCreateProviderOrganizationOnRegister() {
        RegisterRequest request = sampleProviderRequest();
        when(userRepository.existsByEmailIgnoreCaseAndDeletedAtIsNull("chef@hotel.test")).thenReturn(false);
        when(organizationRepository.existsByRegistrationOrPermitNumberAndDeletedAtIsNull("FSSAI-999")).thenReturn(false);
        when(passwordEncoder.encode("StrongPass!123")).thenReturn("$2a$10$hashedvalue");

        UUID userId = UUID.randomUUID();
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(userId);
            return u;
        });
        when(organizationRepository.save(any(Organization.class))).thenAnswer(inv -> {
            Organization org = inv.getArgument(0);
            org.setId(UUID.randomUUID());
            return org;
        });
        when(jwtTokenService.generateAccessToken(any(User.class))).thenReturn("jwt-access-token");
        when(jwtTokenService.getAccessTokenTtlSeconds()).thenReturn(900L);
        when(refreshTokenService.issueRefreshToken(any(User.class))).thenReturn("rt_sample");

        AuthTokenResponse response = authService.register(request);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getPasswordHash()).isEqualTo("$2a$10$hashedvalue");
        assertThat(userCaptor.getValue().getPasswordHash()).isNotEqualTo("StrongPass!123");

        verify(organizationMemberRepository).save(any(OrganizationMember.class));
        assertThat(response.userId()).isEqualTo(userId);
        assertThat(response.verificationStatus()).isEqualTo(VerificationStatus.PENDING);
        assertThat(response.accessToken()).isEqualTo("jwt-access-token");
    }

    private RegisterRequest sampleProviderRequest() {
        return new RegisterRequest(
                "Chef@Hotel.test",
                "StrongPass!123",
                "Chef Kapoor",
                "+91-9876543210",
                UserRole.PROVIDER,
                new OrganizationRegistrationRequest(
                        "Royal Kitchen",
                        ProviderSubtype.HOTEL,
                        "FSSAI-999",
                        "14 MG Road",
                        "Pune",
                        "411001",
                        "08:00-23:00",
                        null,
                        null
                ),
                null
        );
    }
}
