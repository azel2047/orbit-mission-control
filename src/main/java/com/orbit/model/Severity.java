package com.orbit.model;

/** Mission log severity levels. */
public enum Severity {
    INFO("Info"),
    WARNING("Warning"),
    CRITICAL("Critical"),
    SUCCESS("Success");

    private final String label;

    Severity(String label) {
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
