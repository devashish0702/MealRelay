package com.mealrelay.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a submitted pickup or delivery OTP fails hash verification.
 */
public class InvalidOtpException extends MealRelayException {

    public InvalidOtpException(String message) {
        super(HttpStatus.BAD_REQUEST, "INVALID_OTP", message);
    }
}
