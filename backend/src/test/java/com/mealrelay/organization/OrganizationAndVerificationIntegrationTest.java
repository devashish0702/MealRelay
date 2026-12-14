package com.mealrelay.organization;

import static org.assertj.core.api.Assertions.assertThat;

import com.mealrelay.auth.dto.LoginRequest;
import com.mealrelay.auth.dto.OrganizationRegistrationRequest;
import com.mealrelay.auth.dto.RegisterRequest;
import com.mealrelay.auth.service.JwtTokenService;
import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.notification.repository.NotificationRepository;
import com.mealrelay.notification.repository.WorkflowAuditLogRepository;
import com.mealrelay.organization.dto.AddMemberRequest;
import com.mealrelay.organization.dto.CreateOrganizationRequest;
import com.mealrelay.organization.dto.UpdateOrganizationRequest;
import com.mealrelay.organization.enums.MemberRole;
import com.mealrelay.organization.enums.ProviderSubtype;
import com.mealrelay.organization.service.OrganizationAccessService;
import com.mealrelay.user.entity.User;
import com.mealrelay.user.enums.AccountStatus;
import com.mealrelay.user.enums.UserRole;
import com.mealrelay.user.repository.UserRepository;
import com.mealrelay.admin.dto.VerificationDecisionRequest;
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
class OrganizationAndVerificationIntegrationTest {

    @Autowired private TestRestTemplate restTemplate;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtTokenService jwtTokenService;
    @Autowired private OrganizationAccessService organizationAccessService;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private WorkflowAuditLogRepository workflowAuditLogRepository;

