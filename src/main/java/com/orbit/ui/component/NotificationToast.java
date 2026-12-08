package com.orbit.ui.component;

import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

/** Non-blocking toast notification anchored to the bottom-right of the shell StackPane. */
public final class NotificationToast {

    public enum Kind { INFO, SUCCESS, ERROR }

    private NotificationToast() {}

    public static void show(StackPane host, String message, Kind kind) {
        if (host == null) return;
        HBox box = new HBox(10);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setMaxSize(420, HBox.USE_PREF_SIZE);
        box.getStyleClass().add("toast");
        if (kind == Kind.ERROR) box.getStyleClass().add("toast-error");
        if (kind == Kind.SUCCESS) box.getStyleClass().add("toast-success");

        Label dot = new Label("●");
        dot.setStyle("-fx-font-size: 9px; -fx-text-fill: " + switch (kind) {
            case SUCCESS -> "#79C991";
            case ERROR -> "#D87979";
            default -> "#C6A675";
        } + ";");

        Label lbl = new Label(message);
        lbl.setWrapText(true);
        lbl.getStyleClass().add("text-primary");
        box.getChildren().addAll(dot, lbl);

        StackPane.setAlignment(box, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(box, new Insets(0, 24, 24, 0));
        host.getChildren().add(box);

        FadeTransition in = new FadeTransition(Duration.millis(180), box);
        in.setFromValue(0); in.setToValue(1);
        PauseTransition hold = new PauseTransition(Duration.seconds(kind == Kind.ERROR ? 4.5 : 3.0));
        FadeTransition out = new FadeTransition(Duration.millis(260), box);
        out.setFromValue(1); out.setToValue(0);
        out.setOnFinished(e -> host.getChildren().remove(box));
        new SequentialTransition(in, hold, out).play();
    }
}
