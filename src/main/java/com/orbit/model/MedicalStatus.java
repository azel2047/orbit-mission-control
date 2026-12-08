package com.orbit.model;

/** Flight medical certification state. */
public enum MedicalStatus {
    FIT("Fit for Flight"),
    MONITORING("Under Monitoring"),
    UNFIT("Unfit");

    private final String label;

    MedicalStatus(String label) {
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
