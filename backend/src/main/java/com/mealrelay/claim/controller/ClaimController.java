package com.mealrelay.claim.controller;

import com.mealrelay.claim.dto.CancelClaimRequest;
import com.mealrelay.claim.dto.ClaimResponse;
import com.mealrelay.claim.dto.CreateClaimRequest;
import com.mealrelay.claim.dto.RejectClaimRequest;
import com.mealrelay.claim.enums.ClaimStatus;
import com.mealrelay.claim.service.ClaimService;
import com.mealrelay.common.dto.ApiResponse;
import com.mealrelay.common.dto.PageResponse;
import com.mealrelay.common.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for NGO food claims, provider approvals/rejections, and cancellations.
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Claims", description = "Concurrency-safe partial claiming, provider approval, and cancellations")
public class ClaimController {

    private final ClaimService claimService;

    @PostMapping("/donations/{donationId}/claims")
    @PreAuthorize("hasRole('NGO')")
    @Operation(summary = "Claim a full or partial quantity on an active donation (verified NGOs only)")
    public ResponseEntity<ApiResponse<ClaimResponse>> createClaim(
            @PathVariable UUID donationId,
            @Valid @RequestBody CreateClaimRequest request
    ) {
        ClaimResponse response = claimService.createClaim(
                donationId,
                SecurityUtils.getCurrentUserId(),
                request
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Donation quantity claimed successfully", response));
    }

    @GetMapping("/donations/{donationId}/claims")
    @PreAuthorize("hasAnyRole('PROVIDER', 'ADMIN')")
    @Operation(summary = "List all claims submitted on a donation (owning PROVIDER or ADMIN)")
    public ResponseEntity<ApiResponse<PageResponse<ClaimResponse>>> getClaimsForDonation(
            @PathVariable UUID donationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageResponse<ClaimResponse> response = claimService.getClaimsForDonation(
                donationId,
                SecurityUtils.getCurrentUserId(),
                SecurityUtils.getCurrentUserRole(),
                page,
                size
        );
        return ResponseEntity.ok(ApiResponse.ok("Donation claims fetched", response));
    }

    @GetMapping("/claims/my")
    @PreAuthorize("hasRole('NGO')")
    @Operation(summary = "List claims belonging to the authenticated NGO user's organization(s)")
    public ResponseEntity<ApiResponse<PageResponse<ClaimResponse>>> getMyClaims(
            @RequestParam(required = false) UUID organizationId,
            @RequestParam(required = false) ClaimStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageResponse<ClaimResponse> response = claimService.getMyClaims(
                SecurityUtils.getCurrentUserId(),
                organizationId,
                status,
                page,
                size
        );
        return ResponseEntity.ok(ApiResponse.ok("Claims fetched", response));
    }

    @GetMapping("/claims/{claimId}")
    @PreAuthorize("hasAnyRole('PROVIDER', 'NGO', 'VOLUNTEER', 'ADMIN')")
    @Operation(summary = "Get claim details with role-filtered OTP visibility")
    public ResponseEntity<ApiResponse<ClaimResponse>> getClaim(@PathVariable UUID claimId) {
        ClaimResponse response = claimService.getClaimById(
                claimId,
                SecurityUtils.getCurrentUserId(),
                SecurityUtils.getCurrentUserRole()
        );
        return ResponseEntity.ok(ApiResponse.ok("Claim fetched", response));
    }

    @PostMapping("/claims/{claimId}/approve")
    @PreAuthorize("hasRole('PROVIDER')")
    @Operation(summary = "Approve a PENDING_APPROVAL claim (owning verified PROVIDER)")
    public ResponseEntity<ApiResponse<ClaimResponse>> approveClaim(@PathVariable UUID claimId) {
        ClaimResponse response = claimService.approveClaim(claimId, SecurityUtils.getCurrentUserId());
        return ResponseEntity.ok(ApiResponse.ok("Claim approved successfully", response));
    }

    @PostMapping("/claims/{claimId}/reject")
    @PreAuthorize("hasRole('PROVIDER')")
    @Operation(summary = "Reject a PENDING_APPROVAL claim and restore quantity (owning PROVIDER)")
    public ResponseEntity<ApiResponse<ClaimResponse>> rejectClaim(
            @PathVariable UUID claimId,
            @Valid @RequestBody RejectClaimRequest request
    ) {
        ClaimResponse response = claimService.rejectClaim(
                claimId,
                SecurityUtils.getCurrentUserId(),
                request.reason()
        );
        return ResponseEntity.ok(ApiResponse.ok("Claim rejected and quantity restored", response));
    }

    @PostMapping("/claims/{claimId}/cancel")
    @PreAuthorize("hasAnyRole('NGO', 'ADMIN')")
    @Operation(summary = "Cancel a claim before pickup and restore quantity if donation is unexpired")
    public ResponseEntity<ApiResponse<ClaimResponse>> cancelClaim(
            @PathVariable UUID claimId,
            @Valid @RequestBody CancelClaimRequest request
    ) {
        ClaimResponse response = claimService.cancelClaim(
                claimId,
                SecurityUtils.getCurrentUserId(),
                SecurityUtils.getCurrentUserRole(),
                request.reason()
        );
        return ResponseEntity.ok(ApiResponse.ok("Claim cancelled successfully", response));
    }
}
