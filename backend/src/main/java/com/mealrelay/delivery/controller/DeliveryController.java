package com.mealrelay.delivery.controller;

import com.mealrelay.common.dto.ApiResponse;
import com.mealrelay.common.dto.PageResponse;
import com.mealrelay.common.security.SecurityUtils;
import com.mealrelay.delivery.dto.CreateDeliveryRequest;
import com.mealrelay.delivery.dto.DeliverRequest;
import com.mealrelay.delivery.dto.DeliveryResponse;
import com.mealrelay.delivery.dto.FailDeliveryRequest;
import com.mealrelay.delivery.dto.IssuedOtpResponse;
import com.mealrelay.delivery.dto.PickupOtpRequest;
import com.mealrelay.delivery.dto.VerifyDeliveryRequest;
import com.mealrelay.delivery.enums.DeliveryStatus;
import com.mealrelay.delivery.service.DeliveryService;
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
 * REST endpoints for delivery tracking, OTP issuance, pickup/delivery verification, and failure reporting.
 */
@RestController
@RequestMapping("/api/v1/deliveries")
@RequiredArgsConstructor
@Tag(name = "Deliveries", description = "Physical delivery chain-of-custody and cryptographic OTP verification")
public class DeliveryController {

    private final DeliveryService deliveryService;

