package com.mealrelay.common.security;

import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Cryptographic OTP generation, salted hashing, verification, and expiration calculation service.
 * Plaintext OTPs are never logged or stored in the database.
 */
@Service
@RequiredArgsConstructor
public class OtpService {

    public static final int MAX_OTP_ATTEMPTS = 5;

    private final PasswordEncoder passwordEncoder;

    @Value("${app.delivery.otp-ttl-minutes:120}")
    private long otpTtlMinutes = 120L;

    /**
     * Generates a cryptographically random 6-digit numeric OTP.
     */
    public String generateRawOtp() {
        return OtpGenerator.generateSixDigitOtp();
    }

    /**
     * Hashes a raw OTP using salted BCrypt so plaintext OTPs are never persisted.
     */
    public String hashOtp(String rawOtp) {
        if (rawOtp == null || rawOtp.isBlank()) {
            throw new IllegalArgumentException("OTP cannot be blank");
        }
        return passwordEncoder.encode(rawOtp);
    }

    /**
     * Verifies a candidate OTP against a stored salted hash without exposing plaintext.
     */
    public boolean matches(String rawOtp, String otpHash) {
        if (rawOtp == null || otpHash == null || otpHash.isBlank()) {
            return false;
        }
        return passwordEncoder.matches(rawOtp, otpHash);
    }

    /**
     * Computes OTP expiration capped at both the configured OTP TTL and the donation safety expiry.
     */
    public Instant computeExpiry(Instant now, Instant donationExpiryAt) {
        Instant ttlExpiry = now.plus(Duration.ofMinutes(Math.max(otpTtlMinutes, 5L)));
        if (donationExpiryAt != null && donationExpiryAt.isBefore(ttlExpiry)) {
            return donationExpiryAt;
        }
        return ttlExpiry;
    }
}
