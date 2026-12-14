package com.mealrelay.auth.service;

import com.mealrelay.auth.dto.AuthTokenResponse;
import com.mealrelay.auth.dto.CurrentUserResponse;
import com.mealrelay.auth.dto.CurrentUserResponse.OrganizationMembershipSummary;
import com.mealrelay.auth.dto.CurrentUserResponse.VolunteerSummary;
import com.mealrelay.auth.dto.LoginRequest;
import com.mealrelay.auth.dto.LogoutRequest;
import com.mealrelay.auth.dto.OrganizationRegistrationRequest;
import com.mealrelay.auth.dto.RefreshTokenRequest;
import com.mealrelay.auth.dto.RegisterRequest;
import com.mealrelay.auth.dto.VolunteerRegistrationRequest;
import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.common.exception.BusinessRuleException;
import com.mealrelay.common.exception.DuplicateResourceException;
import com.mealrelay.common.exception.ForbiddenActionException;
import com.mealrelay.common.exception.ResourceNotFoundException;
import com.mealrelay.organization.entity.Organization;
import com.mealrelay.organization.entity.OrganizationMember;
import com.mealrelay.organization.enums.MemberRole;
import com.mealrelay.organization.enums.OrganizationType;
import com.mealrelay.organization.repository.OrganizationMemberRepository;
import com.mealrelay.organization.repository.OrganizationRepository;
import com.mealrelay.user.entity.User;
import com.mealrelay.user.enums.AccountStatus;
import com.mealrelay.user.enums.UserRole;
import com.mealrelay.user.repository.UserRepository;
import com.mealrelay.volunteer.entity.VolunteerProfile;
import com.mealrelay.volunteer.enums.AvailabilityStatus;
import com.mealrelay.volunteer.repository.VolunteerProfileRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orchestrates user registration, login, token refresh, logout, and current-user lookup.
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final OrganizationMemberRepository organizationMemberRepository;
    private final VolunteerProfileRepository volunteerProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenService jwtTokenService;
    private final RefreshTokenService refreshTokenService;

    @Transactional
    public AuthTokenResponse register(RegisterRequest request) {
        if (request.role() == UserRole.ADMIN) {
            throw new ForbiddenActionException(
                    "ADMIN_REGISTRATION_FORBIDDEN",
                    "Public registration as ADMIN is not permitted"
            );
        }

        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCaseAndDeletedAtIsNull(normalizedEmail)) {
            throw new DuplicateResourceException("An account with this email already exists");
        }

        validateRoleProfilePayload(request);

        User user = userRepository.save(User.builder()
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(request.password()))
                .fullName(request.fullName().trim())
                .phone(request.phone().trim())
                .role(request.role())
                .accountStatus(AccountStatus.ACTIVE)
                .build());

        if (request.role() == UserRole.PROVIDER || request.role() == UserRole.NGO) {
            createOrganizationAndOwnerMembership(user, request.role(), request.organization());
        } else if (request.role() == UserRole.VOLUNTEER) {
            createVolunteerProfile(user, request.volunteerProfile());
        }

        String accessToken = jwtTokenService.generateAccessToken(user);
        String refreshToken = refreshTokenService.issueRefreshToken(user);

        return new AuthTokenResponse(
                user.getId(),
                user.getEmail(),
                user.getRole(),
                VerificationStatus.PENDING,
                accessToken,
                refreshToken,
                jwtTokenService.getAccessTokenTtlSeconds()
        );
    }

    @Transactional
    public AuthTokenResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);

        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
        );

        User user = userRepository.findByEmailIgnoreCaseAndDeletedAtIsNull(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        VerificationStatus verificationStatus = resolveVerificationStatus(user);
        String accessToken = jwtTokenService.generateAccessToken(user);
        String refreshToken = refreshTokenService.issueRefreshToken(user);

        return new AuthTokenResponse(
                user.getId(),
                user.getEmail(),
                user.getRole(),
                verificationStatus,
                accessToken,
                refreshToken,
                jwtTokenService.getAccessTokenTtlSeconds()
        );
    }

    @Transactional
    public AuthTokenResponse refresh(RefreshTokenRequest request) {
        RefreshTokenService.RotatedRefreshToken rotated =
                refreshTokenService.rotateRefreshToken(request.refreshToken().trim());
        User user = rotated.user();

        VerificationStatus verificationStatus = resolveVerificationStatus(user);
        String accessToken = jwtTokenService.generateAccessToken(user);

        return new AuthTokenResponse(
                user.getId(),
                user.getEmail(),
                user.getRole(),
                verificationStatus,
                accessToken,
                rotated.refreshToken(),
                jwtTokenService.getAccessTokenTtlSeconds()
        );
    }

    @Transactional
    public void logout(UUID currentUserId, LogoutRequest request) {
        if (request != null && request.refreshToken() != null && !request.refreshToken().isBlank()) {
            refreshTokenService.revokeTokenForUser(currentUserId, request.refreshToken().trim());
            return;
        }
        refreshTokenService.revokeAllForUser(currentUserId);
    }

    @Transactional(readOnly = true)
    public CurrentUserResponse getCurrentUser(UUID currentUserId) {
        User user = userRepository.findByIdAndDeletedAtIsNull(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));

        List<OrganizationMembershipSummary> orgs = List.of();
        VolunteerSummary volunteerSummary = null;

        if (user.getRole() == UserRole.PROVIDER || user.getRole() == UserRole.NGO) {
            orgs = organizationMemberRepository.findByUserIdAndActiveTrueAndDeletedAtIsNull(user.getId())
                    .stream()
                    .map(member -> new OrganizationMembershipSummary(
                            member.getOrganization().getId(),
                            member.getOrganization().getName(),
                            member.getOrganization().getOrganizationType(),
                            member.getOrganization().getVerificationStatus(),
                            member.getMemberRole()
                    ))
                    .toList();
        } else if (user.getRole() == UserRole.VOLUNTEER) {
            volunteerSummary = volunteerProfileRepository.findByUserIdAndDeletedAtIsNull(user.getId())
                    .map(vp -> new VolunteerSummary(
                            vp.getId(),
                            vp.getCity(),
                            vp.getVehicleType(),
                            vp.getMaxCapacityKg(),
                            vp.getAvailabilityStatus(),
                            vp.getVerificationStatus()
                    ))
                    .orElse(null);
        }

        return new CurrentUserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getPhone(),
                user.getRole(),
                user.getAccountStatus(),
                resolveVerificationStatus(user),
                orgs,
                volunteerSummary
        );
    }

    private void validateRoleProfilePayload(RegisterRequest request) {
        if (request.role() == UserRole.PROVIDER || request.role() == UserRole.NGO) {
            OrganizationRegistrationRequest org = request.organization();
            if (org == null) {
                throw new BusinessRuleException("Organization details are required for " + request.role() + " signup");
            }
            if (request.role() == UserRole.PROVIDER && org.providerSubtype() == null) {
                throw new BusinessRuleException("providerSubtype is required when registering as PROVIDER");
            }
            if (request.role() == UserRole.NGO && org.providerSubtype() != null) {
                throw new BusinessRuleException("providerSubtype must not be set for NGO registration");
            }
            if (org.registrationOrPermitNumber() != null && !org.registrationOrPermitNumber().isBlank()
                    && organizationRepository.existsByRegistrationOrPermitNumberAndDeletedAtIsNull(
                    org.registrationOrPermitNumber().trim())) {
                throw new DuplicateResourceException("An organization with this registration or permit number already exists");
            }
        } else if (request.role() == UserRole.VOLUNTEER && request.volunteerProfile() == null) {
            throw new BusinessRuleException("Volunteer profile details are required for VOLUNTEER signup");
        }
    }

    private void createOrganizationAndOwnerMembership(
            User user,
            UserRole role,
            OrganizationRegistrationRequest orgReq
    ) {
        OrganizationType orgType = role == UserRole.PROVIDER ? OrganizationType.PROVIDER : OrganizationType.NGO;
        String permit = orgReq.registrationOrPermitNumber() != null && !orgReq.registrationOrPermitNumber().isBlank()
                ? orgReq.registrationOrPermitNumber().trim()
                : null;

        Organization organization = organizationRepository.save(Organization.builder()
                .name(orgReq.name().trim())
                .organizationType(orgType)
                .providerSubtype(role == UserRole.PROVIDER ? orgReq.providerSubtype() : null)
                .registrationOrPermitNumber(permit)
                .address(orgReq.address().trim())
                .city(orgReq.city().trim())
                .pincode(orgReq.pincode().trim())
                .operatingHours(orgReq.operatingHours())
                .serviceRadiusKm(orgReq.serviceRadiusKm())
                .beneficiaryCapacity(orgReq.beneficiaryCapacity())
                .verificationStatus(VerificationStatus.PENDING)
                .build());

        organizationMemberRepository.save(OrganizationMember.builder()
                .organization(organization)
                .user(user)
                .memberRole(MemberRole.OWNER)
                .active(true)
                .build());
    }

    private void createVolunteerProfile(User user, VolunteerRegistrationRequest volReq) {
        BigDecimal capacity = volReq.maxCapacityKg() != null ? volReq.maxCapacityKg() : new BigDecimal("10.00");
        volunteerProfileRepository.save(VolunteerProfile.builder()
                .user(user)
                .city(volReq.city().trim())
                .pincode(volReq.pincode().trim())
                .vehicleType(volReq.vehicleType())
                .maxCapacityKg(capacity)
                .availabilityStatus(AvailabilityStatus.OFFLINE)
                .verificationStatus(VerificationStatus.PENDING)
                .completedDeliveriesCount(0)
                .build());
    }

    private VerificationStatus resolveVerificationStatus(User user) {
        return switch (user.getRole()) {
            case ADMIN -> VerificationStatus.VERIFIED;
            case PROVIDER, NGO -> organizationMemberRepository
                    .findByUserIdAndActiveTrueAndDeletedAtIsNull(user.getId())
                    .stream()
                    .map(member -> member.getOrganization().getVerificationStatus())
                    .filter(status -> status == VerificationStatus.VERIFIED)
                    .findFirst()
                    .orElseGet(() -> organizationMemberRepository
                            .findByUserIdAndActiveTrueAndDeletedAtIsNull(user.getId())
                            .stream()
                            .map(member -> member.getOrganization().getVerificationStatus())
                            .findFirst()
                            .orElse(VerificationStatus.PENDING));
            case VOLUNTEER -> volunteerProfileRepository.findByUserIdAndDeletedAtIsNull(user.getId())
                    .map(VolunteerProfile::getVerificationStatus)
                    .orElse(VerificationStatus.PENDING);
        };
    }
}
