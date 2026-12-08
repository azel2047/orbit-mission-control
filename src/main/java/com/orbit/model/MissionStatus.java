package com.orbit.model;

import java.util.EnumSet;
import java.util.Set;

/** Mission lifecycle with the allowed status transitions. */
public enum MissionStatus {
    PLANNED("Planned"),
    PREPARATION("Preparation"),
    READY("Ready"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled"),
    FAILED("Failed");

    private final String label;

    MissionStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Terminal statuses: no further transitions and no new crew assignments. */
    public boolean isTerminal() {
        return this == COMPLETED || this == CANCELLED || this == FAILED;
    }

    /** Statuses that occupy crew members (used for overlap checks). */
    public boolean isActive() {
        return !isTerminal();
    }

    public Set<MissionStatus> allowedTransitions() {
        return switch (this) {
            case PLANNED -> EnumSet.of(PREPARATION, CANCELLED);
            case PREPARATION -> EnumSet.of(PLANNED, READY, CANCELLED);
            case READY -> EnumSet.of(PREPARATION, IN_PROGRESS, CANCELLED);
            case IN_PROGRESS -> EnumSet.of(COMPLETED, FAILED);
            case COMPLETED, CANCELLED, FAILED -> EnumSet.noneOf(MissionStatus.class);
        };
    }

    public boolean canTransitionTo(MissionStatus target) {
        return allowedTransitions().contains(target);
    }

    public static MissionStatus fromDb(String value) {
        return value == null ? PLANNED : MissionStatus.valueOf(value);
    }

    @Override
    public String toString() {
        return label;
    }
}
