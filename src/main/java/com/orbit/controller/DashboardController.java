package com.orbit.controller;

import com.orbit.model.Mission;
import com.orbit.model.MissionLog;
import com.orbit.model.MissionStatus;
import com.orbit.service.DashboardService;
import com.orbit.session.UserSession;
import com.orbit.ui.component.MissionHero;
import com.orbit.ui.component.MissionListItem;
import com.orbit.ui.component.MissionStatusIndicator;
import com.orbit.ui.component.TelemetryPanel;
import com.orbit.util.AlertUtil;
import com.orbit.util.AsyncRunner;
import com.orbit.util.DateUtil;
import com.orbit.util.ImageCatalog;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.PieChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.image.ImageView;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Editorial cinematic dashboard:
 *   Top row    : Left Info Panel | Central MissionHero + Live KPI strip | Right Info Panel
 *   Bottom row : Image of the Day | Explore + Status Chart | Live Telemetry + Recent Activity
 */
public class DashboardController {

    private final AppContext ctx;
    private final ScrollPane root = new ScrollPane();
    private final VBox page = new VBox(0);

    // Left panel widgets
    private final Label liveCode = new Label("—");
    private final Label liveName = new Label("Loading…");
    private final Label liveDest = new Label("");
    private final Label liveDesc = new Label("");
    private final HBox liveBadgeHost = new HBox();
    private final Button liveViewBtn = new Button("VIEW MISSION");
    private final Button bookmarkBtn = new Button("☆ BOOKMARK");

    private final Label nextLaunchTitle = new Label("—");
    private final Label nextLaunchDate = new Label("—");
    private final Label nextLaunchCountdown = new Label("—");
    private final ImageView craftPreview = ImageCatalog.coverView(ImageCatalog.load("orion.jpg"), 226, 98);
    private final Label craftNameLbl = new Label("—");

    // Center widgets
    private final MissionHero hero = new MissionHero();
    private final Label kpiTotal = new Label("0");
    private final Label kpiActive = new Label("0");
    private final Label kpiCompleted = new Label("0");
    private final Label kpiCrew = new Label("0");
    private final Label kpiFleet = new Label("0");
    private final Label kpiAlerts = new Label("0");

    // Right panel widgets
    private final VBox activeMissionsBox = new VBox(2);

    // Bottom widgets
    private final VBox exploreListBox = new VBox(0);
    private final PieChart statusPie = new PieChart();
    private final TelemetryPanel telemetryPanel = new TelemetryPanel();
    private final VBox recentLogsBox = new VBox(6);

    private Mission featuredMission;
    private Mission nextLaunchMission;
    private final Set<Long> bookmarkedIds = new HashSet<>();
    private Timeline countdownTimer;

    public DashboardController(AppContext ctx) {
        this.ctx = ctx;
        buildLayout();
        startCountdownTimer();
        refresh();
    }

    public Node getView() {
        return root;
    }

    public void dispose() {
        telemetryPanel.stop();
        if (countdownTimer != null) countdownTimer.stop();
    }

    private void buildLayout() {
        root.setFitToWidth(true);
        root.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        root.setContent(page);
        page.getStyleClass().add("orbit-shell");

        // ---- TOP 3-COLUMN COMPOSITION ------------------------------------
        HBox topBand = new HBox(0);
        VBox leftPanel = buildLeftPanel();
        VBox centerPanel = buildCenterPanel();
        VBox rightPanel = buildRightPanel();

        HBox.setHgrow(centerPanel, Priority.ALWAYS);
        centerPanel.setMinWidth(0);
        centerPanel.setPrefWidth(480);
        topBand.getChildren().addAll(leftPanel, centerPanel, rightPanel);
        topBand.prefWidthProperty().bind(root.widthProperty().subtract(16));
        topBand.maxWidthProperty().bind(root.widthProperty().subtract(16));

        // Responsive sidebar widths when window narrows
        root.widthProperty().addListener((o, a, w) -> {
            double width = w.doubleValue();
            double sideW = width < 1180 ? 225 : 255;
            leftPanel.setPrefWidth(sideW);
            leftPanel.setMinWidth(sideW);
            leftPanel.setMaxWidth(sideW);
            rightPanel.setPrefWidth(sideW + 20);
            rightPanel.setMinWidth(sideW + 20);
            rightPanel.setMaxWidth(sideW + 20);
        });

        // ---- BOTTOM 3 EDITORIAL COLUMNS ----------------------------------
        GridPane bottomGrid = new GridPane();
        bottomGrid.prefWidthProperty().bind(root.widthProperty().subtract(16));
        bottomGrid.maxWidthProperty().bind(root.widthProperty().subtract(16));
        for (int i = 0; i < 3; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(33.333);
            cc.setHgrow(Priority.ALWAYS);
            bottomGrid.getColumnConstraints().add(cc);
        }
        bottomGrid.add(buildImageOfTheDayCol(), 0, 0);
        bottomGrid.add(buildExploreAndChartCol(), 1, 0);
        bottomGrid.add(buildTelemetryAndLogsCol(), 2, 0);

        page.getChildren().addAll(topBand, bottomGrid);
    }

