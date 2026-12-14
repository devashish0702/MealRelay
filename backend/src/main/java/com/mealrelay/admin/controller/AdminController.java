package com.mealrelay.admin.controller;

import com.mealrelay.admin.dto.AdminUserResponse;
import com.mealrelay.admin.dto.AuditLogResponse;
import com.mealrelay.admin.dto.PlatformStatsResponse;
import com.mealrelay.admin.dto.UpdateUserStatusRequest;
import com.mealrelay.admin.dto.VerificationDecisionRequest;
import com.mealrelay.admin.dto.VerificationDecisionResponse;
import com.mealrelay.admin.enums.VerificationTargetType;
import com.mealrelay.admin.service.AdminGovernanceService;
import com.mealrelay.admin.service.AdminVerificationService;
import com.mealrelay.claim.dto.ClaimResponse;
import com.mealrelay.claim.enums.ClaimStatus;
import com.mealrelay.common.dto.ApiResponse;
import com.mealrelay.common.dto.PageResponse;
import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.common.security.SecurityUtils;
import com.mealrelay.donation.dto.DonationResponse;
import com.mealrelay.donation.enums.DonationStatus;
import com.mealrelay.donation.enums.FoodCategory;
import com.mealrelay.organization.dto.OrganizationResponse;
import com.mealrelay.organization.enums.OrganizationType;
import com.mealrelay.user.enums.AccountStatus;
import com.mealrelay.user.enums.UserRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin governance endpoints restricted exclusively to {@code ROLE_ADMIN}.
 */
@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Admin Governance", description = "Verification queue, platform oversight, audit logs, and analytics")
public class AdminController {

    private static final int MAX_PAGE_SIZE = 100;

    private final AdminVerificationService adminVerificationService;
    private final AdminGovernanceService adminGovernanceService;

    @GetMapping("/verifications/pending")
    @Operation(summary = "List pending organizations or volunteers awaiting admin verification")
    public ResponseEntity<ApiResponse<PageResponse<?>>> getPendingVerifications(
            @RequestParam(defaultValue = "ORGANIZATION") VerificationTargetType targetType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        int boundedSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Pageable pageable = PageRequest.of(Math.max(page, 0), boundedSize, Sort.by("createdAt").ascending());
        PageResponse<?> response = targetType == VerificationTargetType.VOLUNTEER
                ? adminVerificationService.getPendingVolunteers(pageable)
                : adminVerificationService.getPendingOrganizations(pageable);
        return ResponseEntity.ok(ApiResponse.ok("Pending verifications fetched", response));
    }

    @PostMapping("/verifications/{targetType}/{targetId}/approve")
    @Operation(summary = "Verify a pending organization or volunteer")
    public ResponseEntity<ApiResponse<VerificationDecisionResponse>> approveVerification(
            @PathVariable VerificationTargetType targetType,
            @PathVariable UUID targetId
    ) {
        VerificationDecisionResponse response = adminVerificationService.approve(
                targetType,
                targetId,
                SecurityUtils.getCurrentUserId()
        );
        return ResponseEntity.ok(ApiResponse.ok("Verification approved successfully", response));
    }

    @PostMapping("/verifications/{targetType}/{targetId}/reject")
    @Operation(summary = "Reject a pending organization or volunteer with a mandatory reason")
    public ResponseEntity<ApiResponse<VerificationDecisionResponse>> rejectVerification(
            @PathVariable VerificationTargetType targetType,
            @PathVariable UUID targetId,
            @Valid @RequestBody VerificationDecisionRequest request
    ) {
        VerificationDecisionResponse response = adminVerificationService.reject(
                targetType,
                targetId,
                SecurityUtils.getCurrentUserId(),
                request.reason()
        );
        return ResponseEntity.ok(ApiResponse.ok("Verification rejected", response));
    }

    @GetMapping("/users")
    @Operation(summary = "List and filter platform users without exposing sensitive credentials")
    public ResponseEntity<ApiResponse<PageResponse<AdminUserResponse>>> getUsers(
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) AccountStatus accountStatus,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageResponse<AdminUserResponse> response = adminGovernanceService.getUsers(
                role, accountStatus, search, page, size);
        return ResponseEntity.ok(ApiResponse.ok("Users fetched", response));
    }

    @PatchMapping("/users/{userId}/status")
    @Operation(summary = "Suspend or reactivate a user account")
    public ResponseEntity<ApiResponse<AdminUserResponse>> updateUserStatus(
            @PathVariable UUID userId,
            @Valid @RequestBody UpdateUserStatusRequest request
    ) {
        AdminUserResponse response = adminGovernanceService.updateUserStatus(
                userId, SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.ok(ApiResponse.ok("User status updated", response));
    }

    @GetMapping("/organizations")
    @Operation(summary = "View and filter all registered organizations")
    public ResponseEntity<ApiResponse<PageResponse<OrganizationResponse>>> getOrganizations(
            @RequestParam(required = false) OrganizationType organizationType,
            @RequestParam(required = false) VerificationStatus verificationStatus,
            @RequestParam(required = false) String city,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageResponse<OrganizationResponse> response = adminGovernanceService.getOrganizations(
                organizationType, verificationStatus, city, page, size);
        return ResponseEntity.ok(ApiResponse.ok("Organizations fetched", response));
    }

    @GetMapping("/donations")
    @Operation(summary = "View and filter all platform donations across all statuses")
    public ResponseEntity<ApiResponse<PageResponse<DonationResponse>>> getDonations(
            @RequestParam(required = false) DonationStatus status,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) FoodCategory foodCategory,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageResponse<DonationResponse> response = adminGovernanceService.getDonations(
                status, city, foodCategory, search, page, size);
        return ResponseEntity.ok(ApiResponse.ok("Donations fetched", response));
    }

    @GetMapping("/claims")
    @Operation(summary = "View and filter all platform claims")
    public ResponseEntity<ApiResponse<PageResponse<ClaimResponse>>> getClaims(
            @RequestParam(required = false) ClaimStatus status,
            @RequestParam(required = false) UUID donationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageResponse<ClaimResponse> response = adminGovernanceService.getClaims(
                status, donationId, page, size);
        return ResponseEntity.ok(ApiResponse.ok("Claims fetched", response));
    }

    @GetMapping("/audit-logs")
    @Operation(summary = "Query immutable workflow audit logs")
    public ResponseEntity<ApiResponse<PageResponse<AuditLogResponse>>> getAuditLogs(
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) UUID entityId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageResponse<AuditLogResponse> response = adminGovernanceService.getAuditLogs(
                entityType, entityId, page, size);
        return ResponseEntity.ok(ApiResponse.ok("Audit logs fetched", response));
    }

    @GetMapping("/analytics/summary")
    @Operation(summary = "Get platform-wide statistics and food rescue KPIs")
    public ResponseEntity<ApiResponse<PlatformStatsResponse>> getPlatformStats() {
        return ResponseEntity.ok(ApiResponse.ok("Platform statistics fetched",
                adminGovernanceService.getPlatformStats()));
    }
}
