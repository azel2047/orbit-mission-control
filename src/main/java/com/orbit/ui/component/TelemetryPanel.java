package com.orbit.ui.component;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.Random;

/**
 * Technical telemetry readout and rolling JavaFX LineChart.
 * Explicitly labeled as simulated telemetry (not live spacecraft downlink).
 */
public class TelemetryPanel extends VBox {

    private final Label signalVal = new Label("-112.4 dBm");
    private final Label rateVal = new Label("14.2 Mbps");
    private final Label tempVal = new Label("21.4 °C");
    private final Label commVal = new Label("NOMINAL");

    private final XYChart.Series<Number, Number> signalSeries = new XYChart.Series<>();
    private final NumberAxis xAxis = new NumberAxis(0, 20, 5);
    private final NumberAxis yAxis = new NumberAxis(75, 100, 5);
    private final Random rng = new Random(42);
    private Timeline timeline;
    private int tick = 0;
    private double signalQuality = 91.0;

    public TelemetryPanel() {
        setSpacing(10);
        setPadding(new Insets(16, 18, 16, 18));

        HBox header = new HBox(8);
        header.setAlignment(Pos.CENTER_LEFT);
        Label k = new Label("LIVE TELEMETRY");
        k.getStyleClass().add("kicker-cyan");
        Label sim = new Label("SIMULATED");
        sim.getStyleClass().addAll("badge", "badge-muted");
        header.getChildren().addAll(k, sim);

        GridPane grid = new GridPane();
        grid.setHgap(18);
        grid.setVgap(8);
        addMetric(grid, 0, 0, "SIGNAL", signalVal);
        addMetric(grid, 1, 0, "DATA RATE", rateVal);
        addMetric(grid, 0, 1, "CORE TEMP", tempVal);
        addMetric(grid, 1, 1, "COMMS", commVal);
        commVal.setStyle("-fx-text-fill: #79C991;");

        xAxis.setTickLabelsVisible(false);
        xAxis.setAutoRanging(false);
        yAxis.setAutoRanging(false);
        yAxis.setMinorTickVisible(false);

        LineChart<Number, Number> chart = new LineChart<>(xAxis, yAxis);
        chart.setLegendVisible(false);
        chart.setCreateSymbols(false);
        chart.setAnimated(false);
        chart.setPrefHeight(125);
        chart.setMinHeight(110);
        chart.getData().add(signalSeries);
        VBox.setVgrow(chart, Priority.ALWAYS);

        for (int i = 0; i <= 20; i++) pushPoint();

        Label note = new Label("Simulated Deep Space Network telemetry stream");
        note.getStyleClass().add("text-muted");
        note.setStyle("-fx-font-size: 10.5px;");

        getChildren().addAll(header, grid, chart, note);
        start();
    }

    private void addMetric(GridPane g, int col, int row, String label, Label value) {
        VBox cell = new VBox(1);
        Label l = new Label(label);
        l.getStyleClass().add("kpi-label");
        value.getStyleClass().add("mono");
        value.setStyle("-fx-font-size: 12.5px;");
        cell.getChildren().addAll(l, value);
        g.add(cell, col, row);
    }

    private void pushPoint() {
        signalQuality = Math.max(82.0, Math.min(98.0, signalQuality + (rng.nextDouble() - 0.5) * 2.8));
        signalSeries.getData().add(new XYChart.Data<>(tick, signalQuality));
        if (signalSeries.getData().size() > 21) {
            signalSeries.getData().remove(0);
            xAxis.setLowerBound(tick - 20);
            xAxis.setUpperBound(tick);
        }
        tick++;
        double dbm = -130.0 + (signalQuality / 100.0) * 22.0;
        double rate = 8.0 + (signalQuality - 80.0) * 0.48;
        double temp = 20.6 + (rng.nextDouble() - 0.5) * 1.4;
        signalVal.setText(String.format("%.1f dBm", dbm));
        rateVal.setText(String.format("%.1f Mbps", rate));
        tempVal.setText(String.format("%.1f °C", temp));
    }

    public void start() {
        if (timeline != null) return;
        timeline = new Timeline(new KeyFrame(Duration.seconds(2.5), e -> pushPoint()));
        timeline.setCycleCount(Timeline.INDEFINITE);
        timeline.play();
    }

    public void stop() {
        if (timeline != null) {
            timeline.stop();
            timeline = null;
        }
    }
}
