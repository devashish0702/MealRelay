package com.mealrelay.common.security;

import java.security.SecureRandom;

/**
 * Generates cryptographically random 6-digit numeric OTP codes for pickup and delivery handoffs.
 */
public final class OtpGenerator {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int OTP_BOUND = 1_000_000;

    private OtpGenerator() {
    }

    public static String generateSixDigitOtp() {
        return String.format("%06d", SECURE_RANDOM.nextInt(OTP_BOUND));
    }
}
