package com.mealrelay.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a requested entity UUID does not exist or has been soft-deleted.
 */
public class ResourceNotFoundException extends MealRelayException {

    public ResourceNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", message);
    }
}
