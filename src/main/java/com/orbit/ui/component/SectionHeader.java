package com.orbit.ui.component;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Editorial section header with mono kicker, thin heading and optional trailing controls. */
public class SectionHeader extends HBox {

    public SectionHeader(String kicker, String title, Node... actions) {
        setAlignment(Pos.BOTTOM_LEFT);
        setSpacing(12);
        VBox left = new VBox(2);
        if (kicker != null && !kicker.isBlank()) {
            Label k = new Label(kicker.toUpperCase());
            k.getStyleClass().add("kicker");
            left.getChildren().add(k);
        }
        Label t = new Label(title);
        t.getStyleClass().add("editorial-h1");
        left.getChildren().add(t);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        getChildren().addAll(left, spacer);
        if (actions != null && actions.length > 0) {
            HBox right = new HBox(8, actions);
            right.setAlignment(Pos.CENTER_RIGHT);
            getChildren().add(right);
        }
    }
}
