package com.mealrelay.auth.controller;

import com.mealrelay.auth.dto.AuthTokenResponse;
import com.mealrelay.auth.dto.CurrentUserResponse;
import com.mealrelay.auth.dto.LoginRequest;
import com.mealrelay.auth.dto.LogoutRequest;
import com.mealrelay.auth.dto.RefreshTokenRequest;
import com.mealrelay.auth.dto.RegisterRequest;
import com.mealrelay.auth.service.AuthService;
import com.mealrelay.common.dto.ApiResponse;
import com.mealrelay.common.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for registration, login, refresh token rotation, logout, and current user lookup.
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Registration, login, JWT token refresh, and logout")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    @Operation(summary = "Register a new PROVIDER, NGO, or VOLUNTEER user")
    public ResponseEntity<ApiResponse<AuthTokenResponse>> register(@Valid @RequestBody RegisterRequest request) {
        AuthTokenResponse response = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Registration successful. Account is pending admin verification.", response));
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate with email and password to obtain JWT access and refresh tokens")
    public ResponseEntity<ApiResponse<AuthTokenResponse>> login(@Valid @RequestBody LoginRequest request) {
        AuthTokenResponse response = authService.login(request);
        return ResponseEntity.ok(ApiResponse.ok("Login successful", response));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotate a valid refresh token and issue a new JWT access token")
    public ResponseEntity<ApiResponse<AuthTokenResponse>> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        AuthTokenResponse response = authService.refresh(request);
        return ResponseEntity.ok(ApiResponse.ok("Token refreshed successfully", response));
    }

    @PostMapping("/logout")
    @Operation(summary = "Revoke active refresh token(s) for the authenticated user")
    public ResponseEntity<ApiResponse<Void>> logout(@Valid @RequestBody(required = false) LogoutRequest request) {
        authService.logout(SecurityUtils.getCurrentUserId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Logout successful"));
    }

    @GetMapping("/me")
    @Operation(summary = "Get the currently authenticated user and linked profile summary")
    public ResponseEntity<ApiResponse<CurrentUserResponse>> me() {
        CurrentUserResponse response = authService.getCurrentUser(SecurityUtils.getCurrentUserId());
        return ResponseEntity.ok(ApiResponse.ok("Current user fetched", response));
    }
}
