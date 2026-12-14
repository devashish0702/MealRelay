package com.mealrelay.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an unapproved (PENDING or REJECTED) account attempts a verified-only action.
 */
public class AccountNotVerifiedException extends MealRelayException {

    public AccountNotVerifiedException(String message) {
        super(HttpStatus.FORBIDDEN, "ACCOUNT_NOT_VERIFIED", message);
    }
}
