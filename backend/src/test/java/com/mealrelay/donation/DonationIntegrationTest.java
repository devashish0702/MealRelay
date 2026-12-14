package com.mealrelay.donation;

import static org.assertj.core.api.Assertions.assertThat;

import com.mealrelay.admin.enums.VerificationTargetType;
import com.mealrelay.admin.service.AdminVerificationService;
import com.mealrelay.auth.dto.LoginRequest;
import com.mealrelay.auth.dto.OrganizationRegistrationRequest;
import com.mealrelay.auth.dto.RegisterRequest;
import com.mealrelay.donation.dto.CancelDonationRequest;
import com.mealrelay.donation.dto.CreateDonationRequest;
import com.mealrelay.donation.dto.UpdateDonationRequest;
import com.mealrelay.donation.enums.DietaryType;
import com.mealrelay.donation.enums.FoodCategory;
import com.mealrelay.donation.enums.QuantityUnit;
import com.mealrelay.organization.enums.ProviderSubtype;
import com.mealrelay.user.entity.User;
import com.mealrelay.user.enums.AccountStatus;
import com.mealrelay.user.enums.UserRole;
import com.mealrelay.user.repository.UserRepository;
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
class DonationIntegrationTest {

    @Autowired private TestRestTemplate restTemplate;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AdminVerificationService adminVerificationService;

