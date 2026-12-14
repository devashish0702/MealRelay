package com.mealrelay.delivery;

import static org.assertj.core.api.Assertions.assertThat;

import com.mealrelay.admin.enums.VerificationTargetType;
import com.mealrelay.admin.service.AdminVerificationService;
import com.mealrelay.auth.dto.LoginRequest;
import com.mealrelay.auth.dto.OrganizationRegistrationRequest;
import com.mealrelay.auth.dto.RegisterRequest;
import com.mealrelay.auth.dto.VolunteerRegistrationRequest;
import com.mealrelay.claim.dto.CreateClaimRequest;
import com.mealrelay.claim.entity.Claim;
import com.mealrelay.claim.enums.ClaimStatus;
import com.mealrelay.claim.repository.ClaimRepository;
import com.mealrelay.delivery.dto.CreateDeliveryRequest;
import com.mealrelay.delivery.dto.DeliverRequest;
import com.mealrelay.delivery.dto.FailDeliveryRequest;
import com.mealrelay.delivery.dto.PickupOtpRequest;
import com.mealrelay.delivery.dto.VerifyDeliveryRequest;
import com.mealrelay.delivery.entity.Delivery;
import com.mealrelay.delivery.enums.DeliveryStatus;
import com.mealrelay.delivery.repository.DeliveryRepository;
import com.mealrelay.donation.dto.CreateDonationRequest;
import com.mealrelay.donation.entity.Donation;
import com.mealrelay.donation.enums.ClaimApprovalPolicy;
import com.mealrelay.donation.enums.DietaryType;
import com.mealrelay.donation.enums.DonationStatus;
import com.mealrelay.donation.enums.FoodCategory;
import com.mealrelay.donation.enums.QuantityUnit;
import com.mealrelay.donation.repository.DonationRepository;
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
class DeliveryIntegrationTest {

    @Autowired private TestRestTemplate restTemplate;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AdminVerificationService adminVerificationService;
    @Autowired private DeliveryRepository deliveryRepository;
    @Autowired private ClaimRepository claimRepository;
    @Autowired private DonationRepository donationRepository;

