package com.mealrelay.auth.dto;

import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.user.enums.UserRole;
import java.util.UUID;

/**
 * Response payload containing JWT access token, opaque refresh token, and user role summary.
 */
public record AuthTokenResponse(
        UUID userId,
        String email,
        UserRole role,
        VerificationStatus verificationStatus,
        String accessToken,
        String refreshToken,
        long expiresInSeconds
) {
}
