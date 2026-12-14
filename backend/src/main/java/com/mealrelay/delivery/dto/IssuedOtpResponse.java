package com.mealrelay.delivery.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * One-time response returning a newly issued OTP strictly to the authorized issuer
 * (owning {@code PROVIDER} for pickup OTP, claiming {@code NGO} for delivery OTP, or {@code ADMIN}).
 * Only the cryptographic hash is stored in persistence.
 */
public record IssuedOtpResponse(
        UUID deliveryId,
        String otpType,
        String otp,
        Instant expiresAt,
        int maxAttempts
) {
}
