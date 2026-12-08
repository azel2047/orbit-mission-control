package com.orbit.exception;

/** Thrown when an operation violates an ORBIT business rule (enforced in the service layer). */
public class BusinessRuleException extends RuntimeException {
    public BusinessRuleException(String message) {
        super(message);
    }
}
