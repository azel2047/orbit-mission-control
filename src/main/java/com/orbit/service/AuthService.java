package com.orbit.service;

import com.orbit.dao.UserDAO;
import com.orbit.exception.BusinessRuleException;
import com.orbit.exception.ValidationException;
import com.orbit.model.Role;
import com.orbit.model.User;
import com.orbit.session.UserSession;
import com.orbit.util.PasswordUtil;
import com.orbit.util.ValidationUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Optional;

/** Authentication and ADMIN-only user account management. */
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserDAO userDAO;

    public AuthService(UserDAO userDAO) {
        this.userDAO = userDAO;
    }

    /** Authenticates credentials against PostgreSQL using BCrypt and starts {@link UserSession}. */
    public User login(String username, String plainPassword) {
        if (ValidationUtil.isBlank(username) || ValidationUtil.isBlank(plainPassword)) {
            throw new ValidationException("Username and password are required.");
        }
        Optional<User> opt = userDAO.findByUsername(username.trim());
        if (opt.isEmpty()) {
            throw new BusinessRuleException("Invalid username or password.");
        }
        User user = opt.get();
        if (!user.isActive()) {
            throw new BusinessRuleException("This account has been deactivated. Contact an administrator.");
        }
        if (!PasswordUtil.verify(plainPassword, user.getPasswordHash())) {
            throw new BusinessRuleException("Invalid username or password.");
        }
        UserSession.start(user);
        log.info("User {} ({}) signed in", user.getUsername(), user.getRole());
        return user;
    }

    public void logout() {
        UserSession.current().ifPresent(s -> log.info("User {} signed out", s.getUser().getUsername()));
        UserSession.clear();
    }

    /** Allows the currently signed-in user to change their own password. */
    public void changeOwnPassword(String currentPassword, String newPassword) {
        User me = UserSession.requireUser();
        User fresh = userDAO.findById(me.getUserId())
                .orElseThrow(() -> new BusinessRuleException("Account no longer exists."));
        if (!PasswordUtil.verify(currentPassword, fresh.getPasswordHash())) {
            throw new BusinessRuleException("Current password is incorrect.");
        }
        if (!ValidationUtil.isStrongPassword(newPassword)) {
            throw new ValidationException("New password must be 8–72 characters with uppercase, lowercase, digit and symbol.");
        }
        String hash = PasswordUtil.hash(newPassword);
        userDAO.updatePassword(me.getUserId(), hash, false);
        me.setPasswordHash(hash);
        me.setMustChangePassword(false);
    }

    // ---- ADMIN user management -------------------------------------------

    public List<User> searchUsers(String keyword, Role role) {
        UserSession.requireAdmin();
        return userDAO.search(keyword, role);
    }

    public User createUser(User user, String plainPassword) {
        UserSession.requireAdmin();
        List<String> errors = user.validate();
        if (!ValidationUtil.isStrongPassword(plainPassword)) {
            errors.add("Password must be 8–72 characters with uppercase, lowercase, digit and symbol.");
        }
        if (!errors.isEmpty()) throw new ValidationException(errors);
        if (userDAO.findByUsername(user.getUsername()).isPresent()) {
            throw new BusinessRuleException("Username '" + user.getUsername() + "' is already taken.");
        }
        user.setPasswordHash(PasswordUtil.hash(plainPassword));
        return userDAO.create(user);
    }

    public void updateUser(User updated) {
        UserSession.requireAdmin();
        List<String> errors = updated.validate();
        if (!errors.isEmpty()) throw new ValidationException(errors);
        User existing = userDAO.findById(updated.getUserId())
                .orElseThrow(() -> new BusinessRuleException("User not found."));
        // Prevent removing or deactivating the last active administrator.
        boolean wasActiveAdmin = existing.getRole() == Role.ADMIN && existing.isActive();
        boolean willBeActiveAdmin = updated.getRole() == Role.ADMIN && updated.isActive();
        if (wasActiveAdmin && !willBeActiveAdmin && userDAO.countActiveAdmins() <= 1) {
            throw new BusinessRuleException("Cannot deactivate or demote the only active administrator account.");
        }
        userDAO.update(updated);
    }

    public void setUserActive(long userId, boolean active) {
        UserSession.requireAdmin();
        User target = userDAO.findById(userId)
                .orElseThrow(() -> new BusinessRuleException("User not found."));
        if (!active && target.getRole() == Role.ADMIN && target.isActive() && userDAO.countActiveAdmins() <= 1) {
            throw new BusinessRuleException("Cannot deactivate the only active administrator account.");
        }
        userDAO.setActive(userId, active);
    }

    public void resetPassword(long userId, String newPlainPassword, boolean mustChange) {
        UserSession.requireAdmin();
        if (!ValidationUtil.isStrongPassword(newPlainPassword)) {
            throw new ValidationException("Password must be 8–72 characters with uppercase, lowercase, digit and symbol.");
        }
        userDAO.findById(userId).orElseThrow(() -> new BusinessRuleException("User not found."));
        userDAO.updatePassword(userId, PasswordUtil.hash(newPlainPassword), mustChange);
    }
}
