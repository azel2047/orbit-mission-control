package com.orbit.ui.component;

import com.orbit.model.Astronaut;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Reusable astronaut summary header card used in profile drawers and crew lists. */
public class AstronautProfile extends HBox {

    public AstronautProfile(Astronaut a) {
        setSpacing(14);
        setAlignment(Pos.CENTER_LEFT);
        setPadding(new Insets(14));
        getStyleClass().add("orbit-surface-alt");

        StackPane avatar = new StackPane();
        avatar.setPrefSize(48, 48);
        avatar.setMinSize(48, 48);
        avatar.setStyle("-fx-background-color: #1C1A16; -fx-border-color: #C6A675; -fx-border-width: 1;");
        String[] parts = a.getFullName() != null ? a.getFullName().trim().split("\\s+") : new String[]{"A"};
        String initials = parts.length > 1
                ? (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase()
                : parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        Label initLbl = new Label(initials);
        initLbl.getStyleClass().add("mono-gold");
        avatar.getChildren().add(initLbl);

        VBox info = new VBox(3);
        HBox.setHgrow(info, Priority.ALWAYS);
        Label name = new Label(a.getFullName());
        name.getStyleClass().add("editorial-h2");
        Label sub = new Label((a.getSpecialization() != null ? a.getSpecialization() : "Astronaut")
                + "  ·  " + (a.getNationality() != null ? a.getNationality() : "—")
                + "  ·  " + a.getExperienceYears() + " yrs exp");
        sub.getStyleClass().add("text-secondary");
        info.getChildren().addAll(name, sub);

        getChildren().addAll(avatar, info, MissionStatusIndicator.of(a.getStatus()));
    }
}
