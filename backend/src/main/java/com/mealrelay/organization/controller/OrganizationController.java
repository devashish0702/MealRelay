package com.mealrelay.organization.controller;

import com.mealrelay.common.dto.ApiResponse;
import com.mealrelay.common.security.SecurityUtils;
import com.mealrelay.organization.dto.AddMemberRequest;
import com.mealrelay.organization.dto.CreateOrganizationRequest;
import com.mealrelay.organization.dto.MyOrganizationResponse;
import com.mealrelay.organization.dto.OrganizationMemberResponse;
import com.mealrelay.organization.dto.OrganizationResponse;
import com.mealrelay.organization.dto.UpdateOrganizationRequest;
import com.mealrelay.organization.service.OrganizationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for managing PROVIDER and NGO organizations and their staff memberships.
 */
@RestController
@RequestMapping("/api/v1/organizations")
@RequiredArgsConstructor
@Tag(name = "Organizations", description = "Organization creation, profile management, and staff membership")
public class OrganizationController {

    private final OrganizationService organizationService;

    @PostMapping
    @PreAuthorize("hasAnyRole('PROVIDER', 'NGO')")
    @Operation(summary = "Create a new organization matching the caller's role (PROVIDER or NGO)")
    public ResponseEntity<ApiResponse<OrganizationResponse>> createOrganization(
            @Valid @RequestBody CreateOrganizationRequest request
    ) {
        OrganizationResponse response = organizationService.createOrganization(
                SecurityUtils.getCurrentUserId(),
                request
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Organization created and pending verification", response));
    }

    @GetMapping("/my")
    @PreAuthorize("hasAnyRole('PROVIDER', 'NGO')")
    @Operation(summary = "List organizations where the authenticated user is an active member")
    public ResponseEntity<ApiResponse<List<MyOrganizationResponse>>> getMyOrganizations() {
        List<MyOrganizationResponse> response = organizationService.getMyOrganizations(
                SecurityUtils.getCurrentUserId()
        );
        return ResponseEntity.ok(ApiResponse.ok("Organizations fetched", response));
    }

    @GetMapping("/{orgId}")
    @PreAuthorize("hasAnyRole('PROVIDER', 'NGO', 'ADMIN')")
    @Operation(summary = "Get organization details (restricted to active members or ADMIN)")
    public ResponseEntity<ApiResponse<OrganizationResponse>> getOrganization(@PathVariable UUID orgId) {
        OrganizationResponse response = organizationService.getOrganizationById(
                orgId,
                SecurityUtils.getCurrentUserId(),
                SecurityUtils.getCurrentUserRole()
        );
        return ResponseEntity.ok(ApiResponse.ok("Organization fetched", response));
    }

    @PutMapping("/{orgId}")
    @PreAuthorize("hasAnyRole('PROVIDER', 'NGO')")
    @Operation(summary = "Update organization profile (restricted to organization OWNER or ADMIN member)")
    public ResponseEntity<ApiResponse<OrganizationResponse>> updateOrganization(
            @PathVariable UUID orgId,
            @Valid @RequestBody UpdateOrganizationRequest request
    ) {
        OrganizationResponse response = organizationService.updateOrganization(
                orgId,
                SecurityUtils.getCurrentUserId(),
                request
        );
        return ResponseEntity.ok(ApiResponse.ok("Organization updated", response));
    }

    @GetMapping("/{orgId}/members")
    @PreAuthorize("hasAnyRole('PROVIDER', 'NGO', 'ADMIN')")
    @Operation(summary = "List organization members (restricted to active members or ADMIN)")
    public ResponseEntity<ApiResponse<List<OrganizationMemberResponse>>> getMembers(@PathVariable UUID orgId) {
        List<OrganizationMemberResponse> response = organizationService.getMembers(
                orgId,
                SecurityUtils.getCurrentUserId(),
                SecurityUtils.getCurrentUserRole()
        );
        return ResponseEntity.ok(ApiResponse.ok("Organization members fetched", response));
    }

    @PostMapping("/{orgId}/members")
    @PreAuthorize("hasAnyRole('PROVIDER', 'NGO')")
    @Operation(summary = "Add an active staff user to the organization")
    public ResponseEntity<ApiResponse<OrganizationMemberResponse>> addMember(
            @PathVariable UUID orgId,
            @Valid @RequestBody AddMemberRequest request
    ) {
        OrganizationMemberResponse response = organizationService.addMember(
                orgId,
                SecurityUtils.getCurrentUserId(),
                request
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Organization member added", response));
    }

    @DeleteMapping("/{orgId}/members/{memberId}")
    @PreAuthorize("hasAnyRole('PROVIDER', 'NGO')")
    @Operation(summary = "Soft-remove a member from the organization")
    public ResponseEntity<ApiResponse<Void>> removeMember(
            @PathVariable UUID orgId,
            @PathVariable UUID memberId
    ) {
        organizationService.removeMember(orgId, memberId, SecurityUtils.getCurrentUserId());
        return ResponseEntity.ok(ApiResponse.ok("Organization member removed"));
    }
}
