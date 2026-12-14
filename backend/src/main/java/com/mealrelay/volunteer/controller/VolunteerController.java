package com.mealrelay.volunteer.controller;

import com.mealrelay.common.dto.ApiResponse;
import com.mealrelay.common.dto.PageResponse;
import com.mealrelay.common.security.SecurityUtils;
import com.mealrelay.volunteer.dto.AssignVolunteerRequest;
import com.mealrelay.volunteer.dto.AvailableVolunteerResponse;
import com.mealrelay.volunteer.dto.OpenDeliveryTaskResponse;
import com.mealrelay.volunteer.dto.ReleaseAssignmentRequest;
import com.mealrelay.volunteer.dto.UpdateAvailabilityRequest;
import com.mealrelay.volunteer.dto.UpdateVolunteerProfileRequest;
import com.mealrelay.volunteer.dto.VolunteerAssignmentResponse;
import com.mealrelay.volunteer.dto.VolunteerProfileResponse;
import com.mealrelay.volunteer.service.VolunteerAssignmentService;
import com.mealrelay.volunteer.service.VolunteerProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for volunteer profiles, availability, open task discovery, and assignments.
 */
@RestController
@RequestMapping("/api/v1/volunteers")
@RequiredArgsConstructor
@Tag(name = "Volunteers", description = "Volunteer profiles, availability, and task assignments")
public class VolunteerController {

    private final VolunteerProfileService volunteerProfileService;
    private final VolunteerAssignmentService volunteerAssignmentService;

    @GetMapping("/me")
    @PreAuthorize("hasRole('VOLUNTEER')")
    @Operation(summary = "Get the authenticated volunteer's profile")
    public ResponseEntity<ApiResponse<VolunteerProfileResponse>> getMyProfile() {
        VolunteerProfileResponse response = volunteerProfileService.getMyProfile(SecurityUtils.getCurrentUserId());
        return ResponseEntity.ok(ApiResponse.ok("Volunteer profile fetched", response));
    }

    @PutMapping("/me")
    @PreAuthorize("hasRole('VOLUNTEER')")
    @Operation(summary = "Update the authenticated volunteer's location, vehicle, and capacity")
    public ResponseEntity<ApiResponse<VolunteerProfileResponse>> updateMyProfile(
            @Valid @RequestBody UpdateVolunteerProfileRequest request
    ) {
        VolunteerProfileResponse response = volunteerProfileService.updateMyProfile(
                SecurityUtils.getCurrentUserId(),
                request
        );
        return ResponseEntity.ok(ApiResponse.ok("Volunteer profile updated", response));
    }

    @PatchMapping("/me/availability")
    @PreAuthorize("hasRole('VOLUNTEER')")
    @Operation(summary = "Toggle volunteer availability between AVAILABLE and OFFLINE (verified volunteers only)")
    public ResponseEntity<ApiResponse<VolunteerProfileResponse>> updateAvailability(
            @Valid @RequestBody UpdateAvailabilityRequest request
    ) {
        VolunteerProfileResponse response = volunteerProfileService.updateAvailability(
                SecurityUtils.getCurrentUserId(),
                request
        );
        return ResponseEntity.ok(ApiResponse.ok("Availability status updated", response));
    }

    @GetMapping("/available")
    @PreAuthorize("hasAnyRole('NGO', 'ADMIN')")
    @Operation(summary = "List VERIFIED and AVAILABLE volunteers optionally filtered by city")
    public ResponseEntity<ApiResponse<List<AvailableVolunteerResponse>>> listAvailableVolunteers(
            @RequestParam(required = false) String city
    ) {
        List<AvailableVolunteerResponse> response = volunteerProfileService.listAvailableVolunteers(
                SecurityUtils.getCurrentUserId(),
                SecurityUtils.getCurrentUserRole(),
                city
        );
        return ResponseEntity.ok(ApiResponse.ok("Available volunteers fetched", response));
    }

    @GetMapping("/tasks/open")
    @PreAuthorize("hasRole('VOLUNTEER')")
    @Operation(summary = "List open unassigned delivery tasks for verified volunteers")
    public ResponseEntity<ApiResponse<PageResponse<OpenDeliveryTaskResponse>>> getOpenTasks(
            @RequestParam(required = false) String city,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageResponse<OpenDeliveryTaskResponse> response = volunteerAssignmentService.getOpenTasks(
                SecurityUtils.getCurrentUserId(),
                city,
                page,
                size
        );
        return ResponseEntity.ok(ApiResponse.ok("Open delivery tasks fetched", response));
    }