    private VBox buildLeftPanel() {
        VBox panel = new VBox(14);
        panel.setPrefWidth(265);
        panel.setMinWidth(235);
        panel.setPadding(new Insets(18, 18, 18, 20));
        panel.getStyleClass().add("orbit-panel");

        // LIVE NOW
        HBox liveHead = new HBox(8);
        liveHead.setAlignment(Pos.CENTER_LEFT);
        Label dot = new Label("●");
        dot.setStyle("-fx-text-fill: #79C991; -fx-font-size: 9px;");
        Label kicker = new Label("LIVE NOW");
        kicker.getStyleClass().add("kicker");
        liveHead.getChildren().addAll(dot, kicker);

        liveCode.getStyleClass().add("mono-gold");
        liveCode.setStyle("-fx-font-size: 12px;");
        liveName.getStyleClass().add("editorial-h2");
        liveName.setWrapText(true);
        liveDest.getStyleClass().add("mono-sm");
        liveDesc.getStyleClass().add("text-secondary");
        liveDesc.setWrapText(true);
        liveDesc.setStyle("-fx-font-size: 12px;");

        liveViewBtn.getStyleClass().add("btn-primary");
        liveViewBtn.setStyle("-fx-font-size: 11px; -fx-padding: 6 10 6 10;");
        liveViewBtn.setOnAction(e -> {
            if (featuredMission != null) ctx.openMission(featuredMission);
        });
        bookmarkBtn.getStyleClass().add("btn-outline");
        bookmarkBtn.setStyle("-fx-font-size: 11px; -fx-padding: 6 9 6 9;");
        bookmarkBtn.setOnAction(e -> toggleBookmark());
        HBox liveBtns = new HBox(8, liveViewBtn, bookmarkBtn);

        // NEXT LAUNCH
        Label nextKicker = new Label("NEXT LAUNCH");
        nextKicker.getStyleClass().add("kicker-muted");
        nextLaunchTitle.getStyleClass().add("text-primary");
        nextLaunchTitle.setStyle("-fx-font-size: 13.5px; -fx-font-weight: 500;");
        nextLaunchTitle.setWrapText(true);
        nextLaunchDate.getStyleClass().add("mono-sm");
        nextLaunchCountdown.getStyleClass().add("mono-cyan");
        nextLaunchCountdown.setStyle("-fx-font-size: 13px;");
        VBox nextBox = new VBox(4, nextKicker, nextLaunchTitle, nextLaunchDate, nextLaunchCountdown);
        nextBox.setStyle("-fx-cursor: hand;");
        nextBox.setOnMouseClicked(e -> {
            if (nextLaunchMission != null) ctx.openMission(nextLaunchMission);
        });

        // MISSION STATUS (spacecraft + simulated telemetry)
        HBox statusHead = new HBox(8);
        statusHead.setAlignment(Pos.CENTER_LEFT);
        Label stKicker = new Label("MISSION STATUS");
        stKicker.getStyleClass().add("kicker-muted");
        Label simTag = new Label("SIM");
        simTag.getStyleClass().addAll("badge", "badge-muted");
        statusHead.getChildren().addAll(stKicker, simTag);

        craftNameLbl.getStyleClass().add("mono-sm");

        GridPane stats = new GridPane();
        stats.setHgap(12);
        stats.setVgap(6);
        addMiniStat(stats, 0, 0, "DISTANCE", "142.8M km");
        addMiniStat(stats, 1, 0, "VELOCITY", "24.1 km/s");
        addMiniStat(stats, 0, 1, "SIGNAL", "94.2%");
        addMiniStat(stats, 1, 1, "CONDITION", "NOMINAL");

        panel.getChildren().addAll(
                liveHead, liveBadgeHost, liveCode, liveName, liveDest, liveDesc, liveBtns,
                new Separator(),
                nextBox,
                new Separator(),
                statusHead, craftPreview, craftNameLbl, stats
        );
        return panel;
    }

