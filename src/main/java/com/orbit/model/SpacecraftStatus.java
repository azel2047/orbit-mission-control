package com.orbit.model;

/** Spacecraft operational status. Only {@link #OPERATIONAL} vehicles can be assigned to missions. */
public enum SpacecraftStatus {
    OPERATIONAL("Operational"),
    MAINTENANCE("Maintenance"),
    IN_DEVELOPMENT("In Development"),
    RETIRED("Retired");

    private final String label;

    SpacecraftStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    @Override
    public String toString() {
        return label;
    }
}
