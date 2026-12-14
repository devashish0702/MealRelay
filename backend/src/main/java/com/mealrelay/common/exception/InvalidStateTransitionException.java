package com.mealrelay.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an operation attempts an illegal entity lifecycle transition.
 */
public class InvalidStateTransitionException extends MealRelayException {

    public InvalidStateTransitionException(String message) {
        super(HttpStatus.CONFLICT, "INVALID_STATE_TRANSITION", message);
    }
}