    private VBox buildCenterPanel() {
        VBox center = new VBox(0);
        hero.setOnOpenMission(ctx::openMission);
        VBox.setVgrow(hero, Priority.ALWAYS);

        // Live PostgreSQL KPI strip + quick actions
        HBox kpiBar = new HBox(0);
        kpiBar.setStyle("-fx-background-color: #0D0D0D; -fx-border-color: #292929 transparent transparent transparent; -fx-border-width: 1 0 0 0;");
        kpiBar.getChildren().addAll(
                kpiCell("MISSIONS", kpiTotal, "missions"),
                kpiCell("ACTIVE", kpiActive, "missions"),
                kpiCell("COMPLETED", kpiCompleted, "reports"),
                kpiCell("AVAIL. CREW", kpiCrew, "astronauts"),
                kpiCell("OP. FLEET", kpiFleet, "fleet"),
                kpiCell("CRITICAL", kpiAlerts, "live")
        );

        HBox quickBar = new HBox(8);
        quickBar.setAlignment(Pos.CENTER_LEFT);
        quickBar.setPadding(new Insets(10, 18, 10, 18));
        quickBar.setStyle("-fx-background-color: #0A0A0A; -fx-border-color: #1E1E1E transparent transparent transparent; -fx-border-width: 1 0 0 0;");
        Label qaLabel = new Label("QUICK ACTIONS");
        qaLabel.getStyleClass().add("kpi-label");
        Button btnMissions = quickBtn("Mission Control", "missions");
        Button btnCrew = quickBtn("Crew Assignment", "crew");
        Button btnLogs = quickBtn("Operational Logs", "live");
        Button btnRefresh = new Button("↻ Refresh");
        btnRefresh.getStyleClass().add("btn-ghost");
        btnRefresh.setOnAction(e -> refresh());
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        quickBar.getChildren().addAll(qaLabel, btnMissions, btnCrew, btnLogs, sp, btnRefresh);

        center.getChildren().addAll(hero, kpiBar, quickBar);
        return center;
    }

    private VBox kpiCell(String label, Label value, String targetRoute) {
        VBox cell = new VBox(2);
        cell.setPadding(new Insets(11, 14, 11, 14));
        cell.setStyle("-fx-border-color: transparent #1E1E1E transparent transparent; -fx-border-width: 0 1 0 0; -fx-cursor: hand;");
        HBox.setHgrow(cell, Priority.ALWAYS);
        Label l = new Label(label);
        l.getStyleClass().add("kpi-label");
        value.getStyleClass().add("kpi-value");
        cell.getChildren().addAll(l, value);
        cell.setOnMouseClicked(e -> ctx.navigate(targetRoute));
        return cell;
    }

    private Button quickBtn(String text, String route) {
        Button b = new Button(text);
        b.getStyleClass().add("btn-outline");
        b.setStyle("-fx-font-size: 11px; -fx-padding: 5 11 5 11;");
        b.setOnAction(e -> ctx.navigate(route));
        return b;
    }

