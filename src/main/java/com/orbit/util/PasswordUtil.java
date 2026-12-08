package com.orbit.util;

import org.mindrot.jbcrypt.BCrypt;

/** BCrypt password hashing. Plaintext passwords are never stored. */
public final class PasswordUtil {

    private static final int LOG_ROUNDS = 10;

    private PasswordUtil() {
    }

    public static String hash(String plain) {
        if (plain == null || plain.isEmpty()) {
            throw new IllegalArgumentException("Password must not be empty");
        }
        return BCrypt.hashpw(plain, BCrypt.gensalt(LOG_ROUNDS));
    }

    /** Constant-time verification; returns {@code false} for malformed hashes instead of throwing. */
    public static boolean verify(String plain, String hash) {
        if (plain == null || hash == null || !hash.startsWith("$2")) return false;
        try {
            // jBCrypt only understands the $2a$ prefix; $2b$/$2y$ are algorithmically identical.
            String normalized = hash.startsWith("$2b$") || hash.startsWith("$2y$") ? "$2a$" + hash.substring(4) : hash;
            return BCrypt.checkpw(plain, normalized);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
