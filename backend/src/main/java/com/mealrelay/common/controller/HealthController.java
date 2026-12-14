package com.mealrelay.common.controller;

import com.mealrelay.common.dto.ApiResponse;
import com.mealrelay.common.dto.HealthStatusResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public health check endpoint verifying the API is reachable and responsive.
 */
@RestController
@RequestMapping("/api/v1/health")
@Tag(name = "Health", description = "Service health check endpoints")
public class HealthController {

    private final String applicationName;

    public HealthController(@Value("${spring.application.name:mealrelay-backend}") String applicationName) {
        this.applicationName = applicationName;
    }

    @GetMapping
    @Operation(summary = "Check API health status")
    public ResponseEntity<ApiResponse<HealthStatusResponse>> health() {
        HealthStatusResponse payload = new HealthStatusResponse("UP", applicationName, Instant.now());
        return ResponseEntity.ok(ApiResponse.ok("MealRelay API is running", payload));
    }
}