    private VBox buildRightPanel() {
        VBox panel = new VBox(14);
        panel.setPrefWidth(290);
        panel.setMinWidth(250);
        panel.setPadding(new Insets(18, 20, 18, 18));
        panel.getStyleClass().add("orbit-panel-right");

        // FEATURED DOCUMENTARY
        Label docKicker = new Label("FEATURED BRIEFING");
        docKicker.getStyleClass().add("kicker");
        ImageView docImg = ImageCatalog.coverView(ImageCatalog.load("spacewalk.jpg"), 250, 125);
        Label docTitle = new Label("Beyond Low Earth Orbit");
        docTitle.getStyleClass().add("editorial-h2");
        Label docDesc = new Label("Inside deep-space EVA readiness, closed-loop habitats, and crew endurance protocols.");
        docDesc.getStyleClass().add("text-secondary");
        docDesc.setWrapText(true);
        docDesc.setStyle("-fx-font-size: 12px;");
        HBox docFoot = new HBox(10);
        docFoot.setAlignment(Pos.CENTER_LEFT);
        Label dur = new Label("42 MIN  ·  ARCHIVE");
        dur.getStyleClass().add("mono-sm");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        Button exploreDoc = new Button("EXPLORE");
        exploreDoc.getStyleClass().add("btn-outline");
        exploreDoc.setStyle("-fx-font-size: 10.5px; -fx-padding: 4 10 4 10;");
        exploreDoc.setOnAction(e -> ctx.navigate("astronauts"));
        docFoot.getChildren().addAll(dur, sp, exploreDoc);

        // ACTIVE MISSIONS
        HBox amHead = new HBox(8);
        amHead.setAlignment(Pos.CENTER_LEFT);
        Label amKicker = new Label("ACTIVE MISSIONS");
        amKicker.getStyleClass().add("kicker-muted");
        Region sp2 = new Region();
        HBox.setHgrow(sp2, Priority.ALWAYS);
        Button allBtn = new Button("ALL →");
        allBtn.getStyleClass().add("btn-ghost");
        allBtn.setStyle("-fx-font-size: 10.5px; -fx-padding: 2 6 2 6;");
        allBtn.setOnAction(e -> ctx.navigate("missions"));
        amHead.getChildren().addAll(amKicker, sp2, allBtn);

        panel.getChildren().addAll(
                docKicker, docImg, docTitle, docDesc, docFoot,
                new Separator(),
                amHead, activeMissionsBox
        );
        return panel;
    }

    private VBox buildImageOfTheDayCol() {
        VBox col = new VBox(10);
        col.setPadding(new Insets(18, 20, 20, 20));
        col.getStyleClass().add("orbit-bottom-col");

        Label kicker = new Label("IMAGE OF THE DAY");
        kicker.getStyleClass().add("kicker");
        ImageView img = ImageCatalog.coverView(ImageCatalog.load("nebula_carina.jpg"), 380, 195);
        img.fitWidthProperty().bind(col.widthProperty().subtract(40));

        Label title = new Label("Cosmic Cliffs in the Carina Nebula");
        title.getStyleClass().add("editorial-h2");
        Label date = new Label("NASA / ESA / CSA / STScI — JWST NIRCam (Public Domain)");
        date.getStyleClass().add("mono-sm");
        Label desc = new Label("Star-forming region NGC 3324 captured in near-infrared light, revealing cavernous gas cliffs roughly 7,600 light-years away.");
        desc.getStyleClass().add("text-secondary");
        desc.setWrapText(true);
        desc.setStyle("-fx-font-size: 12px;");

        Button navBtn = new Button("OPEN PLANETARY CATALOG →");
        navBtn.getStyleClass().add("btn-outline");
        navBtn.setStyle("-fx-font-size: 11px;");
        navBtn.setOnAction(e -> ctx.navigate("explore"));

        col.getChildren().addAll(kicker, img, title, date, desc, navBtn);
        return col;
    }

    private VBox buildExploreAndChartCol() {
        VBox col = new VBox(12);
        col.setPadding(new Insets(18, 20, 20, 20));
        col.getStyleClass().add("orbit-bottom-col");

        Label kicker = new Label("EXPLORE DESTINATIONS");
        kicker.getStyleClass().add("kicker");

        Label chartKicker = new Label("MISSION STATUS DISTRIBUTION");
        chartKicker.getStyleClass().add("kicker-muted");
        statusPie.setLabelsVisible(true);
        statusPie.setLegendVisible(false);
        statusPie.setPrefHeight(175);
        statusPie.setMinHeight(155);

        col.getChildren().addAll(kicker, exploreListBox, new Separator(), chartKicker, statusPie);
        return col;
    }

