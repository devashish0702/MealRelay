package com.mealrelay.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an NGO requests more food quantity than remains available.
 */
public class InsufficientQuantityException extends MealRelayException {

    public InsufficientQuantityException(String message) {
        super(HttpStatus.CONFLICT, "INSUFFICIENT_QUANTITY", message);
    }
}
