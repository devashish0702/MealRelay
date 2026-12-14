package com.mealrelay.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when authentication fails or a refresh token is invalid, expired, or revoked.
 */
public class UnauthorizedException extends MealRelayException {

    public UnauthorizedException(String message) {
        super(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", message);
    }

    public UnauthorizedException(String errorCode, String message) {
        super(HttpStatus.UNAUTHORIZED, errorCode, message);
    }
}
