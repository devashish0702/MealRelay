package com.mealrelay.donation.controller;

import com.mealrelay.common.dto.ApiResponse;
import com.mealrelay.common.dto.PageResponse;
import com.mealrelay.common.security.SecurityUtils;
import com.mealrelay.donation.dto.CancelDonationRequest;
import com.mealrelay.donation.dto.CreateDonationRequest;
import com.mealrelay.donation.dto.DonationResponse;
import com.mealrelay.donation.dto.UpdateDonationRequest;
import com.mealrelay.donation.enums.DietaryType;
import com.mealrelay.donation.enums.DonationStatus;
import com.mealrelay.donation.enums.FoodCategory;
import com.mealrelay.donation.service.DonationService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for surplus food donation publishing, updating, cancelling, and discovery.
 */
@RestController
@RequestMapping("/api/v1/donations")
@RequiredArgsConstructor
@Tag(name = "Donations", description = "Surplus food listing, management, and NGO discovery")
public class DonationController {

    private final DonationService donationService;

    @PostMapping
    @PreAuthorize("hasRole('PROVIDER')")
    @Operation(summary = "Publish a new surplus food donation (verified PROVIDER organizations only)")
    public ResponseEntity<ApiResponse<DonationResponse>> createDonation(
            @Valid @RequestBody CreateDonationRequest request
    ) {
        DonationResponse response = donationService.createDonation(SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Donation published successfully", response));
    }

    @PutMapping("/{donationId}")
    @PreAuthorize("hasRole('PROVIDER')")
    @Operation(summary = "Update an active donation (owning verified PROVIDER organization only)")
    public ResponseEntity<ApiResponse<DonationResponse>> updateDonation(
            @PathVariable UUID donationId,
            @Valid @RequestBody UpdateDonationRequest request
    ) {
        DonationResponse response = donationService.updateDonation(
                donationId,
                SecurityUtils.getCurrentUserId(),
                request
        );
        return ResponseEntity.ok(ApiResponse.ok("Donation updated successfully", response));
    }

    @PostMapping("/{donationId}/cancel")
    @PreAuthorize("hasAnyRole('PROVIDER', 'ADMIN')")
    @Operation(summary = "Cancel a donation before pickup")
    public ResponseEntity<ApiResponse<DonationResponse>> cancelDonation(
            @PathVariable UUID donationId,
            @Valid @RequestBody CancelDonationRequest request
    ) {
        DonationResponse response = donationService.cancelDonation(
                donationId,
                SecurityUtils.getCurrentUserId(),
                SecurityUtils.getCurrentUserRole(),
                request.reason()
        );
        return ResponseEntity.ok(ApiResponse.ok("Donation cancelled successfully", response));
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('PROVIDER')")
    @Operation(summary = "Get paginated donations belonging to the authenticated provider's organization(s)")
    public ResponseEntity<ApiResponse<PageResponse<DonationResponse>>> getMyDonations(
            @RequestParam(required = false) UUID organizationId,
            @RequestParam(required = false) DonationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir
    ) {
        PageResponse<DonationResponse> response = donationService.getMyDonations(
                SecurityUtils.getCurrentUserId(),
                organizationId,
                status,
                page,
                size,
                sortBy,
                sortDir
        );
        return ResponseEntity.ok(ApiResponse.ok("Provider donations fetched", response));
    }

    @GetMapping({"/discover", ""})
    @PreAuthorize("hasAnyRole('NGO', 'ADMIN')")
    @Operation(summary = "Search and filter discoverable food donations with pagination and sorting")
    public ResponseEntity<ApiResponse<PageResponse<DonationResponse>>> discoverDonations(
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) FoodCategory foodCategory,
            @RequestParam(required = false) DietaryType dietaryType,
            @RequestParam(required = false) Integer minQuantity,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) DonationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "expiryAt") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDir
    ) {
        PageResponse<DonationResponse> response = donationService.searchDonations(
                SecurityUtils.getCurrentUserId(),
                SecurityUtils.getCurrentUserRole(),
                city,
                state,
                foodCategory,
                dietaryType,
                minQuantity,
                q,
                status,
                page,
                size,
                sortBy,
                sortDir
        );
        return ResponseEntity.ok(ApiResponse.ok("Donations fetched", response));
    }

    @GetMapping("/{donationId}")
    @PreAuthorize("hasAnyRole('PROVIDER', 'NGO', 'VOLUNTEER', 'ADMIN')")
    @Operation(summary = "Get donation details")
    public ResponseEntity<ApiResponse<DonationResponse>> getDonation(@PathVariable UUID donationId) {
        DonationResponse response = donationService.getDonationById(
                donationId,
                SecurityUtils.getCurrentUserId(),
                SecurityUtils.getCurrentUserRole()
        );
        return ResponseEntity.ok(ApiResponse.ok("Donation fetched", response));
    }
}
