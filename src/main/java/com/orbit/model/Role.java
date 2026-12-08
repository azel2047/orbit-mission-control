package com.orbit.model;

/** Application roles used for role-based access control. */
public enum Role {
    ADMIN("Administrator"),
    OPERATOR("Operator"),
    VIEWER("Viewer");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Whether this role may create, update or delete operational data. */
    public boolean canWrite() {
        return this != VIEWER;
    }

    @Override
    public String toString() {
        return label;
    }
}
