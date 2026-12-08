package com.orbit.ui.component;

import javafx.animation.FadeTransition;
import javafx.animation.Timeline;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/** Subtle pulsing loading skeleton displayed while async NASA or PostgreSQL data loads. */
public class LoadingSkeleton extends VBox {

    public LoadingSkeleton(int lines) {
        setSpacing(8);
        for (int i = 0; i < lines; i++) {
            Region bar = new Region();
            bar.getStyleClass().add("skeleton-bar");
            bar.setPrefHeight(i == 0 ? 18 : 12);
            bar.setMaxWidth(i == lines - 1 ? 180 : Double.MAX_VALUE);
            FadeTransition pulse = new FadeTransition(Duration.millis(850), bar);
            pulse.setFromValue(0.35);
            pulse.setToValue(0.85);
            pulse.setAutoReverse(true);
            pulse.setCycleCount(Timeline.INDEFINITE);
            pulse.setDelay(Duration.millis(i * 120L));
            pulse.play();
            getChildren().add(bar);
        }
    }
}
