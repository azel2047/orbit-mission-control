package com.orbit.controller;

import com.orbit.model.Mission;
import com.orbit.model.MissionLog;
import com.orbit.model.external.NasaApodEntry;
import com.orbit.model.external.NasaAsteroid;
import com.orbit.model.external.NasaPlanetaryPosition;
import com.orbit.service.DashboardService;
import com.orbit.ui.component.MissionHero;
import com.orbit.ui.component.MissionListItem;
import com.orbit.ui.component.MissionStatusIndicator;
import com.orbit.ui.component.TelemetryPanel;
import com.orbit.util.AlertUtil;
import com.orbit.util.AsyncRunner;
import com.orbit.util.DateUtil;
import com.orbit.util.FormatUtil;
import com.orbit.util.ImageCatalog;
import javafx.animation.FadeTransition;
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
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Redesigned editorial aerospace dashboard combining:
 *  - PostgreSQL mission operations (KPIs, featured mission, next launch countdown, active missions, logs)
 *  - Real NASA & JPL data (APOD, JPL Horizons planetary distances, NeoWs closest approaches)
 *  - Clearly labeled SIMULATED spacecraft telemetry
 */
public class DashboardController {

    private final AppContext ctx;
    private final ScrollPane root = new ScrollPane();
    private final VBox page = new VBox(0);

    // Left panel
    private final Label liveCode = new Label("—");
    private final Label liveName = new Label("Loading…");
    private final Label liveDest = new Label("");
    private final Label liveDesc = new Label("");
    private final HBox liveBadgeHost = new HBox();
    private final Button liveViewBtn = new Button("VIEW MISSION");
    private final Button bookmarkBtn = new Button("☆ SAVE");

    private final Label nextLaunchTitle = new Label("—");
    private final Label nextLaunchDate = new Label("—");
    private final Label nextLaunchCountdown = new Label("—");
    private final ImageView craftPreview = ImageCatalog.coverView(ImageCatalog.load("orion.jpg"), 226, 94);
    private final Label craftNameLbl = new Label("—");

    // Center
    private final MissionHero hero = new MissionHero();
    private final Label kpiTotal = new Label("0");
    private final Label kpiActive = new Label("0");
    private final Label kpiCompleted = new Label("0");
    private final Label kpiCrew = new Label("0");
    private final Label kpiFleet = new Label("0");
    private final Label kpiAlerts = new Label("0");

    // Right panel
    private final VBox activeMissionsBox = new VBox(2);

    // Bottom: Real NASA APOD
    private final ImageView apodImgView = ImageCatalog.coverView(ImageCatalog.load("nebula_carina.jpg"), 380, 195);
    private final Label apodTitleLbl = new Label("Cosmic Cliffs in the Carina Nebula");
    private final Label apodMetaLbl = new Label("NASA / STScI — Bundled Archive (Syncing live APOD…)");
    private final Label apodDescLbl = new Label("Star-forming region NGC 3324 captured in near-infrared light.");

    // Bottom: Explore + Horizons live distances + Status chart
    private final VBox exploreListBox = new VBox(0);
    private final VBox horizonsMiniBox = new VBox(4);
    private final PieChart statusPie = new PieChart();

    // Bottom: Real NeoWs + Simulated Telemetry + Mission Activity
    private final VBox neoMiniBox = new VBox(6);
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

    public Node getView() { return root; }

    public void dispose() {
        telemetryPanel.stop();
        if (countdownTimer != null) countdownTimer.stop();
    }

