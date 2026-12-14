package com.mealrelay.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a unique constraint (e.g., duplicate email or active assignment) would be violated.
 */
public class DuplicateResourceException extends MealRelayException {

    public DuplicateResourceException(String message) {
        super(HttpStatus.CONFLICT, "DUPLICATE_RESOURCE", message);
    }
}