    @PostMapping("/assignments/{targetId}/accept")
    @PreAuthorize("hasRole('VOLUNTEER')")
    @Operation(summary = "Accept an open claim or confirm an assigned task")
    public ResponseEntity<ApiResponse<VolunteerAssignmentResponse>> acceptAssignment(@PathVariable UUID targetId) {
        VolunteerAssignmentResponse response = volunteerAssignmentService.acceptTask(
                targetId,
                SecurityUtils.getCurrentUserId()
        );
        return ResponseEntity.ok(ApiResponse.ok("Delivery task accepted", response));
    }

    @PostMapping("/assignments/{claimId}/assign")
    @PreAuthorize("hasAnyRole('NGO', 'ADMIN')")
    @Operation(summary = "Assign a specific verified and available volunteer to an accepted claim")
    public ResponseEntity<ApiResponse<VolunteerAssignmentResponse>> assignVolunteer(
            @PathVariable UUID claimId,
            @Valid @RequestBody AssignVolunteerRequest request
    ) {
        VolunteerAssignmentResponse response = volunteerAssignmentService.assignVolunteer(
                claimId,
                SecurityUtils.getCurrentUserId(),
                SecurityUtils.getCurrentUserRole(),
                request.volunteerUserId()
        );
        return ResponseEntity.ok(ApiResponse.ok("Volunteer assigned to claim", response));
    }

    @PostMapping("/assignments/{assignmentId}/reject")
    @PreAuthorize("hasRole('VOLUNTEER')")
    @Operation(summary = "Reject an ASSIGNED task before accepting")
    public ResponseEntity<ApiResponse<VolunteerAssignmentResponse>> rejectAssignment(
            @PathVariable UUID assignmentId,
            @Valid @RequestBody ReleaseAssignmentRequest request
    ) {
        VolunteerAssignmentResponse response = volunteerAssignmentService.rejectAssignment(
                assignmentId,
                SecurityUtils.getCurrentUserId(),
                request.reason()
        );
        return ResponseEntity.ok(ApiResponse.ok("Assignment rejected and returned to open pool", response));
    }

    @PostMapping("/assignments/{assignmentId}/release")
    @PreAuthorize("hasRole('VOLUNTEER')")
    @Operation(summary = "Release an ASSIGNED or ACCEPTED task prior to pickup")
    public ResponseEntity<ApiResponse<VolunteerAssignmentResponse>> releaseAssignment(
            @PathVariable UUID assignmentId,
            @Valid @RequestBody ReleaseAssignmentRequest request
    ) {
        VolunteerAssignmentResponse response = volunteerAssignmentService.releaseAssignment(
                assignmentId,
                SecurityUtils.getCurrentUserId(),
                request.reason()
        );
        return ResponseEntity.ok(ApiResponse.ok("Assignment released and returned to open pool", response));
    }

    @GetMapping("/assignments/active")
    @PreAuthorize("hasRole('VOLUNTEER')")
    @Operation(summary = "View active assignments for the authenticated volunteer")
    public ResponseEntity<ApiResponse<PageResponse<VolunteerAssignmentResponse>>> getActiveAssignments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageResponse<VolunteerAssignmentResponse> response = volunteerAssignmentService.getActiveAssignments(
                SecurityUtils.getCurrentUserId(),
                page,
                size
        );
        return ResponseEntity.ok(ApiResponse.ok("Active assignments fetched", response));
    }

    @GetMapping("/assignments/completed")
    @PreAuthorize("hasRole('VOLUNTEER')")
    @Operation(summary = "View completed assignments for the authenticated volunteer")
    public ResponseEntity<ApiResponse<PageResponse<VolunteerAssignmentResponse>>> getCompletedAssignments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageResponse<VolunteerAssignmentResponse> response = volunteerAssignmentService.getCompletedAssignments(
                SecurityUtils.getCurrentUserId(),
                page,
                size
        );
        return ResponseEntity.ok(ApiResponse.ok("Completed assignments fetched", response));
    }

    @GetMapping("/assignments")
    @PreAuthorize("hasRole('VOLUNTEER')")
    @Operation(summary = "View all assignments for the authenticated volunteer")
    public ResponseEntity<ApiResponse<PageResponse<VolunteerAssignmentResponse>>> getAllAssignments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageResponse<VolunteerAssignmentResponse> response = volunteerAssignmentService.getAllAssignments(
                SecurityUtils.getCurrentUserId(),
                page,
                size
        );
        return ResponseEntity.ok(ApiResponse.ok("Volunteer assignments fetched", response));
    }
}