    private VBox buildTelemetryAndLogsCol() {
        VBox col = new VBox(0);
        col.getStyleClass().add("orbit-bottom-col-last");

        VBox logsWrap = new VBox(8);
        logsWrap.setPadding(new Insets(0, 18, 18, 18));
        HBox head = new HBox(8);
        head.setAlignment(Pos.CENTER_LEFT);
        Label k = new Label("LATEST OPERATIONAL LOGS");
        k.getStyleClass().add("kicker-muted");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        Button openLogs = new Button("ALL LOGS →");
        openLogs.getStyleClass().add("btn-ghost");
        openLogs.setStyle("-fx-font-size: 10.5px;");
        openLogs.setOnAction(e -> ctx.navigate("live"));
        head.getChildren().addAll(k, sp, openLogs);
        logsWrap.getChildren().addAll(new Separator(), head, recentLogsBox);

        col.getChildren().addAll(telemetryPanel, logsWrap);
        return col;
    }

    private void addMiniStat(GridPane g, int col, int row, String label, String val) {
        VBox box = new VBox(1);
        Label l = new Label(label);
        l.getStyleClass().add("kpi-label");
        Label v = new Label(val);
        v.getStyleClass().add("mono");
        v.setStyle("-fx-font-size: 12px;");
        box.getChildren().addAll(l, v);
        g.add(box, col, row);
    }

    private void toggleBookmark() {
        if (featuredMission == null) return;
        long id = featuredMission.getMissionId();
        if (bookmarkedIds.remove(id)) {
            bookmarkBtn.setText("☆ BOOKMARK");
            ctx.toastInfo("Removed " + featuredMission.getMissionCode() + " from bookmarks.");
        } else {
            bookmarkedIds.add(id);
            bookmarkBtn.setText("★ BOOKMARKED");
            ctx.toastSuccess("Bookmarked " + featuredMission.getMissionCode() + ".");
        }
    }

    private void startCountdownTimer() {
        countdownTimer = new Timeline(new KeyFrame(Duration.seconds(1), e -> updateCountdown()));
        countdownTimer.setCycleCount(Timeline.INDEFINITE);
        countdownTimer.play();
    }

    private void updateCountdown() {
        if (nextLaunchMission == null || nextLaunchMission.getLaunchDate() == null) {
            nextLaunchCountdown.setText("NO SCHEDULED LAUNCH");
            return;
        }
        LocalDateTime target = nextLaunchMission.getLaunchDate().atTime(8, 0);
        nextLaunchCountdown.setText(DateUtil.countdown(LocalDateTime.now(), target));
    }

    public void refresh() {
        AsyncRunner.run(() -> ctx.services().dashboard().loadSnapshot(),
                this::applySnapshot,
                err -> ctx.toastError("Failed to load dashboard: " + AlertUtil.friendlyMessage(err)));
    }

