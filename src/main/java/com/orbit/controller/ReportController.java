package com.orbit.controller;

import com.orbit.service.ReportService;
import com.orbit.ui.component.SectionHeader;
import com.orbit.util.AlertUtil;
import com.orbit.util.AsyncRunner;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Path;

/** Reports & Analytics screen with JavaFX charts and PostgreSQL-backed CSV exports. */
public class ReportController {

    private final AppContext ctx;
    private final ScrollPane root = new ScrollPane();
    private final VBox page = new VBox(18);

    private final Label kpiTotal = new Label("0");
    private final Label kpiRate = new Label("0%");
    private final Label kpiLogs = new Label("0");

    private final PieChart statusChart = new PieChart();
    private final BarChart<String, Number> craftChart;
    private final BarChart<String, Number> astroChart;

    public ReportController(AppContext ctx) {
        this.ctx = ctx;

        CategoryAxis cx = new CategoryAxis();
        NumberAxis cy = new NumberAxis();
        cy.setMinorTickVisible(false);
        this.craftChart = new BarChart<>(cx, cy);
        craftChart.setLegendVisible(false);
        craftChart.setAnimated(false);

        CategoryAxis ax = new CategoryAxis();
        NumberAxis ay = new NumberAxis();
        ay.setMinorTickVisible(false);
        this.astroChart = new BarChart<>(ax, ay);
        astroChart.setLegendVisible(false);
        astroChart.setAnimated(false);

        buildUi();
        load();
    }

    public Node getView() { return root; }

    private void buildUi() {
        root.setFitToWidth(true);
        root.setContent(page);
        page.setPadding(new Insets(22, 24, 24, 24));
        page.getStyleClass().add("orbit-shell");

        Button expMissions = new Button("Export Missions CSV");
        expMissions.getStyleClass().add("btn-primary");
        expMissions.setOnAction(e -> exportCsv("orbit-missions.csv", p -> ctx.services().reports().exportMissionsCsv(p)));

        Button expLogs = new Button("Export Logs CSV");
        expLogs.getStyleClass().add("btn-outline");
        expLogs.setOnAction(e -> exportCsv("orbit-mission-logs.csv", p -> ctx.services().reports().exportLogsCsv(p)));

        Button expAstro = new Button("Export Astronauts CSV");
        expAstro.getStyleClass().add("btn-outline");
        expAstro.setOnAction(e -> exportCsv("orbit-astronauts.csv", p -> ctx.services().reports().exportAstronautsCsv(p)));

        Button refreshBtn = new Button("↻ Refresh");
        refreshBtn.getStyleClass().add("btn-ghost");
        refreshBtn.setOnAction(e -> load());

        SectionHeader header = new SectionHeader("ANALYTICS & EXPORTS", "Mission Reports",
                refreshBtn, expAstro, expLogs, expMissions);

        // Summary KPI strip
        HBox kpis = new HBox(16);
        kpis.getChildren().addAll(
                statBox("TOTAL MISSIONS", kpiTotal),
                statBox("COMPLETION RATE (FINISHED)", kpiRate),
                statBox("OPERATIONAL LOGS", kpiLogs)
        );

        // Charts grid
        GridPane charts = new GridPane();
        charts.setHgap(16);
        charts.setVgap(16);
        ColumnConstraints c1 = new ColumnConstraints(); c1.setPercentWidth(42); c1.setHgrow(Priority.ALWAYS);
        ColumnConstraints c2 = new ColumnConstraints(); c2.setPercentWidth(58); c2.setHgrow(Priority.ALWAYS);
        charts.getColumnConstraints().addAll(c1, c2);

        statusChart.setLegendVisible(false);
        statusChart.setPrefHeight(270);
        craftChart.setPrefHeight(270);
        astroChart.setPrefHeight(280);

        charts.add(chartCard("MISSION STATUS BREAKDOWN", statusChart), 0, 0);
        charts.add(chartCard("SPACECRAFT UTILIZATION (MISSIONS)", craftChart), 1, 0);

        VBox astroCard = chartCard("ASTRONAUT PARTICIPATION (ASSIGNMENTS)", astroChart);

        page.getChildren().addAll(header, kpis, charts, astroCard);
    }

    private VBox statBox(String label, Label value) {
        VBox box = new VBox(4);
        box.setPadding(new Insets(14, 18, 14, 18));
        box.getStyleClass().add("orbit-surface");
        HBox.setHgrow(box, Priority.ALWAYS);
        Label l = new Label(label); l.getStyleClass().add("kpi-label");
        value.getStyleClass().add("kpi-value");
        box.getChildren().addAll(l, value);
        return box;
    }

    private VBox chartCard(String title, Node chart) {
        VBox box = new VBox(10);
        box.setPadding(new Insets(16));
        box.getStyleClass().add("orbit-surface");
        Label k = new Label(title);
        k.getStyleClass().add("kicker");
        box.getChildren().addAll(k, chart);
        return box;
    }

    public void load() {
        AsyncRunner.run(() -> ctx.services().reports().buildSummary(),
                this::render,
                err -> ctx.toastError(AlertUtil.friendlyMessage(err)));
    }

    private void render(ReportService.ReportSummary sum) {
        kpiTotal.setText(String.valueOf(sum.totalMissions()));
        kpiRate.setText(String.format("%.1f%%", sum.completionRatePercent()));
        kpiLogs.setText(String.valueOf(sum.logs().size()));

        var pieData = FXCollections.<PieChart.Data>observableArrayList();
        sum.statusBreakdown().forEach((st, count) -> {
            if (count > 0) pieData.add(new PieChart.Data(st.label() + " (" + count + ")", count));
        });
        statusChart.setData(pieData);

        XYChart.Series<String, Number> craftSeries = new XYChart.Series<>();
        sum.spacecraftUsage().forEach((name, count) -> craftSeries.getData().add(new XYChart.Data<>(name, count)));
        craftChart.getData().setAll(craftSeries);

        XYChart.Series<String, Number> astroSeries = new XYChart.Series<>();
        sum.astronautParticipation().forEach((name, count) -> {
            if (count > 0) astroSeries.getData().add(new XYChart.Data<>(name, count));
        });
        astroChart.getData().setAll(astroSeries);
    }

    @FunctionalInterface
    private interface Exporter {
        void export(Path target) throws Exception;
    }

    private void exportCsv(String defaultName, Exporter exporter) {
        FileChooser fc = new FileChooser();
        fc.setTitle("Export CSV Report");
        fc.setInitialFileName(defaultName);
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
        File file = fc.showSaveDialog(ctx.stage());
        if (file == null) return;
        AsyncRunner.run(() -> { exporter.export(file.toPath()); return file.getName(); },
                name -> ctx.toastSuccess("Exported " + name + "."),
                err -> ctx.toastError("Export failed: " + AlertUtil.friendlyMessage(err)));
    }
}
