package com.orbit.session;

import com.orbit.exception.AuthorizationException;
import com.orbit.model.Role;
import com.orbit.model.User;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Holds the authenticated user for the current desktop session.
 * All service-layer write checks consult this session.
 */
public final class UserSession {

    private static volatile UserSession current;

    private final User user;
    private final LocalDateTime signedInAt;

    private UserSession(User user) {
        this.user = user;
        this.signedInAt = LocalDateTime.now();
    }

    public static void start(User user) {
        current = new UserSession(user);
    }

    public static void clear() {
        current = null;
    }

    public static Optional<UserSession> current() {
        return Optional.ofNullable(current);
    }

    public static User requireUser() {
        UserSession s = current;
        if (s == null) {
            throw new AuthorizationException("You must be signed in to perform this action.");
        }
        return s.user;
    }

    public static void requireWriteAccess() {
        User u = requireUser();
        if (!u.getRole().canWrite()) {
            throw new AuthorizationException("Viewer accounts have read-only access.");
        }
    }

    public static void requireAdmin() {
        User u = requireUser();
        if (u.getRole() != Role.ADMIN) {
            throw new AuthorizationException("Administrator privileges are required for this action.");
        }
    }

    public User getUser() {
        return user;
    }

    public LocalDateTime getSignedInAt() {
        return signedInAt;
    }

    public boolean isAdmin() {
        return user.getRole() == Role.ADMIN;
    }

    public boolean canWrite() {
        return user.getRole().canWrite();
    }
}