    private void applySnapshot(DashboardService.DashboardSnapshot snap) {
        // KPIs
        kpiTotal.setText(String.valueOf(snap.totalMissions()));
        kpiActive.setText(String.valueOf(snap.activeMissions()));
        kpiCompleted.setText(String.valueOf(snap.completedMissions()));
        kpiCrew.setText(snap.availableAstronauts() + "/" + snap.totalAstronauts());
        kpiFleet.setText(snap.operationalSpacecraft() + "/" + snap.totalSpacecraft());
        kpiAlerts.setText(String.valueOf(snap.criticalAlerts()));
        kpiAlerts.setStyle(snap.criticalAlerts() > 0 ? "-fx-text-fill: #D87979;" : "-fx-text-fill: #F2F0EA;");

        // Featured mission (left panel)
        featuredMission = snap.featuredMission();
        if (featuredMission != null) {
            liveBadgeHost.getChildren().setAll(MissionStatusIndicator.of(featuredMission.getMissionStatus()));
            liveCode.setText(featuredMission.getMissionCode());
            liveName.setText(featuredMission.getMissionName());
            liveDest.setText("TARGET  " + (featuredMission.getPlanetName() != null ? featuredMission.getPlanetName().toUpperCase() : "—"));
            liveDesc.setText(featuredMission.getObjectives() != null ? featuredMission.getObjectives() : "");
            bookmarkBtn.setText(bookmarkedIds.contains(featuredMission.getMissionId()) ? "★ BOOKMARKED" : "☆ BOOKMARK");
            craftNameLbl.setText(featuredMission.getSpacecraftName() != null
                    ? featuredMission.getSpacecraftName().toUpperCase() : "NO VEHICLE ASSIGNED");
            ImageCatalog.applyCover(craftPreview, ImageCatalog.forSpacecraft(featuredMission.getSpacecraftName()), 226, 98);
        }

        // Next launch
        nextLaunchMission = snap.nextLaunch();
        if (nextLaunchMission != null) {
            nextLaunchTitle.setText(nextLaunchMission.getMissionCode() + " — " + nextLaunchMission.getMissionName());
            nextLaunchDate.setText("LAUNCH  " + DateUtil.formatDate(nextLaunchMission.getLaunchDate())
                    + "  ·  " + (nextLaunchMission.getPlanetName() != null ? nextLaunchMission.getPlanetName() : ""));
            updateCountdown();
        } else {
            nextLaunchTitle.setText("No upcoming launches");
            nextLaunchDate.setText("");
            nextLaunchCountdown.setText("—");
        }

        // Hero slides & Active missions list
        hero.setMissions(snap.activeMissionList());
        activeMissionsBox.getChildren().clear();
        for (Mission m : snap.activeMissionList()) {
            activeMissionsBox.getChildren().add(new MissionListItem(m, ctx::openMission));
        }

        // Explore categories from PostgreSQL
        exploreListBox.getChildren().clear();
        Map<String, Integer> types = snap.destinationsByType();
        int planetsCount = types.entrySet().stream()
                .filter(e -> e.getKey().toLowerCase().contains("planet") && !e.getKey().toLowerCase().contains("exo"))
                .mapToInt(Map.Entry::getValue).sum();
        int moonsCount = types.getOrDefault("Moon", 0);
        int asteroidsCount = types.getOrDefault("Asteroid", 0);
        int starsCount = types.getOrDefault("Star", 0);
        int exoCount = types.getOrDefault("Exoplanet", 0);

        addExploreRow("Planets", planetsCount, "Planet");
        addExploreRow("Moons", moonsCount, "Moon");
        addExploreRow("Asteroids", asteroidsCount, "Asteroid");
        addExploreRow("Stars & Galaxies", starsCount, "Star");
        addExploreRow("Exoplanets", exoCount, "Exoplanet");

        // Status distribution PieChart
        var slices = FXCollections.<PieChart.Data>observableArrayList();
        for (var entry : snap.missionsByStatus().entrySet()) {
            if (entry.getValue() > 0) {
                slices.add(new PieChart.Data(entry.getKey().label() + " (" + entry.getValue() + ")", entry.getValue()));
            }
        }
        statusPie.setData(slices);

        // Latest operational logs
        recentLogsBox.getChildren().clear();
        List<MissionLog> logs = snap.recentLogs();
        int shown = Math.min(logs.size(), 4);
        for (int i = 0; i < shown; i++) {
            MissionLog l = logs.get(i);
            HBox row = new HBox(8);
            row.setAlignment(Pos.CENTER_LEFT);
            MissionStatusIndicator sev = MissionStatusIndicator.of(l.getSeverity());
            VBox txt = new VBox(1);
            HBox.setHgrow(txt, Priority.ALWAYS);
            Label t = new Label(l.getMissionCode() + " — " + l.getTitle());
            t.getStyleClass().add("text-primary");
            t.setStyle("-fx-font-size: 12px;");
            Label ts = new Label(DateUtil.formatDateTime(l.getLogDate()));
            ts.getStyleClass().add("mono-sm");
            txt.getChildren().addAll(t, ts);
            row.getChildren().addAll(sev, txt);
            recentLogsBox.getChildren().add(row);
        }

        ctx.refreshAlertBadge();
    }

    private void addExploreRow(String label, int count, String filterType) {
        HBox row = new HBox(10);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("explore-row");
        Label name = new Label(label);
        name.getStyleClass().add("text-primary");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        Label cnt = new Label(String.valueOf(count));
        cnt.getStyleClass().add("mono-gold");
        Label arrow = new Label("→");
        arrow.getStyleClass().add("text-muted");
        row.getChildren().addAll(name, sp, cnt, arrow);
        row.setOnMouseClicked(e -> ctx.openExploreCategory(filterType));
        exploreListBox.getChildren().add(row);
    }
}
