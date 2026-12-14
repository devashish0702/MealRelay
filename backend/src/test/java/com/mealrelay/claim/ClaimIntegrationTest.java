package com.mealrelay.claim;

import static org.assertj.core.api.Assertions.assertThat;

import com.mealrelay.admin.enums.VerificationTargetType;
import com.mealrelay.admin.service.AdminVerificationService;
import com.mealrelay.auth.dto.LoginRequest;
import com.mealrelay.auth.dto.OrganizationRegistrationRequest;
import com.mealrelay.auth.dto.RegisterRequest;
import com.mealrelay.claim.dto.CancelClaimRequest;
import com.mealrelay.claim.dto.CreateClaimRequest;
import com.mealrelay.claim.dto.RejectClaimRequest;
import com.mealrelay.claim.entity.Claim;
import com.mealrelay.claim.enums.ClaimStatus;
import com.mealrelay.claim.repository.ClaimRepository;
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
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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
class ClaimIntegrationTest {

    @Autowired private TestRestTemplate restTemplate;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AdminVerificationService adminVerificationService;
    @Autowired private DonationRepository donationRepository;
    @Autowired private ClaimRepository claimRepository;

    @Test
    @SuppressWarnings("unchecked")
    void shouldSupportPartialClaimsProviderApprovalRejectionAndCancellationRestoration() {
        User admin = createAdmin();
        OrgAuth provider = registerAndVerifyOrg("prov-clm-" + UUID.randomUUID() + "@test.com", UserRole.PROVIDER, "Grand Caterers", ProviderSubtype.HOTEL, admin.getId());
        OrgAuth ngoA = registerAndVerifyOrg("ngoA-clm-" + UUID.randomUUID() + "@test.com", UserRole.NGO, "NGO Alpha", null, admin.getId());
        OrgAuth ngoB = registerAndVerifyOrg("ngoB-clm-" + UUID.randomUUID() + "@test.com", UserRole.NGO, "NGO Beta", null, admin.getId());
        OrgAuth unverifiedNgo = registerOrgOnly("ngoUnv-clm-" + UUID.randomUUID() + "@test.com", UserRole.NGO, "Pending NGO", null);

        // 1. Create AUTO_APPROVE donation with total = 50 meals (matching prompt example)
        UUID donationId = createDonation(provider.token(), "50-Meal Feast", 50, ClaimApprovalPolicy.AUTO_APPROVE);

        // Unverified NGO is blocked -> 403 ACCOUNT_NOT_VERIFIED
        ResponseEntity<Map> unverifiedClaim = restTemplate.postForEntity(
                "/api/v1/donations/" + donationId + "/claims",
                new HttpEntity<>(new CreateClaimRequest(10, null), bearer(unverifiedNgo.token())),
                Map.class
        );
        assertThat(unverifiedClaim.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(unverifiedClaim.getBody().get("errorCode")).isEqualTo("ACCOUNT_NOT_VERIFIED");

        // NGO A claims 20 -> remaining = 30
        ResponseEntity<Map> claimA = restTemplate.postForEntity(
                "/api/v1/donations/" + donationId + "/claims",
                new HttpEntity<>(new CreateClaimRequest(20, "Van A"), bearer(ngoA.token())),
                Map.class
        );
        assertThat(claimA.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> dataA = (Map<String, Object>) claimA.getBody().get("data");
        assertThat(dataA.get("status")).isEqualTo("CLAIMED");
        assertThat(dataA.get("remainingDonationQuantity")).isEqualTo(30);
        assertThat(dataA.get("deliveryStatus")).isEqualTo("PENDING_ASSIGNMENT");
        UUID claimAId = UUID.fromString((String) dataA.get("id"));

        ResponseEntity<Map> duplicateClaim = restTemplate.postForEntity(
                "/api/v1/donations/" + donationId + "/claims",
                new HttpEntity<>(new CreateClaimRequest(10, "Retry"), bearer(ngoA.token())),
                Map.class
        );
        assertThat(duplicateClaim.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(duplicateClaim.getBody().get("errorCode")).isEqualTo("DUPLICATE_RESOURCE");
        assertThat(donationRepository.findById(donationId).orElseThrow().getAvailableQuantity()).isEqualTo(30);

        // NGO B claims 15 -> remaining = 15
        ResponseEntity<Map> claimB = restTemplate.postForEntity(
                "/api/v1/donations/" + donationId + "/claims",
                new HttpEntity<>(new CreateClaimRequest(15, "Van B"), bearer(ngoB.token())),
                Map.class
        );
        assertThat(claimB.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(((Map<String, Object>) claimB.getBody().get("data")).get("remainingDonationQuantity")).isEqualTo(15);

        // NGO B tries to claim 20 when only 15 remain -> 409 INSUFFICIENT_QUANTITY
        ResponseEntity<Map> overClaim = restTemplate.postForEntity(
                "/api/v1/donations/" + donationId + "/claims",
                new HttpEntity<>(new CreateClaimRequest(20, null), bearer(ngoB.token())),
                Map.class
        );
        assertThat(overClaim.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(overClaim.getBody().get("errorCode")).isEqualTo("INSUFFICIENT_QUANTITY");

        // NGO A cancels its 20-meal claim -> remaining restored to 35
        ResponseEntity<Map> cancelResp = restTemplate.postForEntity(
                "/api/v1/claims/" + claimAId + "/cancel",
                new HttpEntity<>(new CancelClaimRequest("Driver unavailable"), bearer(ngoA.token())),
                Map.class
        );
        assertThat(cancelResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> cancelledData = (Map<String, Object>) cancelResp.getBody().get("data");
        assertThat(cancelledData.get("status")).isEqualTo("CANCELLED");
        assertThat(cancelledData.get("remainingDonationQuantity")).isEqualTo(35);

        ResponseEntity<Map> reClaimAfterCancellation = restTemplate.postForEntity(
                "/api/v1/donations/" + donationId + "/claims",
                new HttpEntity<>(new CreateClaimRequest(10, "New request after cancellation"), bearer(ngoA.token())),
                Map.class
        );
        assertThat(reClaimAfterCancellation.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        // 2. Test PROVIDER_APPROVAL_REQUIRED policy
        UUID approvalDonationId = createDonation(provider.token(), "Approval Buffet", 40, ClaimApprovalPolicy.PROVIDER_APPROVAL_REQUIRED);

        ResponseEntity<Map> pendingClaim1 = restTemplate.postForEntity(
                "/api/v1/donations/" + approvalDonationId + "/claims",
                new HttpEntity<>(new CreateClaimRequest(25, "Please approve"), bearer(ngoA.token())),
                Map.class
        );
        assertThat(pendingClaim1.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> p1Data = (Map<String, Object>) pendingClaim1.getBody().get("data");
        assertThat(p1Data.get("status")).isEqualTo("PENDING_APPROVAL");
        assertThat(p1Data.get("deliveryId")).isNull();
        assertThat(p1Data.get("remainingDonationQuantity")).isEqualTo(15);
        UUID p1Id = UUID.fromString((String) p1Data.get("id"));

        ResponseEntity<Map> pendingClaim2 = restTemplate.postForEntity(
                "/api/v1/donations/" + approvalDonationId + "/claims",
                new HttpEntity<>(new CreateClaimRequest(15, "Remaining 15"), bearer(ngoB.token())),
                Map.class
        );
        assertThat(pendingClaim2.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        UUID p2Id = UUID.fromString((String) ((Map<String, Object>) pendingClaim2.getBody().get("data")).get("id"));

        // Provider approves p1 -> CLAIMED + Delivery created
        ResponseEntity<Map> approveResp = restTemplate.postForEntity(
                "/api/v1/claims/" + p1Id + "/approve",
                new HttpEntity<>(bearer(provider.token())),
                Map.class
        );
        assertThat(approveResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> approvedData = (Map<String, Object>) approveResp.getBody().get("data");
        assertThat(approvedData.get("status")).isEqualTo("CLAIMED");
        assertThat(approvedData.get("deliveryStatus")).isEqualTo("PENDING_ASSIGNMENT");

        // Provider rejects p2 -> REJECTED + 15 meals restored
        ResponseEntity<Map> rejectResp = restTemplate.postForEntity(
                "/api/v1/claims/" + p2Id + "/reject",
                new HttpEntity<>(new RejectClaimRequest("Prefer closer shelter"), bearer(provider.token())),
                Map.class
        );
        assertThat(rejectResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> rejectedData = (Map<String, Object>) rejectResp.getBody().get("data");
        assertThat(rejectedData.get("status")).isEqualTo("REJECTED");
        assertThat(rejectedData.get("remainingDonationQuantity")).isEqualTo(15);
    }

    @Test
    void shouldPreventOverClaimingUnderHighConcurrency() throws Exception {
        User admin = createAdmin();
        OrgAuth provider = registerAndVerifyOrg("prov-conc-" + UUID.randomUUID() + "@test.com", UserRole.PROVIDER, "Concurrent Kitchen", ProviderSubtype.CANTEEN, admin.getId());

        // Total = 50 meals; 10 concurrent verified NGO requests each claiming 10 meals (total requested = 100)
        UUID donationId = createDonation(provider.token(), "50-Meal Concurrency Test", 50, ClaimApprovalPolicy.AUTO_APPROVE);

        int threads = 10;
        List<String> ngoTokens = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            ngoTokens.add(registerAndVerifyOrg(
                    "ngo-conc-" + i + "-" + UUID.randomUUID() + "@test.com",
                    UserRole.NGO,
                    "Concurrent NGO " + i,
                    null,
                    admin.getId()
            ).token());
        }

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch readyLatch = new CountDownLatch(threads);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Callable<HttpStatus>> tasks = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            String token = ngoTokens.get(i);
            tasks.add(() -> {
                readyLatch.countDown();
                startGate.await();
                ResponseEntity<Map> resp = restTemplate.postForEntity(
                        "/api/v1/donations/" + donationId + "/claims",
                        new HttpEntity<>(new CreateClaimRequest(10, "Concurrent claim"), bearer(token)),
                        Map.class
                );
                return HttpStatus.valueOf(resp.getStatusCode().value());
            });
        }

        List<Future<HttpStatus>> futures = new ArrayList<>();
        for (Callable<HttpStatus> task : tasks) {
            futures.add(pool.submit(task));
        }

        readyLatch.await();
        startGate.countDown();

        int createdCount = 0;
        int conflictCount = 0;
        for (Future<HttpStatus> f : futures) {
            HttpStatus status = f.get();
            if (status == HttpStatus.CREATED) {
                createdCount++;
            } else if (status == HttpStatus.CONFLICT) {
                conflictCount++;
            }
        }
        pool.shutdown();

        assertThat(createdCount).isEqualTo(5);
        assertThat(conflictCount).isEqualTo(5);

        Donation finalDonation = donationRepository.findById(donationId).orElseThrow();
        assertThat(finalDonation.getAvailableQuantity()).isEqualTo(0);
        assertThat(finalDonation.getStatus()).isEqualTo(DonationStatus.FULLY_CLAIMED);

        int totalClaimed = claimRepository.findByDonationId(donationId).stream()
                .filter(c -> c.getStatus() == ClaimStatus.CLAIMED)
                .mapToInt(Claim::getClaimedQuantity)
                .sum();
        assertThat(totalClaimed).isEqualTo(50);
    }

    @Test
    void shouldRejectClaimWhenDonationExpiryHasPassedEvenBeforeSchedulerRuns() {
        User admin = createAdmin();
        OrgAuth provider = registerAndVerifyOrg(
                "prov-expired-" + UUID.randomUUID() + "@test.com",
                UserRole.PROVIDER,
                "Expired Kitchen",
                ProviderSubtype.HOTEL,
                admin.getId()
        );
        OrgAuth ngo = registerAndVerifyOrg(
                "ngo-expired-" + UUID.randomUUID() + "@test.com",
                UserRole.NGO,
                "Expired Food Shelter",
                null,
                admin.getId()
        );
        UUID donationId = createDonation(provider.token(), "Expired meal batch", 20, ClaimApprovalPolicy.AUTO_APPROVE);

        Donation donation = donationRepository.findById(donationId).orElseThrow();
        donation.setExpiryAt(Instant.now().minus(1, ChronoUnit.SECONDS));
        donation.setStatus(DonationStatus.AVAILABLE);
        donationRepository.saveAndFlush(donation);

        ResponseEntity<Map> response = restTemplate.postForEntity(
                "/api/v1/donations/" + donationId + "/claims",
                new HttpEntity<>(new CreateClaimRequest(5, null), bearer(ngo.token())),
                Map.class
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().get("errorCode")).isEqualTo("INVALID_STATE_TRANSITION");
        assertThat(donationRepository.findById(donationId).orElseThrow().getAvailableQuantity()).isEqualTo(20);
        assertThat(claimRepository.findByDonationId(donationId)).isEmpty();
    }

    @SuppressWarnings("unchecked")
    private UUID createDonation(String providerToken, String foodName, int qty, ClaimApprovalPolicy policy) {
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
                policy
        );
        ResponseEntity<Map> resp = restTemplate.postForEntity(
                "/api/v1/donations",
                new HttpEntity<>(req, bearer(providerToken)),
                Map.class
        );
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return UUID.fromString((String) ((Map<String, Object>) resp.getBody().get("data")).get("id"));
    }

    private User createAdmin() {
        return userRepository.save(User.builder()
                .email("admin-clm-" + UUID.randomUUID() + "@test.com")
                .passwordHash(passwordEncoder.encode("AdminPass!123"))
                .fullName("Admin")
                .phone("+91-9000000002")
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
                "User",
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

        ResponseEntity<Map> loginResp = restTemplate.postForEntity(
                "/api/v1/auth/login",
                new LoginRequest(email, "StrongPass!123"),
                Map.class
        );
        String token = (String) ((Map<String, Object>) loginResp.getBody().get("data")).get("accessToken");

        ResponseEntity<Map> myOrgs = restTemplate.exchange(
                "/api/v1/organizations/my",
                HttpMethod.GET,
                new HttpEntity<>(bearer(token)),
                Map.class
        );
        Map<String, Object> first = (Map<String, Object>) ((List<?>) myOrgs.getBody().get("data")).get(0);
        UUID orgId = UUID.fromString((String) ((Map<String, Object>) first.get("organization")).get("id"));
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
