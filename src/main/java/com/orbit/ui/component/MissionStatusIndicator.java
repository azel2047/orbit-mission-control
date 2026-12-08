package com.orbit.ui.component;

import com.orbit.model.AstronautStatus;
import com.orbit.model.MissionStatus;
import com.orbit.model.Severity;
import com.orbit.model.SpacecraftStatus;
import javafx.scene.control.Label;

/** Restrained editorial status badge for missions, astronauts, spacecraft and log severities. */
public class MissionStatusIndicator extends Label {

    public MissionStatusIndicator(String text, String variant) {
        super(text == null ? "" : text.toUpperCase());
        getStyleClass().addAll("badge", variant);
    }

    public static MissionStatusIndicator of(MissionStatus st) {
        if (st == null) return new MissionStatusIndicator("UNKNOWN", "badge-muted");
        String v = switch (st) {
            case IN_PROGRESS -> "badge-live";
            case READY -> "badge-cyan";
            case PREPARATION, PLANNED -> "badge-gold";
            case COMPLETED -> "badge-success";
            case FAILED -> "badge-danger";
            case CANCELLED -> "badge-muted";
        };
        return new MissionStatusIndicator(st.label(), v);
    }

    public static MissionStatusIndicator of(AstronautStatus st) {
        if (st == null) return new MissionStatusIndicator("UNKNOWN", "badge-muted");
        String v = switch (st) {
            case AVAILABLE -> "badge-success";
            case ON_MISSION -> "badge-cyan";
            case TRAINING -> "badge-gold";
            case MEDICAL_LEAVE -> "badge-danger";
            case RETIRED -> "badge-muted";
        };
        return new MissionStatusIndicator(st.label(), v);
    }

    public static MissionStatusIndicator of(SpacecraftStatus st) {
        if (st == null) return new MissionStatusIndicator("UNKNOWN", "badge-muted");
        String v = switch (st) {
            case OPERATIONAL -> "badge-success";
            case MAINTENANCE -> "badge-warning";
            case IN_DEVELOPMENT -> "badge-cyan";
            case RETIRED -> "badge-muted";
        };
        return new MissionStatusIndicator(st.label(), v);
    }

    public static MissionStatusIndicator of(Severity sev) {
        if (sev == null) return new MissionStatusIndicator("INFO", "badge-info");
        String v = switch (sev) {
            case SUCCESS -> "badge-success";
            case INFO -> "badge-info";
            case WARNING -> "badge-warning";
            case CRITICAL -> "badge-critical";
        };
        return new MissionStatusIndicator(sev.label(), v);
    }
}
