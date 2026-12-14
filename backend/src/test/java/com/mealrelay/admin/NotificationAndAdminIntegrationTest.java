package com.mealrelay.admin;

import static org.assertj.core.api.Assertions.assertThat;

import com.mealrelay.admin.dto.UpdateUserStatusRequest;
import com.mealrelay.admin.dto.VerificationDecisionRequest;
import com.mealrelay.admin.enums.VerificationTargetType;
import com.mealrelay.admin.service.AdminVerificationService;
import com.mealrelay.auth.dto.LoginRequest;
import com.mealrelay.auth.dto.OrganizationRegistrationRequest;
import com.mealrelay.auth.dto.RegisterRequest;
import com.mealrelay.auth.dto.VolunteerRegistrationRequest;
import com.mealrelay.claim.dto.CreateClaimRequest;
import com.mealrelay.delivery.dto.PickupOtpRequest;
import com.mealrelay.delivery.dto.VerifyDeliveryRequest;
import com.mealrelay.donation.dto.CreateDonationRequest;
import com.mealrelay.donation.enums.ClaimApprovalPolicy;
import com.mealrelay.donation.enums.DietaryType;
import com.mealrelay.donation.enums.FoodCategory;
import com.mealrelay.donation.enums.QuantityUnit;
import com.mealrelay.organization.enums.ProviderSubtype;
import com.mealrelay.user.entity.User;
import com.mealrelay.user.enums.AccountStatus;
import com.mealrelay.user.enums.UserRole;
import com.mealrelay.user.repository.UserRepository;
import com.mealrelay.volunteer.dto.UpdateAvailabilityRequest;
import com.mealrelay.volunteer.enums.AvailabilityStatus;
import com.mealrelay.volunteer.enums.VehicleType;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class NotificationAndAdminIntegrationTest {

    @Autowired private TestRestTemplate restTemplate;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AdminVerificationService adminVerificationService;

    @Test
    @SuppressWarnings("unchecked")
    void shouldIsolateUserNotificationsAndEnforceAdminOnlyGovernanceAndStats() {
        User admin = createAdmin();
        String adminToken = login(admin.getEmail());

        OrgAuth provider = registerAndVerifyOrg("prov-adm-" + UUID.randomUUID() + "@test.com", UserRole.PROVIDER, "Admin Kitchen", ProviderSubtype.RESTAURANT, admin.getId());
        OrgAuth ngo = registerAndVerifyOrg("ngo-adm-" + UUID.randomUUID() + "@test.com", UserRole.NGO, "Admin Shelter", null, admin.getId());
        OrgAuth pendingOrg = registerOrgOnly("pending-adm-" + UUID.randomUUID() + "@test.com", UserRole.NGO, "Pending Care", null);
        VolAuth volunteer = registerAndVerifyVolunteer("vol-adm-" + UUID.randomUUID() + "@test.com", admin.getId());

        // 1. Non-ADMIN users are blocked with 403 across all Admin endpoints
        List<String> adminGetPaths = List.of(
                "/api/v1/admin/users",
                "/api/v1/admin/organizations",
                "/api/v1/admin/donations",
                "/api/v1/admin/claims",
                "/api/v1/admin/audit-logs",
                "/api/v1/admin/analytics/summary"
        );
        for (String path : adminGetPaths) {
            assertThat(restTemplate.exchange(path, HttpMethod.GET, new HttpEntity<>(bearer(provider.token())), Map.class)
                    .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(restTemplate.exchange(path, HttpMethod.GET, new HttpEntity<>(bearer(ngo.token())), Map.class)
                    .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(restTemplate.exchange(path, HttpMethod.GET, new HttpEntity<>(bearer(volunteer.token())), Map.class)
                    .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        }

        // 2. Run a complete claim -> assign -> pickup -> deliver -> verify flow to generate rich notifications & stats
        UUID donationId = createDonation(provider.token(), "Evening Bowls", 25);
        ClaimInfo claim = createClaim(ngo.token(), donationId, 25);

        restTemplate.postForEntity("/api/v1/volunteers/assignments/" + claim.claimId() + "/accept", new HttpEntity<>(bearer(volunteer.token())), Map.class);
        String pickupOtp = (String) ((Map<String, Object>) restTemplate.postForEntity(
                "/api/v1/deliveries/" + claim.deliveryId() + "/pickup-otp", new HttpEntity<>(bearer(provider.token())), Map.class).getBody().get("data")).get("otp");
        restTemplate.postForEntity("/api/v1/deliveries/" + claim.deliveryId() + "/pickup",
                new HttpEntity<>(new PickupOtpRequest(pickupOtp, null), bearer(volunteer.token())), Map.class);
        restTemplate.postForEntity("/api/v1/deliveries/" + claim.deliveryId() + "/in-transit",
                new HttpEntity<>(bearer(volunteer.token())), Map.class);
        restTemplate.postForEntity("/api/v1/deliveries/" + claim.deliveryId() + "/deliver",
                new HttpEntity<>(bearer(volunteer.token())), Map.class);
        String deliveryOtp = (String) ((Map<String, Object>) restTemplate.postForEntity(
                "/api/v1/deliveries/" + claim.deliveryId() + "/delivery-otp", new HttpEntity<>(bearer(ngo.token())), Map.class).getBody().get("data")).get("otp");
        restTemplate.postForEntity("/api/v1/deliveries/" + claim.deliveryId() + "/verify",
                new HttpEntity<>(new VerifyDeliveryRequest(deliveryOtp, "Done"), bearer(ngo.token())), Map.class);

        // 3. Notifications: Provider & NGO have their own scoped notifications and unread counts
        ResponseEntity<Map> ngoNotifs = restTemplate.exchange(
                "/api/v1/notifications?unreadOnly=true", HttpMethod.GET, new HttpEntity<>(bearer(ngo.token())), Map.class);
        assertThat(ngoNotifs.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> ngoNotifItems = (List<Map<String, Object>>) ((Map<String, Object>) ngoNotifs.getBody().get("data")).get("content");
        assertThat(ngoNotifItems).isNotEmpty();
        assertThat(ngoNotifItems).anyMatch(n -> "DELIVERY_ARRIVED".equals(n.get("type")));
        assertThat(ngoNotifItems).allMatch(n -> Boolean.FALSE.equals(n.get("isRead")));

        UUID ngoNotifId = UUID.fromString((String) ngoNotifItems.get(0).get("id"));

        ResponseEntity<Map> ngoUnreadBefore = restTemplate.exchange(
                "/api/v1/notifications/unread-count", HttpMethod.GET, new HttpEntity<>(bearer(ngo.token())), Map.class);
        long initialUnread = ((Number) ((Map<String, Object>) ngoUnreadBefore.getBody().get("data")).get("unreadCount")).longValue();
        assertThat(initialUnread).isEqualTo(ngoNotifItems.size());

        // Provider CANNOT mark NGO's notification as read -> 403 FORBIDDEN
        ResponseEntity<Map> crossUserRead = restTemplate.exchange(
                "/api/v1/notifications/" + ngoNotifId + "/read",
                HttpMethod.PATCH,
                new HttpEntity<>(bearer(provider.token())),
                Map.class
        );
        assertThat(crossUserRead.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // NGO marks one notification as read -> unread count drops by 1
        ResponseEntity<Map> markOne = restTemplate.exchange(
                "/api/v1/notifications/" + ngoNotifId + "/read",
                HttpMethod.PATCH,
                new HttpEntity<>(bearer(ngo.token())),
                Map.class
        );
        assertThat(markOne.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) markOne.getBody().get("data")).get("isRead")).isEqualTo(true);

        ResponseEntity<Map> ngoUnreadAfterOne = restTemplate.exchange(
                "/api/v1/notifications/unread-count", HttpMethod.GET, new HttpEntity<>(bearer(ngo.token())), Map.class);
        assertThat(((Number) ((Map<String, Object>) ngoUnreadAfterOne.getBody().get("data")).get("unreadCount")).longValue())
                .isEqualTo(initialUnread - 1);

        // NGO marks all remaining unread notifications as read -> unread count becomes 0, history still intact
        ResponseEntity<Map> markAll = restTemplate.exchange(
                "/api/v1/notifications/read-all", HttpMethod.PATCH, new HttpEntity<>(bearer(ngo.token())), Map.class);
        assertThat(markAll.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Number) ((Map<String, Object>) markAll.getBody().get("data")).get("markedCount")).intValue())
                .isEqualTo((int) (initialUnread - 1));

        ResponseEntity<Map> history = restTemplate.exchange(
                "/api/v1/notifications?unreadOnly=false", HttpMethod.GET, new HttpEntity<>(bearer(ngo.token())), Map.class);
        List<?> allHistory = (List<?>) ((Map<String, Object>) history.getBody().get("data")).get("content");
        assertThat(allHistory.size()).isEqualTo(ngoNotifItems.size());

        // 4. Admin: view users without passwordHash, reject pending org, view organizations, donations, claims, audit logs & stats
        ResponseEntity<Map> adminUsers = restTemplate.exchange(
                "/api/v1/admin/users?role=PROVIDER", HttpMethod.GET, new HttpEntity<>(bearer(adminToken)), Map.class);
        assertThat(adminUsers.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> userItems = (List<Map<String, Object>>) ((Map<String, Object>) adminUsers.getBody().get("data")).get("content");
        assertThat(userItems).isNotEmpty();
        assertThat(userItems).allSatisfy(u -> assertThat(u).doesNotContainKeys("passwordHash", "password"));

        // Admin suspends pendingOrg user
        ResponseEntity<Map> suspendResp = restTemplate.exchange(
                "/api/v1/admin/users/" + pendingOrg.userId() + "/status",
                HttpMethod.PATCH,
                new HttpEntity<>(new UpdateUserStatusRequest(AccountStatus.SUSPENDED, "Incomplete documentation"), bearer(adminToken)),
                Map.class
        );
        assertThat(suspendResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) suspendResp.getBody().get("data")).get("accountStatus")).isEqualTo("SUSPENDED");

        // Admin rejects pendingOrg via HTTP
        ResponseEntity<Map> rejectOrgResp = restTemplate.postForEntity(
                "/api/v1/admin/verifications/ORGANIZATION/" + pendingOrg.orgId() + "/reject",
                new HttpEntity<>(new VerificationDecisionRequest("Certificate expired"), bearer(adminToken)),
                Map.class
        );
        assertThat(rejectOrgResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) rejectOrgResp.getBody().get("data")).get("verificationStatus")).isEqualTo("REJECTED");

        // Admin views organizations filtered by REJECTED
        ResponseEntity<Map> adminOrgs = restTemplate.exchange(
                "/api/v1/admin/organizations?verificationStatus=REJECTED",
                HttpMethod.GET,
                new HttpEntity<>(bearer(adminToken)),
                Map.class
        );
        assertThat(adminOrgs.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> orgItems = (List<Map<String, Object>>) ((Map<String, Object>) adminOrgs.getBody().get("data")).get("content");
        assertThat(orgItems).anyMatch(o -> pendingOrg.orgId().toString().equals(o.get("id")));

        // Admin views donations (including COMPLETED) and claims (without exposing plaintext OTPs)
        ResponseEntity<Map> adminDonations = restTemplate.exchange(
                "/api/v1/admin/donations?status=COMPLETED",
                HttpMethod.GET,
                new HttpEntity<>(bearer(adminToken)),
                Map.class
        );
        assertThat(adminDonations.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> donItems = (List<Map<String, Object>>) ((Map<String, Object>) adminDonations.getBody().get("data")).get("content");
        assertThat(donItems).anyMatch(d -> donationId.toString().equals(d.get("id")));

        ResponseEntity<Map> adminClaims = restTemplate.exchange(
                "/api/v1/admin/claims?donationId=" + donationId,
                HttpMethod.GET,
                new HttpEntity<>(bearer(adminToken)),
                Map.class
        );
        assertThat(adminClaims.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> claimItems = (List<Map<String, Object>>) ((Map<String, Object>) adminClaims.getBody().get("data")).get("content");
        assertThat(claimItems).hasSize(1);
        assertThat(claimItems.get(0)).doesNotContainKeys("pickupOtp", "deliveryOtp", "pickupOtpHash", "deliveryOtpHash");

        // Admin views audit logs & platform analytics summary
        ResponseEntity<Map> auditLogsResp = restTemplate.exchange(
                "/api/v1/admin/audit-logs?entityType=USER&entityId=" + pendingOrg.userId(),
                HttpMethod.GET,
                new HttpEntity<>(bearer(adminToken)),
                Map.class
        );
        assertThat(auditLogsResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> auditItems = (List<Map<String, Object>>) ((Map<String, Object>) auditLogsResp.getBody().get("data")).get("content");
        assertThat(auditItems).isNotEmpty();

        ResponseEntity<Map> statsResp = restTemplate.exchange(
                "/api/v1/admin/analytics/summary",
                HttpMethod.GET,
                new HttpEntity<>(bearer(adminToken)),
                Map.class
        );
        assertThat(statsResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> stats = (Map<String, Object>) statsResp.getBody().get("data");
        assertThat(((Number) stats.get("totalUsers")).longValue()).isGreaterThanOrEqualTo(5L);
        assertThat(((Number) stats.get("totalOrganizations")).longValue()).isGreaterThanOrEqualTo(3L);
        assertThat(((Number) stats.get("completedDonations")).longValue()).isGreaterThanOrEqualTo(1L);
        assertThat(((Number) stats.get("totalUnitsRescued")).longValue()).isGreaterThanOrEqualTo(25L);
        assertThat(((Number) stats.get("verifiedDeliveries")).longValue()).isGreaterThanOrEqualTo(1L);
    }

    @SuppressWarnings("unchecked")
    private UUID createDonation(String providerToken, String foodName, int qty) {
        Instant now = Instant.now();
        CreateDonationRequest req = new CreateDonationRequest(
                null,
                foodName,
                "Fresh food",
                FoodCategory.COOKED_MEAL,
                DietaryType.VEG,
                qty,
                QuantityUnit.SERVINGS,
                now.minus(1, ChronoUnit.HOURS),
                now.plus(6, ChronoUnit.HOURS),
                now.plus(4, ChronoUnit.HOURS),
                "10 Main Rd",
                "Pune",
                "Maharashtra",
                null,
                null,
                null,
                "Keep hot",
                true,
                ClaimApprovalPolicy.AUTO_APPROVE
        );
        ResponseEntity<Map> resp = restTemplate.postForEntity("/api/v1/donations", new HttpEntity<>(req, bearer(providerToken)), Map.class);
        return UUID.fromString((String) ((Map<String, Object>) resp.getBody().get("data")).get("id"));
    }

    @SuppressWarnings("unchecked")
    private ClaimInfo createClaim(String ngoToken, UUID donationId, int qty) {
        ResponseEntity<Map> resp = restTemplate.postForEntity(
                "/api/v1/donations/" + donationId + "/claims",
                new HttpEntity<>(new CreateClaimRequest(qty, "Sending rider"), bearer(ngoToken)),
                Map.class
        );
        Map<String, Object> data = (Map<String, Object>) resp.getBody().get("data");
        return new ClaimInfo(
                UUID.fromString((String) data.get("id")),
                UUID.fromString((String) data.get("deliveryId"))
        );
    }

    private User createAdmin() {
        return userRepository.save(User.builder()
                .email("admin-gov-" + UUID.randomUUID() + "@test.com")
                .passwordHash(passwordEncoder.encode("StrongPass!123"))
                .fullName("Platform Admin")
                .phone("+91-9000000005")
                .role(UserRole.ADMIN)
                .accountStatus(AccountStatus.ACTIVE)
                .build());
    }

    private OrgAuth registerAndVerifyOrg(String email, UserRole role, String name, ProviderSubtype subtype, UUID adminId) {
        OrgAuth auth = registerOrgOnly(email, role, name, subtype);
        adminVerificationService.approve(VerificationTargetType.ORGANIZATION, auth.orgId(), adminId);
        return auth;
    }

    @SuppressWarnings("unchecked")
    private OrgAuth registerOrgOnly(String email, UserRole role, String name, ProviderSubtype subtype) {
        RegisterRequest req = new RegisterRequest(
                email,
                "StrongPass!123",
                "Org User",
                "+91-9876543210",
                role,
                new OrganizationRegistrationRequest(
                        name,
                        subtype,
                        "REG-" + UUID.randomUUID().toString().substring(0, 8),
                        "123 Street",
                        "Pune",
                        "411001",
                        role == UserRole.PROVIDER ? "09:00-22:00" : null,
                        role == UserRole.NGO ? 15 : null,
                        role == UserRole.NGO ? 100 : null
                ),
                null
        );
        ResponseEntity<Map> regResp = restTemplate.postForEntity("/api/v1/auth/register", req, Map.class);
        UUID userId = UUID.fromString((String) ((Map<String, Object>) regResp.getBody().get("data")).get("userId"));
        String token = login(email);
        ResponseEntity<Map> myOrgs = restTemplate.exchange("/api/v1/organizations/my", HttpMethod.GET, new HttpEntity<>(bearer(token)), Map.class);
        Map<String, Object> first = (Map<String, Object>) ((List<?>) myOrgs.getBody().get("data")).get(0);
        UUID orgId = UUID.fromString((String) ((Map<String, Object>) first.get("organization")).get("id"));
        return new OrgAuth(token, userId, orgId);
    }

    @SuppressWarnings("unchecked")
    private VolAuth registerAndVerifyVolunteer(String email, UUID adminId) {
        RegisterRequest req = new RegisterRequest(
                email,
                "StrongPass!123",
                "Volunteer Tester",
                "+91-9876501234",
                UserRole.VOLUNTEER,
                null,
                new VolunteerRegistrationRequest("Pune", "411001", VehicleType.TWO_WHEELER, new BigDecimal("20.0"))
        );
        restTemplate.postForEntity("/api/v1/auth/register", req, Map.class);
        String token = login(email);
        ResponseEntity<Map> profileResp = restTemplate.exchange("/api/v1/volunteers/me", HttpMethod.GET, new HttpEntity<>(bearer(token)), Map.class);
        UUID profileId = UUID.fromString((String) ((Map<String, Object>) profileResp.getBody().get("data")).get("id"));
        adminVerificationService.approve(VerificationTargetType.VOLUNTEER, profileId, adminId);

        restTemplate.exchange(
                "/api/v1/volunteers/me/availability",
                HttpMethod.PATCH,
                new HttpEntity<>(new UpdateAvailabilityRequest(AvailabilityStatus.AVAILABLE), bearer(token)),
                Map.class
        );
        return new VolAuth(token, profileId);
    }

    @SuppressWarnings("unchecked")
    private String login(String email) {
        ResponseEntity<Map> loginResp = restTemplate.postForEntity(
                "/api/v1/auth/login", new LoginRequest(email, "StrongPass!123"), Map.class);
        return (String) ((Map<String, Object>) loginResp.getBody().get("data")).get("accessToken");
    }

    private HttpHeaders bearer(String token) {
        HttpHeaders h = new HttpHeaders();
        h.setBearerAuth(token);
        return h;
    }

    private record OrgAuth(String token, UUID userId, UUID orgId) {
    }

    private record VolAuth(String token, UUID profileId) {
    }

    private record ClaimInfo(UUID claimId, UUID deliveryId) {
    }
}
