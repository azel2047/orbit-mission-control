package com.orbit.model;

import com.orbit.util.ValidationUtil;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Application user account mapped to the {@code users} table. */
public class User {

    private long userId;
    private String username;
    private String passwordHash;
    private String fullName;
    private String email;
    private Role role = Role.VIEWER;
    private boolean active = true;
    private boolean mustChangePassword;
    private LocalDateTime createdAt;

    public User() {
    }

    public User(long userId, String username, String passwordHash, String fullName,
                String email, Role role, boolean active, boolean mustChangePassword, LocalDateTime createdAt) {
        this.userId = userId;
        this.username = username;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.email = email;
        this.role = role != null ? role : Role.VIEWER;
        this.active = active;
        this.mustChangePassword = mustChangePassword;
        this.createdAt = createdAt;
    }

    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        if (!ValidationUtil.isValidUsername(username)) {
            errors.add("Username must be 3–50 characters (letters, digits, '.', '_', '-').");
        }
        ValidationUtil.required(errors, fullName, "Full name");
        ValidationUtil.maxLength(errors, fullName, 100, "Full name");
        if (!ValidationUtil.isBlank(email) && !ValidationUtil.isValidEmail(email)) {
            errors.add("Email address is not valid.");
        }
        ValidationUtil.required(errors, role, "Role");
        return errors;
    }

    public long getUserId() { return userId; }
    public void setUserId(long userId) { this.userId = userId; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public boolean isMustChangePassword() { return mustChangePassword; }
    public void setMustChangePassword(boolean mustChangePassword) { this.mustChangePassword = mustChangePassword; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public String initials() {
        if (fullName == null || fullName.isBlank()) return username != null && !username.isEmpty()
                ? username.substring(0, 1).toUpperCase() : "U";
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase();
    }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof User u && userId > 0 && userId == u.userId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId);
    }

    @Override
    public String toString() {
        return fullName + " (" + username + ")";
    }
}
