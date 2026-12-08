package com.orbit.model;

/** Astronaut availability. Only {@link #AVAILABLE} astronauts can be assigned to missions. */
public enum AstronautStatus {
    AVAILABLE("Available"),
    ON_MISSION("On Mission"),
    TRAINING("Training"),
    MEDICAL_LEAVE("Medical Leave"),
    RETIRED("Retired");

    private final String label;

    AstronautStatus(String label) {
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