    private void buildLayout() {
        root.setFitToWidth(true);
        root.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        root.setContent(page);
        page.getStyleClass().add("orbit-shell");

        // ---- TOP 3-COLUMN EDITORIAL COMPOSITION --------------------------
        HBox topBand = new HBox(0);
        VBox leftPanel = buildLeftPanel();
        VBox centerPanel = buildCenterPanel();
        VBox rightPanel = buildRightPanel();

        HBox.setHgrow(centerPanel, Priority.ALWAYS);
        centerPanel.setMinWidth(0);
        centerPanel.setPrefWidth(520);
        topBand.getChildren().addAll(leftPanel, centerPanel, rightPanel);
        topBand.prefWidthProperty().bind(root.widthProperty().subtract(10));
        topBand.maxWidthProperty().bind(root.widthProperty().subtract(10));

        // Responsive adaptation for 1280x800, 1440x900, 1600x1000+
        root.widthProperty().addListener((o, a, w) -> {
            double width = w.doubleValue();
            double leftW = width < 1200 ? 228 : (width > 1520 ? 290 : 258);
            double rightW = width < 1200 ? 248 : (width > 1520 ? 320 : 282);
            leftPanel.setMinWidth(leftW); leftPanel.setPrefWidth(leftW); leftPanel.setMaxWidth(leftW);
            rightPanel.setMinWidth(rightW); rightPanel.setPrefWidth(rightW); rightPanel.setMaxWidth(rightW);
        });

        // ---- BOTTOM 3 EDITORIAL COLUMNS ----------------------------------
        GridPane bottomGrid = new GridPane();
        bottomGrid.prefWidthProperty().bind(root.widthProperty().subtract(10));
        bottomGrid.maxWidthProperty().bind(root.widthProperty().subtract(10));
        for (int i = 0; i < 3; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(33.333);
            cc.setHgrow(Priority.ALWAYS);
            bottomGrid.getColumnConstraints().add(cc);
        }
        bottomGrid.add(buildApodColumn(), 0, 0);
        bottomGrid.add(buildExploreAndHorizonsColumn(), 1, 0);
        bottomGrid.add(buildLiveDataAndTelemetryColumn(), 2, 0);

        page.getChildren().addAll(topBand, bottomGrid);
    }

    private VBox buildLeftPanel() {
        VBox panel = new VBox(14);
        panel.setPrefWidth(258);
        panel.setMinWidth(230);
        panel.setPadding(new Insets(22, 20, 22, 24));
        panel.getStyleClass().add("orbit-panel");

        // LIVE NOW with subtle pulsing dot
        HBox liveHead = new HBox(8);
        liveHead.setAlignment(Pos.CENTER_LEFT);
        Label dot = new Label("●");
        dot.setStyle("-fx-text-fill: #79C991; -fx-font-size: 9px;");
        FadeTransition pulse = new FadeTransition(Duration.millis(1200), dot);
        pulse.setFromValue(1.0); pulse.setToValue(0.3);
        pulse.setAutoReverse(true); pulse.setCycleCount(Timeline.INDEFINITE);
        pulse.play();

        Label kicker = new Label("LIVE NOW");
        kicker.getStyleClass().add("kicker");
        liveHead.getChildren().addAll(dot, kicker);

        liveCode.getStyleClass().add("mono-gold");
        liveCode.setStyle("-fx-font-size: 11.5px;");
        liveName.getStyleClass().add("editorial-h2");
        liveName.setWrapText(true);
        liveDest.getStyleClass().add("mono-sm");
        liveDesc.getStyleClass().add("text-secondary");
        liveDesc.setWrapText(true);
        liveDesc.setStyle("-fx-font-size: 12.5px;");

        liveViewBtn.getStyleClass().add("btn-primary");
        liveViewBtn.setStyle("-fx-font-size: 11px; -fx-padding: 6 11 6 11;");
        liveViewBtn.setOnAction(e -> { if (featuredMission != null) ctx.openMission(featuredMission); });
        bookmarkBtn.getStyleClass().add("btn-outline");
        bookmarkBtn.setStyle("-fx-font-size: 11px; -fx-padding: 6 10 6 10;");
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
        nextLaunchCountdown.setStyle("-fx-font-size: 13.5px;");
        VBox nextBox = new VBox(4, nextKicker, nextLaunchTitle, nextLaunchDate, nextLaunchCountdown);
        nextBox.setStyle("-fx-cursor: hand;");
        nextBox.setOnMouseClicked(e -> { if (nextLaunchMission != null) ctx.openMission(nextLaunchMission); });

        // SPACECRAFT STATUS (explicitly labeled SIMULATED)
        HBox statusHead = new HBox(8);
        statusHead.setAlignment(Pos.CENTER_LEFT);
        Label stKicker = new Label("SPACECRAFT STATUS");
        stKicker.getStyleClass().add("kicker-muted");
        Label simTag = new Label("SIMULATED");
        simTag.getStyleClass().addAll("badge", "badge-muted");
        statusHead.getChildren().addAll(stKicker, simTag);

        craftNameLbl.getStyleClass().add("mono-sm");

        GridPane stats = new GridPane();
        stats.setHgap(16); stats.setVgap(8);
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

        // Airy, borderless KPI strip calculated from PostgreSQL
        HBox kpiBar = new HBox(0);
        kpiBar.setStyle("-fx-background-color: #0B0B0B; -fx-border-color: #1C1C1C transparent transparent transparent; -fx-border-width: 1 0 0 0;");
        kpiBar.getChildren().addAll(
                kpiCell("MISSIONS", kpiTotal, "missions"),
                kpiCell("ACTIVE", kpiActive, "missions"),
                kpiCell("COMPLETED", kpiCompleted, "reports"),
                kpiCell("AVAIL. CREW", kpiCrew, "astronauts"),
                kpiCell("OP. FLEET", kpiFleet, "fleet"),
                kpiCell("CRITICAL", kpiAlerts, "logs")
        );

        HBox quickBar = new HBox(10);
        quickBar.setAlignment(Pos.CENTER_LEFT);
        quickBar.setPadding(new Insets(10, 20, 12, 20));
        quickBar.setStyle("-fx-background-color: #090909;");
        Label qaLabel = new Label("OPERATIONS");
        qaLabel.getStyleClass().add("kpi-label");
        Button btnMissions = quickBtn("Mission Control", "missions");
        Button btnCrew = quickBtn("Crew Assignment", "crew");
        Button btnLiveData = quickBtn("NASA Live Data", "live");
        Button btnRefresh = new Button("↻ Refresh");
        btnRefresh.getStyleClass().add("btn-ghost");
        btnRefresh.setOnAction(e -> refresh());
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        quickBar.getChildren().addAll(qaLabel, btnMissions, btnCrew, btnLiveData, sp, btnRefresh);

        center.getChildren().addAll(hero, kpiBar, quickBar);
        return center;
    }

