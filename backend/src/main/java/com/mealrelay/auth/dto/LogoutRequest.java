package com.mealrelay.auth.dto;

/**
 * Optional request payload for revoking a specific refresh token on logout.
 */
public record LogoutRequest(
        String refreshToken
) {
}
