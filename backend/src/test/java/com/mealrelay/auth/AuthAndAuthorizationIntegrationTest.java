package com.mealrelay.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.mealrelay.auth.dto.LoginRequest;
import com.mealrelay.auth.dto.LogoutRequest;
import com.mealrelay.auth.dto.OrganizationRegistrationRequest;
import com.mealrelay.auth.dto.RefreshTokenRequest;
import com.mealrelay.auth.dto.RegisterRequest;
import com.mealrelay.auth.dto.VolunteerRegistrationRequest;
import com.mealrelay.organization.enums.ProviderSubtype;
import com.mealrelay.user.entity.User;
import com.mealrelay.user.enums.AccountStatus;
import com.mealrelay.user.enums.UserRole;
import com.mealrelay.user.repository.UserRepository;
import com.mealrelay.volunteer.enums.VehicleType;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class AuthAndAuthorizationIntegrationTest {

    @Autowired private TestRestTemplate restTemplate;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void shouldAllowViteFrontendCorsPreflightWithAuthorizationHeader() {
        String origin = "http://localhost:5173";
        HttpHeaders headers = new HttpHeaders();
        headers.setOrigin(origin);
        headers.set("Access-Control-Request-Method", "GET");
        headers.set("Access-Control-Request-Headers", "authorization,content-type");

        ResponseEntity<String> response = restTemplate.exchange(
                "/api/v1/auth/me",
                HttpMethod.OPTIONS,
                new HttpEntity<>(headers),
                String.class
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getAccessControlAllowOrigin()).isEqualTo(origin);
        assertThat(String.join(",", response.getHeaders().getAccessControlAllowHeaders()))
                .containsIgnoringCase("authorization")
                .containsIgnoringCase("content-type");
    }

    @TestConfiguration
    static class RoleTestEndpointConfig {
        @Bean
        RoleProbeController roleProbeController() {
            return new RoleProbeController();
        }
    }

    @RestController
    static class RoleProbeController {
        @GetMapping("/api/v1/test-rbac/ngo-only")
        @PreAuthorize("hasRole('NGO')")
        Map<String, String> ngoOnly() {
            return Map.of("access", "ngo");
        }

        @GetMapping("/api/v1/test-rbac/admin-only")
        @PreAuthorize("hasRole('ADMIN')")
        Map<String, String> adminOnly() {
            return Map.of("access", "admin");
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldRegisterLoginAccessMeRefreshAndLogoutEndToEnd() {
        String email = "provider-" + UUID.randomUUID() + "@mealrelay.test";
        RegisterRequest registerRequest = new RegisterRequest(
                email,
                "MealRelay!2026",
                "Provider Owner",
                "+91-9876543210",
                UserRole.PROVIDER,
                new OrganizationRegistrationRequest(
                        "Grand Spice Restaurant",
                        ProviderSubtype.RESTAURANT,
                        "FSSAI-" + UUID.randomUUID().toString().substring(0, 8),
                        "100 Link Road",
                        "Pune",
                        "411001",
                        "10:00 - 22:00",
                        null,
                        null
                ),
                null
        );

        // 1. Register
        ResponseEntity<Map> regResponse = restTemplate.postForEntity("/api/v1/auth/register", registerRequest, Map.class);
        assertThat(regResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> regData = (Map<String, Object>) regResponse.getBody().get("data");
        assertThat(regData.get("verificationStatus")).isEqualTo("PENDING");
        assertThat(regData.get("accessToken")).isNotNull();

        // Ensure password was BCrypt hashed and never stored in plaintext
        User savedUser = userRepository.findByEmailIgnoreCaseAndDeletedAtIsNull(email).orElseThrow();
        assertThat(savedUser.getPasswordHash()).isNotEqualTo("MealRelay!2026");
        assertThat(passwordEncoder.matches("MealRelay!2026", savedUser.getPasswordHash())).isTrue();

        // 2. Login with valid credentials
        ResponseEntity<Map> loginResponse = restTemplate.postForEntity(
                "/api/v1/auth/login",
                new LoginRequest(email, "MealRelay!2026"),
                Map.class
        );
        assertThat(loginResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> loginData = (Map<String, Object>) loginResponse.getBody().get("data");
        String accessToken = (String) loginData.get("accessToken");
        String refreshToken = (String) loginData.get("refreshToken");

        // 3. Access /api/v1/auth/me with Bearer JWT
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        ResponseEntity<Map> meResponse = restTemplate.exchange(
                "/api/v1/auth/me",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                Map.class
        );
        assertThat(meResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> meData = (Map<String, Object>) meResponse.getBody().get("data");
        assertThat(meData.get("email")).isEqualTo(email);
        assertThat(meData.get("role")).isEqualTo("PROVIDER");
        assertThat((java.util.List<?>) meData.get("organizations")).hasSize(1);

        // 4. Refresh token rotation
        ResponseEntity<Map> refreshResponse = restTemplate.postForEntity(
                "/api/v1/auth/refresh",
                new RefreshTokenRequest(refreshToken),
                Map.class
        );
        assertThat(refreshResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> refreshedData = (Map<String, Object>) refreshResponse.getBody().get("data");
        String rotatedRefreshToken = (String) refreshedData.get("refreshToken");
        assertThat(rotatedRefreshToken).isNotEqualTo(refreshToken);

        // 5. Logout invalidates the rotated refresh token
        ResponseEntity<Map> logoutResponse = restTemplate.postForEntity(
                "/api/v1/auth/logout",
                new HttpEntity<>(new LogoutRequest(rotatedRefreshToken), headers),
                Map.class
        );
        assertThat(logoutResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<Map> reuseResponse = restTemplate.postForEntity(
                "/api/v1/auth/refresh",
                new RefreshTokenRequest(rotatedRefreshToken),
                Map.class
        );
        assertThat(reuseResponse.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(reuseResponse.getBody().get("errorCode")).isEqualTo("INVALID_REFRESH_TOKEN");
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldRejectPublicAdminSignupAndWeakPasswordAndInvalidLogin() {
        // Weak password -> 400 VALIDATION_ERROR
        RegisterRequest weakPwd = new RegisterRequest(
                "vol-" + UUID.randomUUID() + "@mealrelay.test",
                "weak",
                "Volunteer Name",
                "+91-9876543210",
                UserRole.VOLUNTEER,
                null,
                new VolunteerRegistrationRequest("Pune", "411001", VehicleType.BICYCLE, new BigDecimal("10.0"))
        );
        ResponseEntity<Map> weakResp = restTemplate.postForEntity("/api/v1/auth/register", weakPwd, Map.class);
        assertThat(weakResp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(weakResp.getBody().get("errorCode")).isEqualTo("VALIDATION_ERROR");

        // Public ADMIN registration -> 403 ADMIN_REGISTRATION_FORBIDDEN
        RegisterRequest adminSignup = new RegisterRequest(
                "admin-" + UUID.randomUUID() + "@mealrelay.test",
                "StrongPass!123",
                "Unauthorized Admin",
                "+91-9876543210",
                UserRole.ADMIN,
                null,
                null
        );
        ResponseEntity<Map> adminResp = restTemplate.postForEntity("/api/v1/auth/register", adminSignup, Map.class);
        assertThat(adminResp.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(adminResp.getBody().get("errorCode")).isEqualTo("ADMIN_REGISTRATION_FORBIDDEN");

        // Invalid login -> 401 INVALID_CREDENTIALS
        ResponseEntity<Map> badLogin = restTemplate.postForEntity(
                "/api/v1/auth/login",
                new LoginRequest("nonexistent@mealrelay.test", "WrongPass!123"),
                Map.class
        );
        assertThat(badLogin.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(badLogin.getBody().get("errorCode")).isEqualTo("INVALID_CREDENTIALS");
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldEnforceRoleBasedAuthorizationAndRejectSuspendedUsers() {
        String ngoEmail = "ngo-" + UUID.randomUUID() + "@mealrelay.test";
        RegisterRequest ngoSignup = new RegisterRequest(
                ngoEmail,
                "StrongNgo!123",
                "NGO Coordinator",
                "+91-9876543210",
                UserRole.NGO,
                new OrganizationRegistrationRequest(
                        "Hope Foundation",
                        null,
                        "NGO-REG-" + UUID.randomUUID().toString().substring(0, 8),
                        "22 FC Road",
                        "Pune",
                        "411004",
                        null,
                        15,
                        200
                ),
                null
        );
        ResponseEntity<Map> regResp = restTemplate.postForEntity("/api/v1/auth/register", ngoSignup, Map.class);
        assertThat(regResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String ngoToken = (String) ((Map<String, Object>) regResp.getBody().get("data")).get("accessToken");

        // Protected endpoint without token -> 401 UNAUTHORIZED
        ResponseEntity<Map> unauthResp = restTemplate.getForEntity("/api/v1/auth/me", Map.class);
        assertThat(unauthResp.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        // NGO token on NGO-only endpoint -> 200 OK
        HttpHeaders ngoHeaders = new HttpHeaders();
        ngoHeaders.setBearerAuth(ngoToken);
        ResponseEntity<Map> ngoAllowed = restTemplate.exchange(
                "/api/v1/test-rbac/ngo-only",
                HttpMethod.GET,
                new HttpEntity<>(ngoHeaders),
                Map.class
        );
        assertThat(ngoAllowed.getStatusCode()).isEqualTo(HttpStatus.OK);

        // NGO token on ADMIN-only endpoint -> 403 FORBIDDEN
        ResponseEntity<Map> adminDenied = restTemplate.exchange(
                "/api/v1/test-rbac/admin-only",
                HttpMethod.GET,
                new HttpEntity<>(ngoHeaders),
                Map.class
        );
        assertThat(adminDenied.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(adminDenied.getBody().get("errorCode")).isEqualTo("FORBIDDEN");

        // Suspend user -> login returns 403 ACCOUNT_SUSPENDED AND existing JWT is rejected with 401
        User ngoUser = userRepository.findByEmailIgnoreCaseAndDeletedAtIsNull(ngoEmail).orElseThrow();
        ngoUser.setAccountStatus(AccountStatus.SUSPENDED);
        userRepository.save(ngoUser);

        ResponseEntity<Map> suspendedLogin = restTemplate.postForEntity(
                "/api/v1/auth/login",
                new LoginRequest(ngoEmail, "StrongNgo!123"),
                Map.class
        );
        assertThat(suspendedLogin.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(suspendedLogin.getBody().get("errorCode")).isEqualTo("ACCOUNT_SUSPENDED");

        ResponseEntity<Map> suspendedTokenResp = restTemplate.exchange(
                "/api/v1/auth/me",
                HttpMethod.GET,
                new HttpEntity<>(ngoHeaders),
                Map.class
        );
        assertThat(suspendedTokenResp.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