    private VBox kpiCell(String label, Label value, String targetRoute) {
        VBox cell = new VBox(2);
        cell.getStyleClass().add("kpi-cell");
        HBox.setHgrow(cell, Priority.ALWAYS);
        Label l = new Label(label); l.getStyleClass().add("kpi-label");
        value.getStyleClass().add("kpi-value");
        cell.getChildren().addAll(l, value);
        cell.setOnMouseClicked(e -> ctx.navigate(targetRoute));
        return cell;
    }

    private Button quickBtn(String text, String route) {
        Button b = new Button(text);
        b.getStyleClass().add("btn-outline");
        b.setStyle("-fx-font-size: 11.5px; -fx-padding: 5 12 5 12;");
        b.setOnAction(e -> ctx.navigate(route));
        return b;
    }

    private VBox buildRightPanel() {
        VBox panel = new VBox(16);
        panel.setPrefWidth(282);
        panel.setMinWidth(248);
        panel.setPadding(new Insets(22, 24, 22, 20));
        panel.getStyleClass().add("orbit-panel-right");

        // FEATURED BRIEFING
        Label docKicker = new Label("FEATURED BRIEFING");
        docKicker.getStyleClass().add("kicker");
        ImageView docImg = ImageCatalog.coverView(ImageCatalog.load("spacewalk.jpg"), 240, 118);
        Label docTitle = new Label("Beyond Low Earth Orbit");
        docTitle.getStyleClass().add("editorial-h2");
        Label docDesc = new Label("Deep-space EVA readiness, closed-loop habitats, and crew endurance protocols.");
        docDesc.getStyleClass().add("text-secondary");
        docDesc.setWrapText(true);
        docDesc.setStyle("-fx-font-size: 12.5px;");
        HBox docFoot = new HBox(10);
        docFoot.setAlignment(Pos.CENTER_LEFT);
        Label dur = new Label("42 MIN · ARCHIVE");
        dur.getStyleClass().add("mono-sm");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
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
        Region sp2 = new Region(); HBox.setHgrow(sp2, Priority.ALWAYS);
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

    private VBox buildApodColumn() {
        VBox col = new VBox(12);
        col.setPadding(new Insets(24, 24, 28, 26));
        col.getStyleClass().add("orbit-bottom-col");

        HBox head = new HBox(8);
        head.setAlignment(Pos.CENTER_LEFT);
        Label kicker = new Label("ASTRONOMY PICTURE OF THE DAY");
        kicker.getStyleClass().add("kicker");
        Label badge = new Label("REAL · NASA APOD");
        badge.getStyleClass().addAll("badge", "badge-cyan");
        head.getChildren().addAll(kicker, badge);

        col.setMinWidth(0);
        apodImgView.fitWidthProperty().bind(root.widthProperty().divide(3).subtract(56));
        apodTitleLbl.getStyleClass().add("editorial-h2");
        apodTitleLbl.setWrapText(true);
        apodMetaLbl.getStyleClass().add("mono-sm");
        apodMetaLbl.setWrapText(true);
        apodDescLbl.getStyleClass().add("text-secondary");
        apodDescLbl.setWrapText(true);
        apodDescLbl.setStyle("-fx-font-size: 12.5px;");

        Button navBtn = new Button("OPEN LIVE DATA CENTER →");
        navBtn.getStyleClass().add("btn-outline");
        navBtn.setStyle("-fx-font-size: 11px;");
        navBtn.setOnAction(e -> ctx.navigate("live"));

        col.getChildren().addAll(head, apodImgView, apodTitleLbl, apodMetaLbl, apodDescLbl, navBtn);
        return col;
    }

    private VBox buildExploreAndHorizonsColumn() {
        VBox col = new VBox(14);
        col.setPadding(new Insets(24, 24, 28, 24));
        col.getStyleClass().add("orbit-bottom-col");

        Label kicker = new Label("EXPLORE THE SOLAR SYSTEM");
        kicker.getStyleClass().add("kicker");

        HBox hHead = new HBox(8);
        hHead.setAlignment(Pos.CENTER_LEFT);
        Label hk = new Label("CURRENT PLANETARY DISTANCES");
        hk.getStyleClass().add("kicker-muted");
        Label hBadge = new Label("REAL · JPL HORIZONS");
        hBadge.getStyleClass().addAll("badge", "badge-cyan");
        hHead.getChildren().addAll(hk, hBadge);

        Label chartKicker = new Label("MISSION STATUS DISTRIBUTION");
        chartKicker.getStyleClass().add("kicker-muted");
        statusPie.setLabelsVisible(true);
        statusPie.setLegendVisible(false);
        statusPie.setPrefHeight(165);
        statusPie.setMinHeight(145);

        col.getChildren().addAll(kicker, exploreListBox, new Separator(), hHead, horizonsMiniBox, new Separator(), chartKicker, statusPie);
        return col;
    }

    private VBox buildLiveDataAndTelemetryColumn() {
        VBox col = new VBox(0);
        col.getStyleClass().add("orbit-bottom-col-last");

        VBox neoWrap = new VBox(8);
        neoWrap.setPadding(new Insets(24, 24, 14, 22));
        HBox nHead = new HBox(8);
        nHead.setAlignment(Pos.CENTER_LEFT);
        Label nk = new Label("NEAR-EARTH ASTEROIDS");
        nk.getStyleClass().add("kicker");
        Label nBadge = new Label("REAL · NASA NEOWS");
        nBadge.getStyleClass().addAll("badge", "badge-cyan");
        nHead.getChildren().addAll(nk, nBadge);
        neoWrap.getChildren().addAll(nHead, neoMiniBox);

        VBox logsWrap = new VBox(8);
        logsWrap.setPadding(new Insets(0, 24, 24, 22));
        HBox head = new HBox(8);
        head.setAlignment(Pos.CENTER_LEFT);
        Label k = new Label("MISSION ACTIVITY");
        k.getStyleClass().add("kicker-muted");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        Button openLogs = new Button("ALL LOGS →");
        openLogs.getStyleClass().add("btn-ghost");
        openLogs.setStyle("-fx-font-size: 10.5px;");
        openLogs.setOnAction(e -> ctx.navigate("logs"));
        head.getChildren().addAll(k, sp, openLogs);
        logsWrap.getChildren().addAll(new Separator(), head, recentLogsBox);

        col.getChildren().addAll(neoWrap, new Separator(), telemetryPanel, logsWrap);
        return col;
    }

    private void addMiniStat(GridPane g, int col, int row, String label, String val) {
        VBox box = new VBox(1);
        Label l = new Label(label); l.getStyleClass().add("kpi-label");
        Label v = new Label(val); v.getStyleClass().add("mono"); v.setStyle("-fx-font-size: 12px;");
        box.getChildren().addAll(l, v);
        g.add(box, col, row);
    }

    private void toggleBookmark() {
        if (featuredMission == null) return;
        long id = featuredMission.getMissionId();
        if (bookmarkedIds.remove(id)) {
            bookmarkBtn.setText("☆ SAVE");
            ctx.toastInfo("Removed " + featuredMission.getMissionCode() + " from bookmarks.");
        } else {
            bookmarkedIds.add(id);
            bookmarkBtn.setText("★ SAVED");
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
        AsyncRunner.run(() -> {
            DashboardService.DashboardSnapshot snap = ctx.services().dashboard().loadSnapshot();
            Optional<NasaApodEntry> apod = ctx.services().apod().getLatestCached();
            Optional<Path> apodPath = apod.flatMap(e -> ctx.services().apod().ensureLocalImage(e));
            List<NasaPlanetaryPosition> positions = ctx.services().horizons().getCachedPositions();
            List<NasaAsteroid> neos = ctx.services().neoWs().getCachedApproaches(4);
            return new Object[]{snap, apod, apodPath, positions, neos};
        }, res -> {
            DashboardService.DashboardSnapshot snap = (DashboardService.DashboardSnapshot) res[0];
            @SuppressWarnings("unchecked") Optional<NasaApodEntry> apod = (Optional<NasaApodEntry>) res[1];
            @SuppressWarnings("unchecked") Optional<Path> apodPath = (Optional<Path>) res[2];
            @SuppressWarnings("unchecked") List<NasaPlanetaryPosition> positions = (List<NasaPlanetaryPosition>) res[3];
            @SuppressWarnings("unchecked") List<NasaAsteroid> neos = (List<NasaAsteroid>) res[4];
            applySnapshot(snap, apod.orElse(null), apodPath.orElse(null), positions, neos);
        }, err -> ctx.toastError("Failed to load dashboard: " + AlertUtil.friendlyMessage(err)));
    }

    private void applySnapshot(DashboardService.DashboardSnapshot snap,
                               NasaApodEntry apod, Path apodPath,
                               List<NasaPlanetaryPosition> positions,
                               List<NasaAsteroid> neos) {
        kpiTotal.setText(String.valueOf(snap.totalMissions()));
        kpiActive.setText(String.valueOf(snap.activeMissions()));
        kpiCompleted.setText(String.valueOf(snap.completedMissions()));
        kpiCrew.setText(snap.availableAstronauts() + "/" + snap.totalAstronauts());
        kpiFleet.setText(snap.operationalSpacecraft() + "/" + snap.totalSpacecraft());
        kpiAlerts.setText(String.valueOf(snap.criticalAlerts()));
        kpiAlerts.setStyle(snap.criticalAlerts() > 0 ? "-fx-text-fill: #D87979;" : "-fx-text-fill: #F2F0EA;");

        featuredMission = snap.featuredMission();
        if (featuredMission != null) {
            liveBadgeHost.getChildren().setAll(MissionStatusIndicator.of(featuredMission.getMissionStatus()));
            liveCode.setText(featuredMission.getMissionCode());
            liveName.setText(featuredMission.getMissionName());
            liveDest.setText("TARGET  " + (featuredMission.getPlanetName() != null ? featuredMission.getPlanetName().toUpperCase() : "—"));
            liveDesc.setText(featuredMission.getObjectives() != null ? featuredMission.getObjectives() : "");
            bookmarkBtn.setText(bookmarkedIds.contains(featuredMission.getMissionId()) ? "★ SAVED" : "☆ SAVE");
            craftNameLbl.setText(featuredMission.getSpacecraftName() != null
                    ? featuredMission.getSpacecraftName().toUpperCase() : "NO VEHICLE ASSIGNED");
            ImageCatalog.applyCover(craftPreview, ImageCatalog.forSpacecraft(featuredMission.getSpacecraftName()), 226, 94);
        }

        nextLaunchMission = snap.nextLaunch();
        if (nextLaunchMission != null) {
            nextLaunchTitle.setText(nextLaunchMission.getMissionCode() + " — " + nextLaunchMission.getMissionName());
            nextLaunchDate.setText("LAUNCH  " + DateUtil.formatDate(nextLaunchMission.getLaunchDate())
                    + " · " + (nextLaunchMission.getPlanetName() != null ? nextLaunchMission.getPlanetName() : ""));
            updateCountdown();
        } else {
            nextLaunchTitle.setText("No upcoming launches");
            nextLaunchDate.setText("");
            nextLaunchCountdown.setText("—");
        }

        hero.setMissions(snap.activeMissionList());
        activeMissionsBox.getChildren().clear();
        for (Mission m : snap.activeMissionList()) {
            activeMissionsBox.getChildren().add(new MissionListItem(m, ctx::openMission));
        }

        // Real NASA APOD
        if (apod != null) {
            apodTitleLbl.setText(apod.title());
            apodMetaLbl.setText(DateUtil.formatDate(apod.apodDate()) + " · " + apod.dataSource());
            String expl = apod.explanation() != null ? apod.explanation() : "";
            apodDescLbl.setText(expl.length() > 210 ? expl.substring(0, 207) + "…" : expl);
            if (apodPath != null) {
                Image img = new Image(apodPath.toUri().toString(), false);
                ImageCatalog.applyCover(apodImgView, img, 380, 195);
            }
        }

        // Explore categories
        exploreListBox.getChildren().clear();
        Map<String, Integer> types = snap.destinationsByType();
        int planetsCount = types.entrySet().stream()
                .filter(e -> e.getKey().toLowerCase().contains("planet") && !e.getKey().toLowerCase().contains("exo"))
                .mapToInt(Map.Entry::getValue).sum();
        addExploreRow("Planets", planetsCount, "Planet");
        addExploreRow("Moons", types.getOrDefault("Moon", 0), "Moon");
        addExploreRow("Asteroids", types.getOrDefault("Asteroid", 0), "Asteroid");
        addExploreRow("Stars & Galaxies", types.getOrDefault("Star", 0), "Star");
        addExploreRow("Exoplanets", types.getOrDefault("Exoplanet", 0), "Exoplanet");

        // Real JPL Horizons distances
        horizonsMiniBox.getChildren().clear();
        if (positions.isEmpty()) {
            Label empty = new Label("Syncing live distances from JPL Horizons…");
            empty.getStyleClass().add("text-muted");
            horizonsMiniBox.getChildren().add(empty);
        } else {
            for (int i = 0; i < Math.min(4, positions.size()); i++) {
                NasaPlanetaryPosition p = positions.get(i);
                HBox r = new HBox(8);
                r.setAlignment(Pos.CENTER_LEFT);
                Label n = new Label(p.bodyName()); n.getStyleClass().add("text-primary");
                Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
                String au = p.distanceAu() != null ? String.format("%.3f AU", p.distanceAu().doubleValue()) : "—";
                Label d = new Label(au + "  (" + FormatUtil.distanceKm(p.distanceKm()) + ")");
                d.getStyleClass().add("mono-cyan");
                d.setStyle("-fx-font-size: 11px;");
                r.getChildren().addAll(n, sp, d);
                horizonsMiniBox.getChildren().add(r);
            }
        }

        // Real NASA NeoWs closest approaches
        neoMiniBox.getChildren().clear();
        if (neos.isEmpty()) {
            Label empty = new Label("Syncing upcoming asteroid approaches from NASA NeoWs…");
            empty.getStyleClass().add("text-muted");
            neoMiniBox.getChildren().add(empty);
        } else {
            for (int i = 0; i < Math.min(3, neos.size()); i++) {
                NasaAsteroid a = neos.get(i);
                HBox r = new HBox(8);
                r.setAlignment(Pos.CENTER_LEFT);
                VBox left = new VBox(1);
                HBox.setHgrow(left, Priority.ALWAYS);
                Label n = new Label(a.name()); n.getStyleClass().add("text-primary"); n.setStyle("-fx-font-size: 12.5px;");
                Label sub = new Label(DateUtil.formatDate(a.closeApproachDate())
                        + " · " + FormatUtil.distanceKm(a.missDistanceKm())
                        + (a.relativeVelocityKps() != null ? String.format(" · %.1f km/s", a.relativeVelocityKps().doubleValue()) : ""));
                sub.getStyleClass().add("mono-sm");
                left.getChildren().addAll(n, sub);
                MissionStatusIndicator tag = new MissionStatusIndicator(
                        a.potentiallyHazardous() ? "PHA" : "NEO",
                        a.potentiallyHazardous() ? "badge-danger" : "badge-muted");
                r.getChildren().addAll(left, tag);
                neoMiniBox.getChildren().add(r);
            }
        }

        // Status distribution PieChart
        var slices = FXCollections.<PieChart.Data>observableArrayList();
        for (var entry : snap.missionsByStatus().entrySet()) {
            if (entry.getValue() > 0) {
                slices.add(new PieChart.Data(entry.getKey().label() + " (" + entry.getValue() + ")", entry.getValue()));
            }
        }
        statusPie.setData(slices);

        // Recent operational logs
        recentLogsBox.getChildren().clear();
        List<MissionLog> logs = snap.recentLogs();
        for (int i = 0; i < Math.min(logs.size(), 4); i++) {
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
        Label name = new Label(label); name.getStyleClass().add("text-primary");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        Label cnt = new Label(String.valueOf(count)); cnt.getStyleClass().add("mono-gold");
        Label arrow = new Label("→"); arrow.getStyleClass().add("text-muted");
        row.getChildren().addAll(name, sp, cnt, arrow);
        row.setOnMouseClicked(e -> ctx.openExploreCategory(filterType));
        exploreListBox.getChildren().add(row);
    }
}