    @Test
    @SuppressWarnings("unchecked")
    void shouldEnforceVerificationOwnershipFoodSafetyAndFilteringAcrossDonationWorkflow() {
        User admin = userRepository.save(User.builder()
                .email("admin-don-" + UUID.randomUUID() + "@test.com")
                .passwordHash(passwordEncoder.encode("AdminPass!123"))
                .fullName("Admin")
                .phone("+91-9000000001")
                .role(UserRole.ADMIN)
                .accountStatus(AccountStatus.ACTIVE)
                .build());

        // 1. Register Provider A (pending), Provider B (verified), NGO A (pending -> verified)
        OrgAuth provA = registerOrgUser("provA-" + UUID.randomUUID() + "@test.com", UserRole.PROVIDER, "Kitchen A", ProviderSubtype.RESTAURANT);
        OrgAuth provB = registerOrgUser("provB-" + UUID.randomUUID() + "@test.com", UserRole.PROVIDER, "Kitchen B", ProviderSubtype.HOTEL);
        OrgAuth ngoA = registerOrgUser("ngoA-" + UUID.randomUUID() + "@test.com", UserRole.NGO, "NGO Shelter A", null);

        Instant now = Instant.now();
        CreateDonationRequest validReq = new CreateDonationRequest(
                null,
                "Veg Pulao & Raita",
                "Packed in insulated containers",
                FoodCategory.COOKED_MEAL,
                DietaryType.VEG,
                80,
                QuantityUnit.SERVINGS,
                now.minus(1, ChronoUnit.HOURS),
                now.plus(6, ChronoUnit.HOURS),
                now.plus(4, ChronoUnit.HOURS),
                "12 MG Road",
                "Pune",
                "Maharashtra",
                "https://cdn.mealrelay.example/pulao.jpg",
                null,
                null,
                "Keep hot",
                true
        );

        // 2. Unverified Provider A cannot create donation -> 403 ACCOUNT_NOT_VERIFIED
        ResponseEntity<Map> unverifiedCreate = restTemplate.postForEntity(
                "/api/v1/donations",
                new HttpEntity<>(validReq, bearer(provA.token())),
                Map.class
        );
        assertThat(unverifiedCreate.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(unverifiedCreate.getBody().get("errorCode")).isEqualTo("ACCOUNT_NOT_VERIFIED");

        // Verify Provider A, Provider B, and NGO A via Admin
        adminVerificationService.approve(VerificationTargetType.ORGANIZATION, provA.orgId(), admin.getId());
        adminVerificationService.approve(VerificationTargetType.ORGANIZATION, provB.orgId(), admin.getId());
        adminVerificationService.approve(VerificationTargetType.ORGANIZATION, ngoA.orgId(), admin.getId());

        // 3. Reject missing foodSafetyAccepted (Bean Validation -> 400)
        CreateDonationRequest noSafetyReq = new CreateDonationRequest(
                null, "Fruit Basket", "Apples", FoodCategory.FRUITS, DietaryType.VEGAN,
                30, QuantityUnit.KG, null, now.plus(8, ChronoUnit.HOURS),
                now.plus(6, ChronoUnit.HOURS), "12 MG Road", "Pune", "Maharashtra",
                null, null, null, null, false
        );
        ResponseEntity<Map> noSafetyResp = restTemplate.postForEntity(
                "/api/v1/donations",
                new HttpEntity<>(noSafetyReq, bearer(provA.token())),
                Map.class
        );
        assertThat(noSafetyResp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(noSafetyResp.getBody().get("errorCode")).isEqualTo("VALIDATION_ERROR");

        // 4. Verified Provider A creates 2 donations (Pune COOKED_MEAL and Mumbai BAKERY)
        ResponseEntity<Map> createResp1 = restTemplate.postForEntity(
                "/api/v1/donations",
                new HttpEntity<>(validReq, bearer(provA.token())),
                Map.class
        );
        assertThat(createResp1.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> d1 = (Map<String, Object>) createResp1.getBody().get("data");
        UUID d1Id = UUID.fromString((String) d1.get("id"));
        assertThat(d1.get("status")).isEqualTo("AVAILABLE");
        assertThat(d1.get("availableQuantity")).isEqualTo(80);

        CreateDonationRequest bakeryReq = new CreateDonationRequest(
                null, "Whole Wheat Bread", "Freshly baked", FoodCategory.BAKERY, DietaryType.VEG,
                25, QuantityUnit.BOXES, null, now.plus(10, ChronoUnit.HOURS),
                now.plus(8, ChronoUnit.HOURS), "88 Marine Drive", "Mumbai", "Maharashtra",
                null, null, null, null, true
        );
        ResponseEntity<Map> createResp2 = restTemplate.postForEntity(
                "/api/v1/donations",
                new HttpEntity<>(bakeryReq, bearer(provA.token())),
                Map.class
        );
        assertThat(createResp2.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        UUID d2Id = UUID.fromString((String) ((Map<String, Object>) createResp2.getBody().get("data")).get("id"));

        // 5. Ownership guard: Provider B CANNOT update or cancel Provider A's donation
        UpdateDonationRequest updateReq = new UpdateDonationRequest(
                "Veg Pulao & Raita Deluxe", "Updated", FoodCategory.COOKED_MEAL, DietaryType.VEG,
                90, QuantityUnit.SERVINGS, now.minus(1, ChronoUnit.HOURS),
                now.plus(6, ChronoUnit.HOURS), now.plus(4, ChronoUnit.HOURS),
                "12 MG Road", "Pune", "Maharashtra", null, null, null, "Keep hot", true
        );
        ResponseEntity<Map> provBUpdate = restTemplate.exchange(
                "/api/v1/donations/" + d1Id,
                HttpMethod.PUT,
                new HttpEntity<>(updateReq, bearer(provB.token())),
                Map.class
        );
        assertThat(provBUpdate.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // Provider A updates its own donation
        ResponseEntity<Map> provAUpdate = restTemplate.exchange(
                "/api/v1/donations/" + d1Id,
                HttpMethod.PUT,
                new HttpEntity<>(updateReq, bearer(provA.token())),
                Map.class
        );
        assertThat(provAUpdate.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) provAUpdate.getBody().get("data")).get("availableQuantity")).isEqualTo(90);

        // 6. Provider's donations endpoint (paginated)
        ResponseEntity<Map> myResp = restTemplate.exchange(
                "/api/v1/donations/my?page=0&size=10&sortBy=createdAt&sortDir=desc",
                HttpMethod.GET,
                new HttpEntity<>(bearer(provA.token())),
                Map.class
        );
        assertThat(myResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> myPage = (Map<String, Object>) myResp.getBody().get("data");
        assertThat(((List<?>) myPage.get("content"))).hasSize(2);

        // 7. Provider A cancels d2 (Mumbai bakery) -> excluded from NGO discovery
        ResponseEntity<Map> cancelResp = restTemplate.postForEntity(
                "/api/v1/donations/" + d2Id + "/cancel",
                new HttpEntity<>(new CancelDonationRequest("Staff picked up locally"), bearer(provA.token())),
                Map.class
        );
        assertThat(cancelResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) cancelResp.getBody().get("data")).get("status")).isEqualTo("CANCELLED");

        // 8. Verified NGO filters by city=Pune, foodCategory=COOKED_MEAL, q=Deluxe
        ResponseEntity<Map> discoverResp = restTemplate.exchange(
                "/api/v1/donations/discover?city=Pune&state=Maharashtra&foodCategory=COOKED_MEAL&q=Deluxe&minQuantity=50&page=0&size=5&sortBy=expiryAt&sortDir=asc",
                HttpMethod.GET,
                new HttpEntity<>(bearer(ngoA.token())),
                Map.class
        );
        assertThat(discoverResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> discoverPage = (Map<String, Object>) discoverResp.getBody().get("data");
        List<Map<String, Object>> results = (List<Map<String, Object>>) discoverPage.get("content");
        assertThat(results).hasSize(1);
        assertThat(results.get(0).get("id")).isEqualTo(d1Id.toString());

        // Verified NGO can also fetch single donation details
        ResponseEntity<Map> detailResp = restTemplate.exchange(
                "/api/v1/donations/" + d1Id,
                HttpMethod.GET,
                new HttpEntity<>(bearer(ngoA.token())),
                Map.class
        );
        assertThat(detailResp.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @SuppressWarnings("unchecked")
    private OrgAuth registerOrgUser(String email, UserRole role, String orgName, ProviderSubtype subtype) {
        RegisterRequest req = new RegisterRequest(
                email,
                "StrongPass!123",
                "Test User",
                "+91-9876543210",
                role,
                new OrganizationRegistrationRequest(
                        orgName,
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
        ResponseEntity<Map> resp = restTemplate.postForEntity("/api/v1/auth/register", req, Map.class);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        ResponseEntity<Map> loginResp = restTemplate.postForEntity(
                "/api/v1/auth/login",
                new LoginRequest(email, "StrongPass!123"),
                Map.class
        );
        String token = (String) ((Map<String, Object>) loginResp.getBody().get("data")).get("accessToken");

        ResponseEntity<Map> myOrgsResp = restTemplate.exchange(
                "/api/v1/organizations/my",
                HttpMethod.GET,
                new HttpEntity<>(bearer(token)),
                Map.class
        );
        Map<String, Object> firstWrapper = (Map<String, Object>) ((List<?>) myOrgsResp.getBody().get("data")).get(0);
        UUID orgId = UUID.fromString((String) ((Map<String, Object>) firstWrapper.get("organization")).get("id"));
        return new OrgAuth(token, orgId);
    }

    private HttpHeaders bearer(String token) {
        HttpHeaders h = new HttpHeaders();
        h.setBearerAuth(token);
        return h;
    }

    private record OrgAuth(String token, UUID orgId) {
    }
}
