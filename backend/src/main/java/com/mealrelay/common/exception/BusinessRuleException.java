package com.mealrelay.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an incoming request violates domain validation rules.
 */
public class BusinessRuleException extends MealRelayException {

    public BusinessRuleException(String message) {
        super(HttpStatus.BAD_REQUEST, "BUSINESS_RULE_VIOLATION", message);
    }

    public BusinessRuleException(String errorCode, String message) {
        super(HttpStatus.BAD_REQUEST, errorCode, message);
    }
}
