package com.mealrelay.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an authenticated caller lacks ownership or permission for a resource.
 */
public class ForbiddenActionException extends MealRelayException {

    public ForbiddenActionException(String message) {
        super(HttpStatus.FORBIDDEN, "FORBIDDEN_ACTION", message);
    }

    public ForbiddenActionException(String errorCode, String message) {
        super(HttpStatus.FORBIDDEN, errorCode, message);
    }
}