    @PostMapping
    @PreAuthorize("hasAnyRole('NGO', 'PROVIDER', 'ADMIN')")
    @Operation(summary = "Create a delivery record for an accepted claim if not already created")
    public ResponseEntity<ApiResponse<DeliveryResponse>> createDelivery(
            @Valid @RequestBody CreateDeliveryRequest request
    ) {
        DeliveryResponse response = deliveryService.createDelivery(
                request.claimId(),
                SecurityUtils.getCurrentUserId(),
                SecurityUtils.getCurrentUserRole()
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Delivery record created", response));
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('VOLUNTEER')")
    @Operation(summary = "List active and completed deliveries assigned to the authenticated volunteer")
    public ResponseEntity<ApiResponse<PageResponse<DeliveryResponse>>> getMyDeliveries(
            @RequestParam(required = false) DeliveryStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageResponse<DeliveryResponse> response = deliveryService.getMyDeliveries(
                SecurityUtils.getCurrentUserId(),
                status,
                page,
                size
        );
        return ResponseEntity.ok(ApiResponse.ok("Volunteer deliveries fetched", response));
    }

    @GetMapping("/{deliveryId}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "View delivery status and OTP metadata (never exposes plaintext OTPs)")
    public ResponseEntity<ApiResponse<DeliveryResponse>> getDeliveryById(@PathVariable UUID deliveryId) {
        DeliveryResponse response = deliveryService.getDeliveryById(
                deliveryId,
                SecurityUtils.getCurrentUserId(),
                SecurityUtils.getCurrentUserRole()
        );
        return ResponseEntity.ok(ApiResponse.ok("Delivery details fetched", response));
    }

    @PostMapping("/{deliveryId}/pickup-otp")
    @PreAuthorize("hasAnyRole('PROVIDER', 'ADMIN')")
    @Operation(summary = "Issue or regenerate a one-time pickup OTP (returned only in this response; stored hashed)")
    public ResponseEntity<ApiResponse<IssuedOtpResponse>> issuePickupOtp(@PathVariable UUID deliveryId) {
        IssuedOtpResponse response = deliveryService.issuePickupOtp(
                deliveryId,
                SecurityUtils.getCurrentUserId(),
                SecurityUtils.getCurrentUserRole()
        );
        return ResponseEntity.ok(ApiResponse.ok("Pickup OTP issued", response));
    }

    @PostMapping("/{deliveryId}/delivery-otp")
    @PreAuthorize("hasAnyRole('NGO', 'ADMIN')")
    @Operation(summary = "Issue or regenerate a one-time delivery OTP (returned only in this response; stored hashed)")
    public ResponseEntity<ApiResponse<IssuedOtpResponse>> issueDeliveryOtp(@PathVariable UUID deliveryId) {
        IssuedOtpResponse response = deliveryService.issueDeliveryOtp(
                deliveryId,
                SecurityUtils.getCurrentUserId(),
                SecurityUtils.getCurrentUserRole()
        );
        return ResponseEntity.ok(ApiResponse.ok("Delivery OTP issued", response));
    }

    @PostMapping("/{deliveryId}/pickup")
    @PreAuthorize("hasRole('VOLUNTEER')")
    @Operation(summary = "Verify 6-digit pickup OTP at Provider and mark delivery PICKED_UP")
    public ResponseEntity<ApiResponse<DeliveryResponse>> verifyPickup(
            @PathVariable UUID deliveryId,
            @Valid @RequestBody PickupOtpRequest request
    ) {
        DeliveryResponse response = deliveryService.verifyPickup(
                deliveryId,
                SecurityUtils.getCurrentUserId(),
                request
        );
        return ResponseEntity.ok(ApiResponse.ok("Pickup verified. Delivery is now picked up.", response));
    }

    @PostMapping("/{deliveryId}/in-transit")
    @PreAuthorize("hasRole('VOLUNTEER')")
    @Operation(summary = "Mark a picked-up delivery as IN_TRANSIT")
    public ResponseEntity<ApiResponse<DeliveryResponse>> markInTransit(@PathVariable UUID deliveryId) {
        DeliveryResponse response = deliveryService.markInTransit(
                deliveryId,
                SecurityUtils.getCurrentUserId()
        );
        return ResponseEntity.ok(ApiResponse.ok("Delivery marked in transit", response));
    }

    @PostMapping("/{deliveryId}/deliver")
    @PreAuthorize("hasRole('VOLUNTEER')")
    @Operation(summary = "Mark delivery as arrived at the claiming NGO (DELIVERED)")
    public ResponseEntity<ApiResponse<DeliveryResponse>> markDelivered(
            @PathVariable UUID deliveryId,
            @RequestBody(required = false) @Valid DeliverRequest request
    ) {
        DeliveryResponse response = deliveryService.markDelivered(
                deliveryId,
                SecurityUtils.getCurrentUserId(),
                request
        );
        return ResponseEntity.ok(ApiResponse.ok("Delivery marked as arrived", response));
    }

    @PostMapping("/{deliveryId}/verify")
    @PreAuthorize("hasAnyRole('NGO', 'ADMIN')")
    @Operation(summary = "Verify 6-digit delivery OTP, mark VERIFIED, free volunteer, and check donation completion")
    public ResponseEntity<ApiResponse<DeliveryResponse>> verifyDelivery(
            @PathVariable UUID deliveryId,
            @Valid @RequestBody VerifyDeliveryRequest request
    ) {
        DeliveryResponse response = deliveryService.verifyDelivery(
                deliveryId,
                SecurityUtils.getCurrentUserId(),
                SecurityUtils.getCurrentUserRole(),
                request
        );
        return ResponseEntity.ok(ApiResponse.ok("Delivery verified successfully", response));
    }

    @PostMapping("/{deliveryId}/fail")
    @PreAuthorize("hasAnyRole('VOLUNTEER', 'ADMIN')")
    @Operation(summary = "Mark delivery FAILED with a mandatory reason and release volunteer")
    public ResponseEntity<ApiResponse<DeliveryResponse>> failDelivery(
            @PathVariable UUID deliveryId,
            @Valid @RequestBody FailDeliveryRequest request
    ) {
        DeliveryResponse response = deliveryService.failDelivery(
                deliveryId,
                SecurityUtils.getCurrentUserId(),
                SecurityUtils.getCurrentUserRole(),
                request
        );
        return ResponseEntity.ok(ApiResponse.ok("Delivery marked as failed", response));
    }
}
