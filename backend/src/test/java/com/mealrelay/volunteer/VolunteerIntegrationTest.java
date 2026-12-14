package com.mealrelay.volunteer;

import static org.assertj.core.api.Assertions.assertThat;

import com.mealrelay.admin.enums.VerificationTargetType;
import com.mealrelay.admin.service.AdminVerificationService;
import com.mealrelay.auth.dto.LoginRequest;
import com.mealrelay.auth.dto.OrganizationRegistrationRequest;
import com.mealrelay.auth.dto.RegisterRequest;
import com.mealrelay.auth.dto.VolunteerRegistrationRequest;
import com.mealrelay.claim.dto.CreateClaimRequest;
import com.mealrelay.delivery.entity.Delivery;
import com.mealrelay.delivery.enums.DeliveryStatus;
import com.mealrelay.delivery.repository.DeliveryRepository;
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
import com.mealrelay.volunteer.dto.AssignVolunteerRequest;
import com.mealrelay.volunteer.dto.ReleaseAssignmentRequest;
import com.mealrelay.volunteer.dto.UpdateAvailabilityRequest;
import com.mealrelay.volunteer.dto.UpdateVolunteerProfileRequest;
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
class VolunteerIntegrationTest {

    @Autowired private TestRestTemplate restTemplate;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AdminVerificationService adminVerificationService;
    @Autowired private DeliveryRepository deliveryRepository;

    @Test
    @SuppressWarnings("unchecked")
    void shouldEnforceRoleAuthorizationVerificationAvailabilityAndAssignmentLifecycle() {
        User admin = createAdmin();
        OrgAuth provider = registerAndVerifyOrg("prov-vol-" + UUID.randomUUID() + "@test.com", UserRole.PROVIDER, "Pune Kitchen", ProviderSubtype.RESTAURANT, admin.getId());
        OrgAuth ngo = registerAndVerifyOrg("ngo-vol-" + UUID.randomUUID() + "@test.com", UserRole.NGO, "Pune Shelter", null, admin.getId());
        VolAuth volA = registerVolunteerOnly("volA-" + UUID.randomUUID() + "@test.com", "Pune");
        VolAuth volB = registerVolunteerOnly("volB-" + UUID.randomUUID() + "@test.com", "Pune");

        // 1. Only VOLUNTEER users can access /volunteers/me and /volunteers/tasks/open
        ResponseEntity<Map> providerBlocked = restTemplate.exchange(
                "/api/v1/volunteers/me", HttpMethod.GET, new HttpEntity<>(bearer(provider.token())), Map.class);
        assertThat(providerBlocked.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        ResponseEntity<Map> ngoBlocked = restTemplate.exchange(
                "/api/v1/volunteers/tasks/open", HttpMethod.GET, new HttpEntity<>(bearer(ngo.token())), Map.class);
        assertThat(ngoBlocked.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // 2. Unverified volunteer can view/update own profile, but cannot toggle availability or view open tasks
        ResponseEntity<Map> updateProfileResp = restTemplate.exchange(
                "/api/v1/volunteers/me",
                HttpMethod.PUT,
                new HttpEntity<>(new UpdateVolunteerProfileRequest("Pune", "411002", null, null, VehicleType.TWO_WHEELER, new BigDecimal("25.0")), bearer(volA.token())),
                Map.class
        );
        assertThat(updateProfileResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) updateProfileResp.getBody().get("data")).get("pincode")).isEqualTo("411002");

        ResponseEntity<Map> unverifiedAvail = restTemplate.exchange(
                "/api/v1/volunteers/me/availability",
                HttpMethod.PATCH,
                new HttpEntity<>(new UpdateAvailabilityRequest(AvailabilityStatus.AVAILABLE), bearer(volA.token())),
                Map.class
        );
        assertThat(unverifiedAvail.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(unverifiedAvail.getBody().get("errorCode")).isEqualTo("ACCOUNT_NOT_VERIFIED");

        ResponseEntity<Map> unverifiedOpen = restTemplate.exchange(
                "/api/v1/volunteers/tasks/open", HttpMethod.GET, new HttpEntity<>(bearer(volA.token())), Map.class);
        assertThat(unverifiedOpen.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // 3. Admin verifies volA and volB via HTTP Admin API -> VOLUNTEER targetType
        String adminToken = login(admin.getEmail());
        ResponseEntity<Map> pendingVols = restTemplate.exchange(
                "/api/v1/admin/verifications/pending?targetType=VOLUNTEER",
                HttpMethod.GET,
                new HttpEntity<>(bearer(adminToken)),
                Map.class
        );
        assertThat(pendingVols.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> pendingItems = (List<Map<String, Object>>) ((Map<String, Object>) pendingVols.getBody().get("data")).get("content");
        assertThat(pendingItems).anyMatch(item -> volA.profileId().toString().equals(item.get("id")));

        ResponseEntity<Map> approveVolA = restTemplate.postForEntity(
                "/api/v1/admin/verifications/VOLUNTEER/" + volA.profileId() + "/approve",
                new HttpEntity<>(bearer(adminToken)),
                Map.class
        );
        assertThat(approveVolA.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) approveVolA.getBody().get("data")).get("verificationStatus")).isEqualTo("VERIFIED");

        adminVerificationService.approve(VerificationTargetType.VOLUNTEER, volB.profileId(), admin.getId());

        // Verified volunteer goes AVAILABLE
        ResponseEntity<Map> availA = restTemplate.exchange(
                "/api/v1/volunteers/me/availability",
                HttpMethod.PATCH,
                new HttpEntity<>(new UpdateAvailabilityRequest(AvailabilityStatus.AVAILABLE), bearer(volA.token())),
                Map.class
        );
        assertThat(availA.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) availA.getBody().get("data")).get("availabilityStatus")).isEqualTo("AVAILABLE");