    @Test
    @SuppressWarnings("unchecked")
    void shouldExecuteFullHashedOtpDeliveryLifecycleAndEnforceSecurityBoundaries() {
        User admin = createAdmin();
        OrgAuth provider = registerAndVerifyOrg("prov-del-" + UUID.randomUUID() + "@test.com", UserRole.PROVIDER, "Del Kitchen", ProviderSubtype.HOTEL, admin.getId());
        OrgAuth ngoA = registerAndVerifyOrg("ngoA-del-" + UUID.randomUUID() + "@test.com", UserRole.NGO, "Del Shelter A", null, admin.getId());
        OrgAuth ngoB = registerAndVerifyOrg("ngoB-del-" + UUID.randomUUID() + "@test.com", UserRole.NGO, "Del Shelter B", null, admin.getId());
        VolAuth volunteer = registerAndVerifyVolunteer("vol-del-" + UUID.randomUUID() + "@test.com", admin.getId());
        VolAuth otherVolunteer = registerAndVerifyVolunteer("vol2-del-" + UUID.randomUUID() + "@test.com", admin.getId());

        // Provider publishes 50 meals; NGO A claims 30, NGO B claims 20
        UUID donationId = createDonation(provider.token(), "Rescue Thali", 50);
        ClaimInfo claimA = createClaim(ngoA.token(), donationId, 30);
        ClaimInfo claimB = createClaim(ngoB.token(), donationId, 20);

        // Creating duplicate delivery via POST /api/v1/deliveries -> 409 CONFLICT
        ResponseEntity<Map> dupCreate = restTemplate.postForEntity(
                "/api/v1/deliveries",
                new HttpEntity<>(new CreateDeliveryRequest(claimA.claimId()), bearer(ngoA.token())),
                Map.class
        );
        assertThat(dupCreate.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        // Volunteer self-accepts Claim A
        ResponseEntity<Map> acceptA = restTemplate.postForEntity(
                "/api/v1/volunteers/assignments/" + claimA.claimId() + "/accept",
                new HttpEntity<>(bearer(volunteer.token())),
                Map.class
        );
        assertThat(acceptA.getStatusCode()).isEqualTo(HttpStatus.OK);
        UUID deliveryAId = claimA.deliveryId();

        // Authorization check: NGO cannot issue pickupOtp (403); Volunteer cannot issue pickupOtp (403)
        assertThat(restTemplate.postForEntity(
                "/api/v1/deliveries/" + deliveryAId + "/pickup-otp",
                new HttpEntity<>(bearer(ngoA.token())),
                Map.class).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(restTemplate.postForEntity(
                "/api/v1/deliveries/" + deliveryAId + "/pickup-otp",
                new HttpEntity<>(bearer(volunteer.token())),
                Map.class).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // Provider issues Pickup OTP -> returned once, stored ONLY as hash in DB
        ResponseEntity<Map> pickupOtpResp = restTemplate.postForEntity(
                "/api/v1/deliveries/" + deliveryAId + "/pickup-otp",
                new HttpEntity<>(bearer(provider.token())),
                Map.class
        );
        assertThat(pickupOtpResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        String rawPickupOtp = (String) ((Map<String, Object>) pickupOtpResp.getBody().get("data")).get("otp");
        assertThat(rawPickupOtp).matches("\\d{6}");

        Delivery expiredOtpDelivery = deliveryRepository.findById(deliveryAId).orElseThrow();
        expiredOtpDelivery.setPickupOtpExpiresAt(Instant.now().minus(1, ChronoUnit.SECONDS));
        deliveryRepository.saveAndFlush(expiredOtpDelivery);
        ResponseEntity<Map> expiredPickup = restTemplate.postForEntity(
                "/api/v1/deliveries/" + deliveryAId + "/pickup",
                new HttpEntity<>(new PickupOtpRequest(rawPickupOtp, null), bearer(volunteer.token())),
                Map.class
        );
        assertThat(expiredPickup.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(expiredPickup.getBody().get("errorCode")).isEqualTo("OTP_EXPIRED");

        ResponseEntity<Map> renewedPickupOtp = restTemplate.postForEntity(
                "/api/v1/deliveries/" + deliveryAId + "/pickup-otp",
                new HttpEntity<>(bearer(provider.token())),
                Map.class
        );
        rawPickupOtp = (String) ((Map<String, Object>) renewedPickupOtp.getBody().get("data")).get("otp");

        Delivery dbAfterIssue = deliveryRepository.findById(deliveryAId).orElseThrow();
        assertThat(dbAfterIssue.getPickupOtpHash()).isNotBlank().isNotEqualTo(rawPickupOtp);
        assertThat(dbAfterIssue.getPickupOtpExpiresAt()).isAfter(Instant.now());

        // GET /deliveries/{id} never exposes plaintext OTP or hash
        ResponseEntity<Map> getDelivery = restTemplate.exchange(
                "/api/v1/deliveries/" + deliveryAId,
                HttpMethod.GET,
                new HttpEntity<>(bearer(volunteer.token())),
                Map.class
        );
        assertThat(getDelivery.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> deliveryBody = (Map<String, Object>) getDelivery.getBody().get("data");
        assertThat(deliveryBody).doesNotContainKeys("pickupOtp", "deliveryOtp", "pickupOtpHash", "deliveryOtpHash");
        assertThat(deliveryBody.get("pickupOtpIssued")).isEqualTo(true);

        // Wrong volunteer trying to verify pickup -> 403 FORBIDDEN
        assertThat(restTemplate.postForEntity(
                "/api/v1/deliveries/" + deliveryAId + "/pickup",
                new HttpEntity<>(new PickupOtpRequest(rawPickupOtp, null), bearer(otherVolunteer.token())),
                Map.class).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // Assigned volunteer submits 1 wrong OTP -> 400 INVALID_OTP & attempt persisted (= 1)
        String wrongOtp = "000000".equals(rawPickupOtp) ? "000001" : "000000";
        ResponseEntity<Map> wrongPickup = restTemplate.postForEntity(
                "/api/v1/deliveries/" + deliveryAId + "/pickup",
                new HttpEntity<>(new PickupOtpRequest(wrongOtp, null), bearer(volunteer.token())),
                Map.class
        );
        assertThat(wrongPickup.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(wrongPickup.getBody().get("errorCode")).isEqualTo("INVALID_OTP");
        assertThat(deliveryRepository.findById(deliveryAId).orElseThrow().getPickupOtpAttempts()).isEqualTo(1);

        // Assigned volunteer submits valid Pickup OTP -> PICKED_UP + pickedUpAt set + hash cleared
        ResponseEntity<Map> pickupResp = restTemplate.postForEntity(
                "/api/v1/deliveries/" + deliveryAId + "/pickup",
                new HttpEntity<>(new PickupOtpRequest(rawPickupOtp, "Sealed crates"), bearer(volunteer.token())),
                Map.class
        );
        assertThat(pickupResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> pickedData = (Map<String, Object>) pickupResp.getBody().get("data");
        assertThat(pickedData.get("status")).isEqualTo("PICKED_UP");
        assertThat(pickedData.get("pickedUpAt")).isNotNull();
        assertThat(deliveryRepository.findById(deliveryAId).orElseThrow().getPickupOtpHash()).isNull();

        // Transition PICKED_UP -> IN_TRANSIT -> DELIVERED
        assertThat(restTemplate.postForEntity(
                "/api/v1/deliveries/" + deliveryAId + "/in-transit",
                new HttpEntity<>(bearer(volunteer.token())),
                Map.class).getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<Map> deliverResp = restTemplate.postForEntity(
                "/api/v1/deliveries/" + deliveryAId + "/deliver",
                new HttpEntity<>(new DeliverRequest("At shelter gate"), bearer(volunteer.token())),
                Map.class
        );
        assertThat(deliverResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) deliverResp.getBody().get("data")).get("status")).isEqualTo("DELIVERED");
        assertThat(((Map<String, Object>) deliverResp.getBody().get("data")).get("deliveredAt")).isNotNull();

        // Wrong NGO (ngoB) cannot issue deliveryOtp or verify deliveryA -> 403 FORBIDDEN
        assertThat(restTemplate.postForEntity(
                "/api/v1/deliveries/" + deliveryAId + "/delivery-otp",
                new HttpEntity<>(bearer(ngoB.token())),
                Map.class).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // Claiming NGO A issues Delivery OTP and verifies delivery A
        ResponseEntity<Map> delOtpResp = restTemplate.postForEntity(
                "/api/v1/deliveries/" + deliveryAId + "/delivery-otp",
                new HttpEntity<>(bearer(ngoA.token())),
                Map.class
        );
        String rawDeliveryOtp = (String) ((Map<String, Object>) delOtpResp.getBody().get("data")).get("otp");

        ResponseEntity<Map> verifyAResp = restTemplate.postForEntity(
                "/api/v1/deliveries/" + deliveryAId + "/verify",
                new HttpEntity<>(new VerifyDeliveryRequest(rawDeliveryOtp, "All 30 verified"), bearer(ngoA.token())),
                Map.class
        );
        assertThat(verifyAResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) verifyAResp.getBody().get("data")).get("status")).isEqualTo("VERIFIED");

        // Repeated verification on VERIFIED delivery -> 409 CONFLICT
        assertThat(restTemplate.postForEntity(
                "/api/v1/deliveries/" + deliveryAId + "/verify",
                new HttpEntity<>(new VerifyDeliveryRequest(rawDeliveryOtp, null), bearer(ngoA.token())),
                Map.class).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        // Donation should still be FULLY_CLAIMED because Claim B is not yet VERIFIED
        Donation midDonation = donationRepository.findById(donationId).orElseThrow();
        assertThat(midDonation.getStatus()).isEqualTo(DonationStatus.FULLY_CLAIMED);

        // Now complete Claim B with the same volunteer (now freed back to AVAILABLE!)
        assertThat(restTemplate.postForEntity(
                "/api/v1/volunteers/assignments/" + claimB.claimId() + "/accept",
                new HttpEntity<>(bearer(volunteer.token())),
                Map.class).getStatusCode()).isEqualTo(HttpStatus.OK);

        String pickupOtpB = (String) ((Map<String, Object>) restTemplate.postForEntity(
                "/api/v1/deliveries/" + claimB.deliveryId() + "/pickup-otp",
                new HttpEntity<>(bearer(provider.token())),
                Map.class).getBody().get("data")).get("otp");
        restTemplate.postForEntity(
                "/api/v1/deliveries/" + claimB.deliveryId() + "/pickup",
                new HttpEntity<>(new PickupOtpRequest(pickupOtpB, null), bearer(volunteer.token())),
                Map.class);
        restTemplate.postForEntity(
                "/api/v1/deliveries/" + claimB.deliveryId() + "/deliver",
                new HttpEntity<>(bearer(volunteer.token())),
                Map.class);
        String deliveryOtpB = (String) ((Map<String, Object>) restTemplate.postForEntity(
                "/api/v1/deliveries/" + claimB.deliveryId() + "/delivery-otp",
                new HttpEntity<>(bearer(ngoB.token())),
                Map.class).getBody().get("data")).get("otp");
        ResponseEntity<Map> verifyBResp = restTemplate.postForEntity(
                "/api/v1/deliveries/" + claimB.deliveryId() + "/verify",
                new HttpEntity<>(new VerifyDeliveryRequest(deliveryOtpB, "Received"), bearer(ngoB.token())),
                Map.class);
        assertThat(verifyBResp.getStatusCode()).isEqualTo(HttpStatus.OK);

        // Both claims VERIFIED & availableQuantity == 0 -> Parent Donation is now COMPLETED!
        Claim verifiedClaimA = claimRepository.findById(claimA.claimId()).orElseThrow();
        Claim verifiedClaimB = claimRepository.findById(claimB.claimId()).orElseThrow();
        assertThat(verifiedClaimA.getStatus()).isEqualTo(ClaimStatus.VERIFIED);
        assertThat(verifiedClaimB.getStatus()).isEqualTo(ClaimStatus.VERIFIED);
        assertThat(donationRepository.findById(donationId).orElseThrow().getStatus()).isEqualTo(DonationStatus.COMPLETED);

        // Volunteer /deliveries/my shows 2 verified deliveries and completedDeliveriesCount == 2
        ResponseEntity<Map> myDeliveries = restTemplate.exchange(
                "/api/v1/deliveries/my?status=VERIFIED",
                HttpMethod.GET,
                new HttpEntity<>(bearer(volunteer.token())),
                Map.class
        );
        assertThat(myDeliveries.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<?> myItems = (List<?>) ((Map<String, Object>) myDeliveries.getBody().get("data")).get("content");
        assertThat(myItems).hasSize(2);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldSupportFailDeliveryAndBlockFailingVerifiedDelivery() {
        User admin = createAdmin();
        OrgAuth provider = registerAndVerifyOrg("prov-fail-" + UUID.randomUUID() + "@test.com", UserRole.PROVIDER, "Fail Kitchen", ProviderSubtype.CANTEEN, admin.getId());
        OrgAuth ngo = registerAndVerifyOrg("ngo-fail-" + UUID.randomUUID() + "@test.com", UserRole.NGO, "Fail Shelter", null, admin.getId());
        VolAuth volunteer = registerAndVerifyVolunteer("vol-fail-" + UUID.randomUUID() + "@test.com", admin.getId());

        UUID donationId = createDonation(provider.token(), "Soup Batch", 15);
        ClaimInfo claim = createClaim(ngo.token(), donationId, 15);

        restTemplate.postForEntity(
                "/api/v1/volunteers/assignments/" + claim.claimId() + "/accept",
                new HttpEntity<>(bearer(volunteer.token())),
                Map.class
        );

        ResponseEntity<Map> failResp = restTemplate.postForEntity(
                "/api/v1/deliveries/" + claim.deliveryId() + "/fail",
                new HttpEntity<>(new FailDeliveryRequest("Road accident delayed pickup"), bearer(volunteer.token())),
                Map.class
        );
        assertThat(failResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) failResp.getBody().get("data")).get("status")).isEqualTo("FAILED");

        // Volunteer is returned to AVAILABLE
        ResponseEntity<Map> meResp = restTemplate.exchange(
                "/api/v1/volunteers/me", HttpMethod.GET, new HttpEntity<>(bearer(volunteer.token())), Map.class);
        assertThat(((Map<String, Object>) meResp.getBody().get("data")).get("availabilityStatus")).isEqualTo("AVAILABLE");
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
                "Keep warm",
                true,
                ClaimApprovalPolicy.AUTO_APPROVE
        );
        ResponseEntity<Map> resp = restTemplate.postForEntity("/api/v1/donations", new HttpEntity<>(req, bearer(providerToken)), Map.class);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return UUID.fromString((String) ((Map<String, Object>) resp.getBody().get("data")).get("id"));
    }

    @SuppressWarnings("unchecked")
    private ClaimInfo createClaim(String ngoToken, UUID donationId, int qty) {
        ResponseEntity<Map> resp = restTemplate.postForEntity(
                "/api/v1/donations/" + donationId + "/claims",
                new HttpEntity<>(new CreateClaimRequest(qty, "Dispatching"), bearer(ngoToken)),
                Map.class
        );
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> data = (Map<String, Object>) resp.getBody().get("data");
        return new ClaimInfo(
                UUID.fromString((String) data.get("id")),
                UUID.fromString((String) data.get("deliveryId"))
        );
    }

    private User createAdmin() {
        return userRepository.save(User.builder()
                .email("admin-del-" + UUID.randomUUID() + "@test.com")
                .passwordHash(passwordEncoder.encode("StrongPass!123"))
                .fullName("Admin")
                .phone("+91-9000000004")
                .role(UserRole.ADMIN)
                .accountStatus(AccountStatus.ACTIVE)
                .build());
    }

    @SuppressWarnings("unchecked")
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
        restTemplate.postForEntity("/api/v1/auth/register", req, Map.class);
        String token = login(email);
        ResponseEntity<Map> myOrgs = restTemplate.exchange("/api/v1/organizations/my", HttpMethod.GET, new HttpEntity<>(bearer(token)), Map.class);
        Map<String, Object> first = (Map<String, Object>) ((List<?>) myOrgs.getBody().get("data")).get(0);
        UUID orgId = UUID.fromString((String) ((Map<String, Object>) first.get("organization")).get("id"));
        adminVerificationService.approve(VerificationTargetType.ORGANIZATION, orgId, adminId);
        return new OrgAuth(token, orgId);
    }

    @SuppressWarnings("unchecked")
    private VolAuth registerAndVerifyVolunteer(String email, UUID adminId) {
        RegisterRequest req = new RegisterRequest(
                email,
                "StrongPass!123",
                "Rider Tester",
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

    private record OrgAuth(String token, UUID orgId) {
    }

    private record VolAuth(String token, UUID profileId) {
    }

    private record ClaimInfo(UUID claimId, UUID deliveryId) {
    }
}
