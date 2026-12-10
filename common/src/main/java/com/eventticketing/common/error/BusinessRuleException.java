package com.eventticketing.common.error;

/** Thrown by the domain layer when a business rule is violated. Mapped to 409. */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
