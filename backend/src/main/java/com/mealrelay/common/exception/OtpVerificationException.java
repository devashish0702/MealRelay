package com.mealrelay.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a pickup/delivery OTP is invalid or attempt limit is exceeded.
 */
public class OtpVerificationException extends MealRelayException {

    public OtpVerificationException(String message) {
        super(HttpStatus.CONFLICT, "OTP_VERIFICATION_FAILED", message);
    }
}
