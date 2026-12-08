package com.orbit.exception;

/** Thrown when the signed-in user lacks the role required for an operation. */
public class AuthorizationException extends RuntimeException {
    public AuthorizationException(String message) {
        super(message);
    }
}