        // VolB stays OFFLINE initially -> NGO trying to assign offline volunteer must fail (409)
        UUID claimId = createAcceptedClaim(provider.token(), ngo.token(), "Biryani Trays", 30);

        ResponseEntity<Map> assignOfflineResp = restTemplate.postForEntity(
                "/api/v1/volunteers/assignments/" + claimId + "/assign",
                new HttpEntity<>(new AssignVolunteerRequest(volB.userId()), bearer(ngo.token())),
                Map.class
        );
        assertThat(assignOfflineResp.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        // VolB toggles AVAILABLE -> NGO lists available volunteers in Pune and assigns volB
        restTemplate.exchange(
                "/api/v1/volunteers/me/availability",
                HttpMethod.PATCH,
                new HttpEntity<>(new UpdateAvailabilityRequest(AvailabilityStatus.AVAILABLE), bearer(volB.token())),
                Map.class
        );

        ResponseEntity<Map> availListResp = restTemplate.exchange(
                "/api/v1/volunteers/available?city=Pune", HttpMethod.GET, new HttpEntity<>(bearer(ngo.token())), Map.class);
        assertThat(availListResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<?> availList = (List<?>) availListResp.getBody().get("data");
        assertThat(availList.size()).isGreaterThanOrEqualTo(2);

        ResponseEntity<Map> assignVolBResp = restTemplate.postForEntity(
                "/api/v1/volunteers/assignments/" + claimId + "/assign",
                new HttpEntity<>(new AssignVolunteerRequest(volB.userId()), bearer(ngo.token())),
                Map.class
        );
        assertThat(assignVolBResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> assignData = (Map<String, Object>) assignVolBResp.getBody().get("data");
        assertThat(assignData.get("status")).isEqualTo("ASSIGNED");
        assertThat(assignData).doesNotContainKeys("pickupOtp", "deliveryOtp", "pickupOtpHash", "deliveryOtpHash");
        UUID firstAssignmentId = UUID.fromString((String) assignData.get("assignmentId"));

        // Duplicate active assignment on the same claim by volA -> 409 CONFLICT
        ResponseEntity<Map> duplicateClaimAccept = restTemplate.postForEntity(
                "/api/v1/volunteers/assignments/" + claimId + "/accept",
                new HttpEntity<>(bearer(volA.token())),
                Map.class
        );
        assertThat(duplicateClaimAccept.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        // Unauthorized volunteer (volA) tries to reject volB's assignment -> 403 FORBIDDEN
        ResponseEntity<Map> unauthorizedReject = restTemplate.postForEntity(
                "/api/v1/volunteers/assignments/" + firstAssignmentId + "/reject",
                new HttpEntity<>(new ReleaseAssignmentRequest("Not mine"), bearer(volA.token())),
                Map.class
        );
        assertThat(unauthorizedReject.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // VolB rejects ASSIGNED task -> CANCELLED, OTPs cleared, claim back to open pool
        ResponseEntity<Map> rejectResp = restTemplate.postForEntity(
                "/api/v1/volunteers/assignments/" + firstAssignmentId + "/reject",
                new HttpEntity<>(new ReleaseAssignmentRequest("Out of fuel"), bearer(volB.token())),
                Map.class
        );
        assertThat(rejectResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) rejectResp.getBody().get("data")).get("status")).isEqualTo("CANCELLED");

        Delivery reopenedDelivery = deliveryRepository.findByClaimId(claimId).orElseThrow();
        assertThat(reopenedDelivery.getStatus()).isEqualTo(DeliveryStatus.PENDING_ASSIGNMENT);
        assertThat(reopenedDelivery.getPickupOtpHash()).isNull();
        assertThat(reopenedDelivery.getDeliveryOtpHash()).isNull();

        // VolA views open tasks, finds the reopened claim, and self-accepts it
        ResponseEntity<Map> openTasksResp = restTemplate.exchange(
                "/api/v1/volunteers/tasks/open?city=Pune", HttpMethod.GET, new HttpEntity<>(bearer(volA.token())), Map.class);
        assertThat(openTasksResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> openItems = (List<Map<String, Object>>) ((Map<String, Object>) openTasksResp.getBody().get("data")).get("content");
        assertThat(openItems).anyMatch(item -> claimId.toString().equals(item.get("claimId")));

        ResponseEntity<Map> selfAcceptResp = restTemplate.postForEntity(
                "/api/v1/volunteers/assignments/" + claimId + "/accept",
                new HttpEntity<>(bearer(volA.token())),
                Map.class
        );
        assertThat(selfAcceptResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> acceptedData = (Map<String, Object>) selfAcceptResp.getBody().get("data");
        assertThat(acceptedData.get("status")).isEqualTo("ACCEPTED");
        assertThat(acceptedData.get("assignmentMode")).isEqualTo("SELF_ACCEPTED");
        assertThat(acceptedData).doesNotContainKeys("pickupOtp", "deliveryOtp", "pickupOtpHash", "deliveryOtpHash");
        UUID activeAssignmentId = UUID.fromString((String) acceptedData.get("assignmentId"));

        // Verify no plaintext OTPs are stored on Delivery upon assignment
        Delivery activeDelivery = deliveryRepository.findByClaimId(claimId).orElseThrow();
        assertThat(activeDelivery.getStatus()).isEqualTo(DeliveryStatus.ASSIGNED);
        assertThat(activeDelivery.getPickupOtpHash()).isNull();
        assertThat(activeDelivery.getDeliveryOtpHash()).isNull();

        // VolA cannot toggle availability to OFFLINE while BUSY on active assignment -> 409 CONFLICT
        ResponseEntity<Map> busyToggleResp = restTemplate.exchange(
                "/api/v1/volunteers/me/availability",
                HttpMethod.PATCH,
                new HttpEntity<>(new UpdateAvailabilityRequest(AvailabilityStatus.OFFLINE), bearer(volA.token())),
                Map.class
        );
        assertThat(busyToggleResp.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        // VolA views active assignments (1 item) & completed assignments (0 items)
        ResponseEntity<Map> activeList = restTemplate.exchange(
                "/api/v1/volunteers/assignments/active", HttpMethod.GET, new HttpEntity<>(bearer(volA.token())), Map.class);
        assertThat(activeList.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<?> activeItems = (List<?>) ((Map<String, Object>) activeList.getBody().get("data")).get("content");
        assertThat(activeItems).hasSize(1);

        ResponseEntity<Map> completedList = restTemplate.exchange(
                "/api/v1/volunteers/assignments/completed", HttpMethod.GET, new HttpEntity<>(bearer(volA.token())), Map.class);
        assertThat(completedList.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<?> completedItems = (List<?>) ((Map<String, Object>) completedList.getBody().get("data")).get("content");
        assertThat(completedItems).isEmpty();

        // VolA cannot accept a second open claim while already holding an active assignment -> 409 CONFLICT
        UUID secondClaimId = createAcceptedClaim(provider.token(), ngo.token(), "Chapati Boxes", 20);
        ResponseEntity<Map> secondAcceptBlocked = restTemplate.postForEntity(
                "/api/v1/volunteers/assignments/" + secondClaimId + "/accept",
                new HttpEntity<>(bearer(volA.token())),
                Map.class
        );
        assertThat(secondAcceptBlocked.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        // VolA releases activeAssignmentId -> RELEASED and VolA returns to AVAILABLE
        ResponseEntity<Map> releaseResp = restTemplate.postForEntity(
                "/api/v1/volunteers/assignments/" + activeAssignmentId + "/release",
                new HttpEntity<>(new ReleaseAssignmentRequest("Emergency flat tire"), bearer(volA.token())),
                Map.class
        );
        assertThat(releaseResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) releaseResp.getBody().get("data")).get("status")).isEqualTo("RELEASED");

        ResponseEntity<Map> meAfterRelease = restTemplate.exchange(
                "/api/v1/volunteers/me", HttpMethod.GET, new HttpEntity<>(bearer(volA.token())), Map.class);
        assertThat(((Map<String, Object>) meAfterRelease.getBody().get("data")).get("availabilityStatus")).isEqualTo("AVAILABLE");
    }

    @SuppressWarnings("unchecked")
    private UUID createAcceptedClaim(String providerToken, String ngoToken, String foodName, int qty) {
        Instant now = Instant.now();
        CreateDonationRequest donReq = new CreateDonationRequest(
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
        ResponseEntity<Map> donResp = restTemplate.postForEntity(
                "/api/v1/donations", new HttpEntity<>(donReq, bearer(providerToken)), Map.class);
        assertThat(donResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        UUID donationId = UUID.fromString((String) ((Map<String, Object>) donResp.getBody().get("data")).get("id"));

        ResponseEntity<Map> claimResp = restTemplate.postForEntity(
                "/api/v1/donations/" + donationId + "/claims",
                new HttpEntity<>(new CreateClaimRequest(qty, "Volunteer pickup"), bearer(ngoToken)),
                Map.class
        );
        assertThat(claimResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return UUID.fromString((String) ((Map<String, Object>) claimResp.getBody().get("data")).get("id"));
    }

    private User createAdmin() {
        return userRepository.save(User.builder()
                .email("admin-vol-" + UUID.randomUUID() + "@test.com")
                .passwordHash(passwordEncoder.encode("StrongPass!123"))
                .fullName("Admin")
                .phone("+91-9000000003")
                .role(UserRole.ADMIN)
                .accountStatus(AccountStatus.ACTIVE)
                .build());
    }

    private OrgAuth registerAndVerifyOrg(String email, UserRole role, String name, ProviderSubtype subtype, UUID adminId) {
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
        assertThat(regResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        String token = login(email);
        @SuppressWarnings("unchecked")
        ResponseEntity<Map> myOrgs = restTemplate.exchange(
                "/api/v1/organizations/my", HttpMethod.GET, new HttpEntity<>(bearer(token)), Map.class);
        @SuppressWarnings("unchecked")
        Map<String, Object> first = (Map<String, Object>) ((List<?>) myOrgs.getBody().get("data")).get(0);
        @SuppressWarnings("unchecked")
        UUID orgId = UUID.fromString((String) ((Map<String, Object>) first.get("organization")).get("id"));
        adminVerificationService.approve(VerificationTargetType.ORGANIZATION, orgId, adminId);
        return new OrgAuth(token, orgId);
    }

    @SuppressWarnings("unchecked")
    private VolAuth registerVolunteerOnly(String email, String city) {
        RegisterRequest req = new RegisterRequest(
                email,
                "StrongPass!123",
                "Volunteer Tester",
                "+91-9876501234",
                UserRole.VOLUNTEER,
                null,
                new VolunteerRegistrationRequest(city, "411001", VehicleType.BICYCLE, new BigDecimal("15.0"))
        );
        ResponseEntity<Map> regResp = restTemplate.postForEntity("/api/v1/auth/register", req, Map.class);
        assertThat(regResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        UUID userId = UUID.fromString((String) ((Map<String, Object>) regResp.getBody().get("data")).get("userId"));

        String token = login(email);
        ResponseEntity<Map> profileResp = restTemplate.exchange(
                "/api/v1/volunteers/me", HttpMethod.GET, new HttpEntity<>(bearer(token)), Map.class);
        assertThat(profileResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        UUID profileId = UUID.fromString((String) ((Map<String, Object>) profileResp.getBody().get("data")).get("id"));
        return new VolAuth(token, userId, profileId);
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

    private record OrgAuth(String token, UUID orgId) {
    }

    private record VolAuth(String token, UUID userId, UUID profileId) {
    }
}
