package com.mealrelay.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Base runtime exception for MealRelay domain and application errors.
 */
@Getter
public class MealRelayException extends RuntimeException {

    private final HttpStatus status;
    private final String errorCode;

    public MealRelayException(HttpStatus status, String errorCode, String message) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
    }
}
