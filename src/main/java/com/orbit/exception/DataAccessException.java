package com.orbit.exception;

import java.sql.SQLException;

/**
 * Unchecked wrapper for JDBC failures. Translates common PostgreSQL SQLSTATE codes into
 * a {@link Kind} so the service/UI layers can show meaningful messages.
 */
public class DataAccessException extends RuntimeException {

    public enum Kind { CONNECTION, UNIQUE_VIOLATION, FOREIGN_KEY_VIOLATION, CHECK_VIOLATION, NOT_NULL_VIOLATION, OTHER }

    private final Kind kind;

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
        this.kind = classify(cause);
    }

    public DataAccessException(String message) {
        super(message);
        this.kind = Kind.OTHER;
    }

    public Kind getKind() {
        return kind;
    }

    private static Kind classify(Throwable t) {
        if (t instanceof SQLException sql && sql.getSQLState() != null) {
            String state = sql.getSQLState();
            return switch (state) {
                case "23505" -> Kind.UNIQUE_VIOLATION;
                case "23503" -> Kind.FOREIGN_KEY_VIOLATION;
                case "23514" -> Kind.CHECK_VIOLATION;
                case "23502" -> Kind.NOT_NULL_VIOLATION;
                default -> state.startsWith("08") || state.equals("28P01") || state.equals("3D000")
                        ? Kind.CONNECTION : Kind.OTHER;
            };
        }
        return Kind.OTHER;
    }

    /** Human readable message suitable for end users. */
    public String userMessage() {
        return switch (kind) {
            case CONNECTION -> "Unable to reach the PostgreSQL database. Check that the server is running and the credentials are correct.";
            case UNIQUE_VIOLATION -> "A record with the same unique value already exists.";
            case FOREIGN_KEY_VIOLATION -> "This record is referenced by other records and cannot be changed or removed.";
            case CHECK_VIOLATION -> "The data violates a database rule (invalid value).";
            case NOT_NULL_VIOLATION -> "A required value is missing.";
            default -> getMessage();
        };
    }
}