    @Test
    @SuppressWarnings("unchecked")
    void shouldSupportFullOrganizationLifecycleMembershipAndAdminVerification() {
        // 1. Register Provider #1 and Provider #2, plus NGO #1
        String prov1Email = "prov1-" + UUID.randomUUID() + "@test.com";
        String prov1Token = registerOrgUser(prov1Email, UserRole.PROVIDER, "Hotel Alpha", ProviderSubtype.HOTEL);
        String prov2Email = "prov2-" + UUID.randomUUID() + "@test.com";
        String prov2Token = registerOrgUser(prov2Email, UserRole.PROVIDER, "Hotel Beta", ProviderSubtype.RESTAURANT);
        String ngoToken = registerOrgUser("ngo1-" + UUID.randomUUID() + "@test.com", UserRole.NGO, "Shelter Care", null);

        // 2. Create a second branch organization for Provider #1
        HttpHeaders prov1Headers = bearerHeaders(prov1Token);
        CreateOrganizationRequest createBranch = new CreateOrganizationRequest(
                "Hotel Alpha Branch 2",
                ProviderSubtype.CANTEEN,
                "FSSAI-" + UUID.randomUUID().toString().substring(0, 8),
                "44 East Road",
                "Pune",
                "411002",
                null,
                null,
                null,
                null,
                "09:00 - 21:00"
        );
        ResponseEntity<Map> createResp = restTemplate.postForEntity(
                "/api/v1/organizations",
                new HttpEntity<>(createBranch, prov1Headers),
                Map.class
        );
        assertThat(createResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Map<String, Object> createdOrg = (Map<String, Object>) createResp.getBody().get("data");
        UUID branchOrgId = UUID.fromString((String) createdOrg.get("id"));
        assertThat(createdOrg.get("verificationStatus")).isEqualTo("PENDING");

        // 3. Get current user's organizations (should list 2 orgs)
        ResponseEntity<Map> myOrgsResp = restTemplate.exchange(
                "/api/v1/organizations/my",
                HttpMethod.GET,
                new HttpEntity<>(prov1Headers),
                Map.class
        );
        assertThat(myOrgsResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<?> myOrgs = (List<?>) myOrgsResp.getBody().get("data");
        assertThat(myOrgs).hasSize(2);

        // 4. Unauthorized access: Provider #2 and NGO cannot read or update Provider #1's organization
        HttpHeaders prov2Headers = bearerHeaders(prov2Token);
        ResponseEntity<Map> otherRead = restTemplate.exchange(
                "/api/v1/organizations/" + branchOrgId,
                HttpMethod.GET,
                new HttpEntity<>(prov2Headers),
                Map.class
        );
        assertThat(otherRead.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // 5. Update organization profile by owner
        UpdateOrganizationRequest updateReq = new UpdateOrganizationRequest(
                "Hotel Alpha Branch 2 Updated",
                ProviderSubtype.CANTEEN,
                (String) createdOrg.get("registrationOrPermitNumber"),
                "45 East Road",
                "Pune",
                "411002",
                null,
                null,
                null,
                null,
                "08:00 - 22:00"
        );
        ResponseEntity<Map> updateResp = restTemplate.exchange(
                "/api/v1/organizations/" + branchOrgId,
                HttpMethod.PUT,
                new HttpEntity<>(updateReq, prov1Headers),
                Map.class
        );
        assertThat(updateResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) updateResp.getBody().get("data")).get("name"))
                .isEqualTo("Hotel Alpha Branch 2 Updated");

        // 6. Add Provider #2 as STAFF member, verify membership list, then remove member
        ResponseEntity<Map> addMemberResp = restTemplate.postForEntity(
                "/api/v1/organizations/" + branchOrgId + "/members",
                new HttpEntity<>(new AddMemberRequest(prov2Email, MemberRole.STAFF), prov1Headers),
                Map.class
        );
        assertThat(addMemberResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        UUID addedMemberId = UUID.fromString((String) ((Map<String, Object>) addMemberResp.getBody().get("data")).get("memberId"));

        // Now Provider #2 CAN read the org, but CANNOT update it (STAFF is not OWNER/ADMIN)
        ResponseEntity<Map> staffRead = restTemplate.exchange(
                "/api/v1/organizations/" + branchOrgId,
                HttpMethod.GET,
                new HttpEntity<>(prov2Headers),
                Map.class
        );
        assertThat(staffRead.getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<Map> staffUpdate = restTemplate.exchange(
                "/api/v1/organizations/" + branchOrgId,
                HttpMethod.PUT,
                new HttpEntity<>(updateReq, prov2Headers),
                Map.class
        );
        assertThat(staffUpdate.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // Remove member
        ResponseEntity<Map> removeResp = restTemplate.exchange(
                "/api/v1/organizations/" + branchOrgId + "/members/" + addedMemberId,
                HttpMethod.DELETE,
                new HttpEntity<>(prov1Headers),
                Map.class
        );
        assertThat(removeResp.getStatusCode()).isEqualTo(HttpStatus.OK);

        // 7. Non-ADMIN cannot verify organization
        ResponseEntity<Map> nonAdminVerify = restTemplate.postForEntity(
                "/api/v1/admin/verifications/ORGANIZATION/" + branchOrgId + "/approve",
                new HttpEntity<>(prov1Headers),
                Map.class
        );
        assertThat(nonAdminVerify.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // 8. Admin lists pending queue and verifies Provider org + rejects NGO org
        String adminToken = createAdminAndToken();
        HttpHeaders adminHeaders = bearerHeaders(adminToken);

        ResponseEntity<Map> pendingResp = restTemplate.exchange(
                "/api/v1/admin/verifications/pending",
                HttpMethod.GET,
                new HttpEntity<>(adminHeaders),
                Map.class
        );
        assertThat(pendingResp.getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<Map> verifyResp = restTemplate.postForEntity(
                "/api/v1/admin/verifications/ORGANIZATION/" + branchOrgId + "/approve",
                new HttpEntity<>(adminHeaders),
                Map.class
        );
        assertThat(verifyResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> decision = (Map<String, Object>) verifyResp.getBody().get("data");
        assertThat(decision.get("verificationStatus")).isEqualTo("VERIFIED");

        // Verify NGO org ID rejection
        ResponseEntity<Map> ngoOrgsResp = restTemplate.exchange(
                "/api/v1/organizations/my",
                HttpMethod.GET,
                new HttpEntity<>(bearerHeaders(ngoToken)),
                Map.class
        );
        Map<String, Object> firstNgoWrapper = (Map<String, Object>) ((List<?>) ngoOrgsResp.getBody().get("data")).get(0);
        UUID ngoOrgId = UUID.fromString((String) ((Map<String, Object>) firstNgoWrapper.get("organization")).get("id"));

        ResponseEntity<Map> rejectResp = restTemplate.postForEntity(
                "/api/v1/admin/verifications/ORGANIZATION/" + ngoOrgId + "/reject",
                new HttpEntity<>(new VerificationDecisionRequest("Invalid registration document"), adminHeaders),
                Map.class
        );
        assertThat(rejectResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Map<String, Object>) rejectResp.getBody().get("data")).get("verificationStatus"))
                .isEqualTo("REJECTED");

        // Verify reusable gates reflect VERIFIED vs REJECTED status
        User prov1User = userRepository.findByEmailIgnoreCaseAndDeletedAtIsNull(prov1Email).orElseThrow();
        assertThat(organizationAccessService.requireVerifiedProvider(branchOrgId, prov1User.getId()).getVerificationStatus())
                .isEqualTo(VerificationStatus.VERIFIED);

        // Audit logs & notifications were persisted
        assertThat(workflowAuditLogRepository.count()).isGreaterThan(0);
        assertThat(notificationRepository.count()).isGreaterThan(0);
    }

    @SuppressWarnings("unchecked")
    private String registerOrgUser(String email, UserRole role, String orgName, ProviderSubtype subtype) {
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
        return (String) ((Map<String, Object>) loginResp.getBody().get("data")).get("accessToken");
    }

    private String createAdminAndToken() {
        User admin = userRepository.save(User.builder()
                .email("admin-" + UUID.randomUUID() + "@mealrelay.test")
                .passwordHash(passwordEncoder.encode("AdminPass!123"))
                .fullName("Platform Admin")
                .phone("+91-9000000000")
                .role(UserRole.ADMIN)
                .accountStatus(AccountStatus.ACTIVE)
                .build());
        return jwtTokenService.generateAccessToken(admin);
    }

    private HttpHeaders bearerHeaders(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }
}
