package com.orbit.controller;

import com.orbit.model.Mission;
import com.orbit.model.MissionLog;
import com.orbit.model.MissionStatus;
import com.orbit.model.external.NasaApodEntry;
import com.orbit.model.external.NasaAsteroid;
import com.orbit.model.external.NasaPlanetaryPosition;
import com.orbit.service.DashboardService;
import com.orbit.ui.component.MissionStatusIndicator;
import com.orbit.util.AlertUtil;
import com.orbit.util.AsyncRunner;
import com.orbit.util.DateUtil;
import com.orbit.util.FormatUtil;
import com.orbit.util.ImageCatalog;
import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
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
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * Deep-navy Mission Control Dashboard inspired by high-precision orbital operations consoles:
 *   Top Row    : Orbital Viewport Card (globe + Canvas trajectory + floating overlays) | Tabbed Telemetry & Comms
 *   Bottom Row : Tabbed Ephemeris/Missions Table | Live Imagery (Real NASA APOD) | Mission Status Stepper & Recent Events
 */
public class DashboardController {

    private final AppContext ctx;
    private final ScrollPane root = new ScrollPane();
    private final VBox page = new VBox(14);

    // Top-left Orbital Viewport widgets
    private final Label heroCodeLbl = new Label("ARES-01");
    private final HBox heroBadgeHost = new HBox();
    private final Label heroSubLbl = new Label("Mars Exploration · Kepler Voyager");
    private final Label heroMetaRight = new Label("TARGET MARS\nLAUNCH —\nCREW 0/0");
    private final ImageView globeView = new ImageView();
    private final Canvas orbitCanvas = new Canvas(640, 340);
    private final Label calloutCode = new Label("ARES-01");
    private final Label calloutDetails = new Label("Target: Mars\nStatus: In Progress\nVel: 24.1 km/s (sim)");

    private final Label nextMissionLbl = new Label("—");
    private final Label nextDateLbl = new Label("—");
    private final Label nextCountdownLbl = new Label("—");
    private final Label horizonsTrackLbl = new Label("Syncing JPL Horizons…");

    // Top-right Telemetry & Comms
    private final GridPane telemetryGrid = new GridPane();
    private final Label signalValLbl = new Label("45.2 dBHz");
    private final Label rateValLbl = new Label("14.2 Mbps");
    private final Label nasaLinkBadge = new Label("ONLINE");
    private String activeTelemetryTab = "Telemetry";

    // Bottom-left Tabbed Table
    private final VBox tableRowsBox = new VBox(2);
    private final Label kpiMissions = new Label("0");
    private final Label kpiActive = new Label("0");
    private final Label kpiCrew = new Label("0");
    private final Label kpiFleet = new Label("0");
    private String activeTableTab = "Horizons";

    // Bottom-center Live Imagery (Real NASA APOD)
    private final ImageView apodView = ImageCatalog.coverView(ImageCatalog.load("nebula_carina.jpg"), 400, 200);
    private final Label apodTitleLbl = new Label("Loading NASA APOD…");
    private final Label apodMetaLbl = new Label("Captured — · NASA APOD");

    // Bottom-right Mission Status Stepper & Recent Events
    private final HBox stepperBox = new HBox(0);
    private final VBox payloadsBox = new VBox(6);
    private final VBox recentEventsBox = new VBox(5);

    private List<Mission> activeMissions = new ArrayList<>();
    private List<NasaPlanetaryPosition> horizonsPositions = List.of();
    private List<NasaAsteroid> neos = List.of();
    private Mission nextLaunchMission;
    private int heroIndex = 0;
    private Image currentGlobeImage;

    private Timeline tickTimer;
    private double orbitAngle = 0.0;
    private final Random rng = new Random(7);

    public DashboardController(AppContext ctx) {
        this.ctx = ctx;
        buildLayout();
        startAnimations();
        refresh();
    }

    public Node getView() { return root; }

    public void dispose() {
        if (tickTimer != null) tickTimer.stop();
    }

    private void buildLayout() {
        root.setFitToWidth(true);
        root.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        root.setContent(page);
        page.setPadding(new Insets(14, 18, 22, 18));
        page.getStyleClass().add("orbit-shell");

        // ---- TOP ROW: 63% Orbital Viewport | 37% Telemetry & Comms -------
        GridPane topRow = new GridPane();
        topRow.setHgap(14);
        ColumnConstraints tc1 = new ColumnConstraints(); tc1.setPercentWidth(63); tc1.setHgrow(Priority.ALWAYS);
        ColumnConstraints tc2 = new ColumnConstraints(); tc2.setPercentWidth(37); tc2.setHgrow(Priority.ALWAYS);
        topRow.getColumnConstraints().addAll(tc1, tc2);

        topRow.add(buildOrbitalViewportCard(), 0, 0);
        topRow.add(buildTelemetryAndCommsColumn(), 1, 0);

        // ---- BOTTOM ROW: 3 Equal Mission Control Cards -------------------
        GridPane bottomRow = new GridPane();
        bottomRow.setHgap(14);
        for (int i = 0; i < 3; i++) {
            ColumnConstraints bc = new ColumnConstraints();
            bc.setPercentWidth(33.333);
            bc.setHgrow(Priority.ALWAYS);
            bottomRow.getColumnConstraints().add(bc);
        }
        bottomRow.add(buildEphemerisTableCard(), 0, 0);
        bottomRow.add(buildLiveImageryCard(), 1, 0);
        bottomRow.add(buildMissionStatusAndEventsCard(), 2, 0);

        page.getChildren().addAll(topRow, bottomRow);
    }

    private VBox buildOrbitalViewportCard() {
        VBox card = new VBox(0);
        card.getStyleClass().add("orbit-card");
        card.setMinWidth(0);
        card.setPrefHeight(455);

        // Header bar inside orbital card
        HBox header = new HBox(12);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(14, 18, 10, 18));

        Label satIcon = new Label("✦");
        satIcon.setStyle("-fx-font-size: 20px; -fx-text-fill: #2BC8FF;");

        VBox titleBox = new VBox(2);
        HBox codeRow = new HBox(10);
        codeRow.setAlignment(Pos.CENTER_LEFT);
        heroCodeLbl.setStyle("-fx-font-size: 18px; -fx-font-weight: 600; -fx-text-fill: #EAF2FB;");
        codeRow.getChildren().addAll(heroCodeLbl, heroBadgeHost);
        heroSubLbl.getStyleClass().add("text-secondary");
        heroSubLbl.setStyle("-fx-font-size: 11.5px;");
        titleBox.getChildren().addAll(codeRow, heroSubLbl);

        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        heroMetaRight.getStyleClass().add("mono-sm");
        heroMetaRight.setStyle("-fx-font-size: 10.5px; -fx-text-alignment: RIGHT;");
        header.getChildren().addAll(satIcon, titleBox, sp, heroMetaRight);

        // Center Orbital Globe + Vector Canvas + Floating HUD Overlays
        StackPane viewport = new StackPane();
        viewport.setMinSize(0, 360);
        viewport.setPrefHeight(385);
        VBox.setVgrow(viewport, Priority.ALWAYS);

        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(viewport.widthProperty());
        clip.heightProperty().bind(viewport.heightProperty());
        viewport.setClip(clip);

        globeView.setManaged(false);
        globeView.setSmooth(true);
        orbitCanvas.setManaged(false);
        viewport.widthProperty().addListener((o, a, b) -> { layoutGlobe(viewport); drawOrbitRing(); });
        viewport.heightProperty().addListener((o, a, b) -> { layoutGlobe(viewport); drawOrbitRing(); });

        // Left floating HUD: Next Launch + JPL Horizons Ground Track
        VBox leftHud = new VBox(10);
        leftHud.setMaxWidth(210);
        leftHud.setMaxHeight(Region.USE_PREF_SIZE);
        StackPane.setAlignment(leftHud, Pos.TOP_LEFT);
        StackPane.setMargin(leftHud, new Insets(8, 0, 0, 16));

        VBox passCard = new VBox(4);
        passCard.setPadding(new Insets(10, 12, 10, 12));
        passCard.getStyleClass().add("orbit-glass-overlay");
        Label pKicker = new Label("NEXT SCHEDULED LAUNCH");
        pKicker.getStyleClass().add("kpi-label");
        nextMissionLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: 600; -fx-text-fill: #EAF2FB;");
        nextDateLbl.getStyleClass().add("mono-sm");
        nextCountdownLbl.setStyle("-fx-font-family: 'JetBrains Mono'; -fx-font-size: 12.5px; -fx-text-fill: #2BC8FF;");
        passCard.getChildren().addAll(pKicker, nextMissionLbl, nextDateLbl, nextCountdownLbl);
        passCard.setStyle(passCard.getStyle() + "; -fx-cursor: hand;");
        passCard.setOnMouseClicked(e -> { if (nextLaunchMission != null) ctx.openMission(nextLaunchMission); });

        VBox trackCard = new VBox(4);
        trackCard.setPadding(new Insets(10, 12, 10, 12));
        trackCard.getStyleClass().add("orbit-glass-overlay");
        HBox tkHead = new HBox(6);
        tkHead.setAlignment(Pos.CENTER_LEFT);
        Label tkLbl = new Label("JPL HORIZONS");
        tkLbl.getStyleClass().add("kpi-label");
        Label realPill = new Label("REAL");
        realPill.getStyleClass().addAll("badge", "badge-cyan");
        tkHead.getChildren().addAll(tkLbl, realPill);
        horizonsTrackLbl.getStyleClass().add("mono-sm");
        horizonsTrackLbl.setStyle("-fx-font-size: 10.5px; -fx-text-fill: #C7DBF2;");
        horizonsTrackLbl.setWrapText(true);
        trackCard.getChildren().addAll(tkHead, horizonsTrackLbl);

        leftHud.getChildren().addAll(passCard, trackCard);

        // Right floating mission callout
        VBox callout = new VBox(3);
        callout.setMaxSize(175, Region.USE_PREF_SIZE);
        callout.setPadding(new Insets(9, 12, 9, 12));
        callout.getStyleClass().add("orbit-glass-overlay");
        calloutCode.setStyle("-fx-font-family: 'JetBrains Mono'; -fx-font-size: 12px; -fx-font-weight: 700; -fx-text-fill: #2BC8FF;");
        calloutDetails.getStyleClass().add("mono-sm");
        calloutDetails.setStyle("-fx-font-size: 10.5px; -fx-text-fill: #D5E5F7;");
        callout.getChildren().addAll(calloutCode, calloutDetails);
        StackPane.setAlignment(callout, Pos.TOP_RIGHT);
        StackPane.setMargin(callout, new Insets(28, 18, 0, 0));

        // Bottom-right controls (cycle active missions + view mission)
        HBox controls = new HBox(6);
        controls.setAlignment(Pos.CENTER_RIGHT);
        controls.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        Button prev = new Button("‹"); prev.getStyleClass().add("btn-outline");
        prev.setOnAction(e -> stepHero(-1));
        Button next = new Button("›"); next.getStyleClass().add("btn-outline");
        next.setOnAction(e -> stepHero(1));
        Button openBtn = new Button("Inspect Mission"); openBtn.getStyleClass().add("btn-primary");
        openBtn.setStyle("-fx-font-size: 11px; -fx-padding: 6 12 6 12;");
        openBtn.setOnAction(e -> {
            if (!activeMissions.isEmpty()) ctx.openMission(activeMissions.get(heroIndex));
        });
        controls.getChildren().addAll(prev, next, openBtn);
        StackPane.setAlignment(controls, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(controls, new Insets(0, 18, 14, 0));

        viewport.getChildren().addAll(globeView, orbitCanvas, leftHud, callout, controls);
        card.getChildren().addAll(header, viewport);
        return card;
    }

    private VBox buildTelemetryAndCommsColumn() {
        VBox col = new VBox(14);
        col.setMinWidth(0);

        // Card 1: Tabbed Telemetry
        VBox telCard = new VBox(10);
        telCard.getStyleClass().add("orbit-card");
        telCard.setPadding(new Insets(10, 16, 14, 16));
        VBox.setVgrow(telCard, Priority.ALWAYS);

        HBox tabBar = new HBox(4);
        tabBar.setAlignment(Pos.CENTER_LEFT);
        tabBar.setStyle("-fx-border-color: transparent transparent #152944 transparent; -fx-border-width: 0 0 1 0;");
        Button t1 = makeCardTab("Telemetry", tabBar);
        Button t2 = makeCardTab("Attitude", tabBar);
        Button t3 = makeCardTab("Power", tabBar);
        t1.getStyleClass().add("card-tab-active");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        Label simBadge = new Label("SIMULATED");
        simBadge.getStyleClass().addAll("badge", "badge-muted");
        tabBar.getChildren().addAll(t1, t2, t3, sp, simBadge);

        t1.setOnAction(e -> selectTelemetryTab("Telemetry", t1, tabBar));
        t2.setOnAction(e -> selectTelemetryTab("Attitude", t2, tabBar));
        t3.setOnAction(e -> selectTelemetryTab("Power", t3, tabBar));

        telemetryGrid.setHgap(18);
        telemetryGrid.setVgap(9);
        ColumnConstraints g1 = new ColumnConstraints(); g1.setPercentWidth(50); g1.setHgrow(Priority.ALWAYS);
        ColumnConstraints g2 = new ColumnConstraints(); g2.setPercentWidth(50); g2.setHgrow(Priority.ALWAYS);
        telemetryGrid.getColumnConstraints().addAll(g1, g2);
        renderTelemetryGrid();

        telCard.getChildren().addAll(tabBar, telemetryGrid);

        // Card 2: Communication & NASA Link
        VBox commCard = new VBox(10);
        commCard.getStyleClass().add("orbit-card");
        commCard.setPadding(new Insets(14, 16, 14, 16));

        HBox cHead = new HBox(8);
        cHead.setAlignment(Pos.CENTER_LEFT);
        Label cTitle = new Label("Communication & Data Links");
        cTitle.getStyleClass().add("editorial-h2");
        Region sp2 = new Region(); HBox.setHgrow(sp2, Priority.ALWAYS);
        Label cSim = new Label("SIM + LIVE");
        cSim.getStyleClass().addAll("badge", "badge-cyan");
        cHead.getChildren().addAll(cTitle, sp2, cSim);

        nasaLinkBadge.getStyleClass().addAll("badge", "badge-live");
        nasaLinkBadge.setMinWidth(Region.USE_PREF_SIZE);
        commCard.getChildren().addAll(
                cHead,
                commRow("Uplink (X-band)", "8.402 GHz", new MissionStatusIndicator("LOCKED", "badge-live")),
                commRow("Downlink (X-band)", "8.255 GHz", new MissionStatusIndicator("LOCKED", "badge-live")),
                commRow("Signal Strength", signalValLbl, null),
                commRow("Data Rate", rateValLbl, null),
                new Separator(),
                commRow("NASA / JPL", "5 Live APIs", nasaLinkBadge)
        );

        col.getChildren().addAll(telCard, commCard);
        return col;
    }

    private HBox commRow(String label, Object valueOrNode, Node trailingBadge) {
        HBox row = new HBox(10);
        row.setAlignment(Pos.CENTER_LEFT);
        Label l = new Label(label);
        l.getStyleClass().add("text-secondary");
        l.setStyle("-fx-font-size: 12px;");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        Node valNode;
        if (valueOrNode instanceof Node n) {
            n.getStyleClass().add("mono");
            n.setStyle("-fx-font-size: 12px;");
            valNode = n;
        } else {
            Label v = new Label(String.valueOf(valueOrNode));
            v.getStyleClass().add("mono");
            v.setStyle("-fx-font-size: 12px;");
            valNode = v;
        }
        row.getChildren().addAll(l, sp, valNode);
        if (trailingBadge != null) row.getChildren().add(trailingBadge);
        return row;
    }

    private VBox buildEphemerisTableCard() {
        VBox card = new VBox(10);
        card.getStyleClass().add("orbit-card");
        card.setPadding(new Insets(12, 16, 14, 16));
        card.setMinWidth(0);

        HBox tabBar = new HBox(4);
        tabBar.setAlignment(Pos.CENTER_LEFT);
        tabBar.setStyle("-fx-border-color: transparent transparent #152944 transparent; -fx-border-width: 0 0 1 0;");
        Button t1 = makeCardTab("Horizons", tabBar);
        Button t2 = makeCardTab("NeoWs", tabBar);
        Button t3 = makeCardTab("Missions", tabBar);
        t1.setMinWidth(Region.USE_PREF_SIZE);
        t2.setMinWidth(Region.USE_PREF_SIZE);
        t3.setMinWidth(Region.USE_PREF_SIZE);
        t1.getStyleClass().add("card-tab-active");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        Button viewAll = new Button("All →");
        viewAll.setMinWidth(Region.USE_PREF_SIZE);
        viewAll.getStyleClass().add("btn-ghost");
        viewAll.setStyle("-fx-font-size: 11px; -fx-text-fill: #2BC8FF;");
        viewAll.setOnAction(e -> ctx.navigate("Missions".equals(activeTableTab) ? "missions" : "live"));
        tabBar.getChildren().addAll(t1, t2, t3, sp, viewAll);

        t1.setOnAction(e -> { setCardTabActive(t1, tabBar); activeTableTab = "Horizons"; renderTableRows(); });
        t2.setOnAction(e -> { setCardTabActive(t2, tabBar); activeTableTab = "NeoWs"; renderTableRows(); });
        t3.setOnAction(e -> { setCardTabActive(t3, tabBar); activeTableTab = "Missions"; renderTableRows(); });

        tableRowsBox.setMinHeight(170);

        // Footer KPI strip (PostgreSQL totals)
        HBox footer = new HBox(16);
        footer.setPadding(new Insets(10, 0, 0, 0));
        footer.setStyle("-fx-border-color: #152944 transparent transparent transparent; -fx-border-width: 1 0 0 0;");
        footer.getChildren().addAll(
                miniKpi("MISSIONS", kpiMissions),
                miniKpi("ACTIVE", kpiActive),
                miniKpi("AVAIL. CREW", kpiCrew),
                miniKpi("OP. FLEET", kpiFleet)
        );

        card.getChildren().addAll(tabBar, tableRowsBox, footer);
        return card;
    }

    private VBox miniKpi(String lbl, Label val) {
        VBox b = new VBox(1);
        HBox.setHgrow(b, Priority.ALWAYS);
        Label l = new Label(lbl); l.getStyleClass().add("kpi-label");
        val.getStyleClass().add("kpi-value");
        val.setStyle("-fx-font-size: 16px;");
        b.getChildren().addAll(l, val);
        return b;
    }

    private VBox buildLiveImageryCard() {
        VBox card = new VBox(10);
        card.getStyleClass().add("orbit-card");
        card.setPadding(new Insets(12, 16, 14, 16));
        card.setMinWidth(0);

        HBox head = new HBox(8);
        head.setAlignment(Pos.CENTER_LEFT);
        head.setStyle("-fx-border-color: transparent transparent #152944 transparent; -fx-border-width: 0 0 1 0; -fx-padding: 0 0 8 0;");
        Label title = new Label("Live Imagery · NASA APOD");
        title.getStyleClass().add("editorial-h2");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        Label realPill = new Label("REAL DATA");
        realPill.getStyleClass().addAll("badge", "badge-cyan");
        head.getChildren().addAll(title, sp, realPill);

        apodView.fitWidthProperty().bind(root.widthProperty().subtract(260).divide(3).subtract(36));
        apodView.setFitHeight(192);

        HBox foot = new HBox(10);
        foot.setAlignment(Pos.CENTER_LEFT);
        VBox meta = new VBox(2);
        HBox.setHgrow(meta, Priority.ALWAYS);
        apodTitleLbl.setStyle("-fx-font-size: 12.5px; -fx-font-weight: 500; -fx-text-fill: #EAF2FB;");
        apodMetaLbl.getStyleClass().add("mono-sm");
        meta.getChildren().addAll(apodTitleLbl, apodMetaLbl);

        Button openLive = new Button("Explore ↗");
        openLive.getStyleClass().add("btn-outline");
        openLive.setStyle("-fx-font-size: 11px; -fx-padding: 5 10 5 10;");
        openLive.setOnAction(e -> ctx.navigate("live"));
        foot.getChildren().addAll(meta, openLive);

        card.getChildren().addAll(head, apodView, foot);
        return card;
    }

    private VBox buildMissionStatusAndEventsCard() {
        VBox card = new VBox(12);
        card.getStyleClass().add("orbit-card");
        card.setPadding(new Insets(12, 16, 14, 16));
        card.setMinWidth(0);

        Label title = new Label("Mission Status");
        title.getStyleClass().add("editorial-h2");

        stepperBox.setAlignment(Pos.CENTER);
        stepperBox.setPadding(new Insets(4, 4, 4, 4));
        renderStepper(MissionStatus.IN_PROGRESS);

        Label payKicker = new Label("ACTIVE SYSTEMS & PAYLOADS");
        payKicker.getStyleClass().add("kpi-label");

        payloadsBox.getChildren().addAll(
                payloadRow("Optical Navigation & Imaging", "Active telemetry feed", true),
                payloadRow("Deep Space X-Band Transponder", "Nominal lock", true),
                payloadRow("Subsurface Radar Array", "Standby mode", false)
        );

        HBox evHead = new HBox(8);
        evHead.setAlignment(Pos.CENTER_LEFT);
        Label evLbl = new Label("Recent Events");
        evLbl.setStyle("-fx-font-size: 12.5px; -fx-font-weight: 600; -fx-text-fill: #EAF2FB;");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        Button allLogs = new Button("View All →");
        allLogs.getStyleClass().add("btn-ghost");
        allLogs.setStyle("-fx-font-size: 11px; -fx-text-fill: #2BC8FF;");
        allLogs.setOnAction(e -> ctx.navigate("logs"));
        evHead.getChildren().addAll(evLbl, sp, allLogs);

        card.getChildren().addAll(title, stepperBox, new Separator(), payKicker, payloadsBox, new Separator(), evHead, recentEventsBox);
        return card;
    }

    private HBox payloadRow(String name, String desc, boolean active) {
        HBox row = new HBox(8);
        row.setAlignment(Pos.CENTER_LEFT);
        VBox left = new VBox(1);
        HBox.setHgrow(left, Priority.ALWAYS);
        Label n = new Label(name); n.setStyle("-fx-font-size: 12px; -fx-text-fill: #EAF2FB;");
        Label d = new Label(desc); d.setStyle("-fx-font-size: 10.5px; -fx-text-fill: #6E88A8;");
        left.getChildren().addAll(n, d);
        row.getChildren().addAll(left, new MissionStatusIndicator(active ? "ACTIVE" : "STANDBY", active ? "badge-live" : "badge-muted"));
        return row;
    }

    private void renderStepper(MissionStatus status) {
        stepperBox.getChildren().clear();
        String[] labels = {"Planned", "Prep", "Ready", "Active"};
        int activeIdx = switch (status == null ? MissionStatus.PLANNED : status) {
            case PLANNED -> 0;
            case PREPARATION -> 1;
            case READY -> 2;
            case IN_PROGRESS, COMPLETED -> 3;
            default -> 1;
        };
        for (int i = 0; i < labels.length; i++) {
            boolean done = i <= activeIdx;
            VBox step = new VBox(4);
            step.setAlignment(Pos.CENTER);
            Circle c = new Circle(9, done ? Color.web("#2BC8FF") : Color.web("#132540"));
            c.setStroke(done ? Color.web("#2AD694") : Color.web("#25436B"));
            c.setStrokeWidth(1.5);
            Label l = new Label(labels[i]);
            l.setStyle("-fx-font-size: 10.5px; -fx-text-fill: " + (done ? "#EAF2FB" : "#577091") + ";");
            step.getChildren().addAll(c, l);
            stepperBox.getChildren().add(step);
            if (i < labels.length - 1) {
                Region line = new Region();
                line.setPrefHeight(2);
                line.setMaxHeight(2);
                line.setStyle("-fx-background-color: " + (i < activeIdx ? "#2BC8FF" : "#183052") + ";");
                HBox.setHgrow(line, Priority.ALWAYS);
                HBox.setMargin(line, new Insets(0, 6, 16, 6));
                stepperBox.getChildren().add(line);
            }
        }
    }

    private Button makeCardTab(String text, HBox bar) {
        Button b = new Button(text);
        b.getStyleClass().add("card-tab");
        return b;
    }

    private void setCardTabActive(Button target, HBox bar) {
        for (Node n : bar.getChildren()) {
            if (n instanceof Button b && b.getStyleClass().contains("card-tab")) {
                b.getStyleClass().remove("card-tab-active");
            }
        }
        target.getStyleClass().add("card-tab-active");
    }

    private void selectTelemetryTab(String tab, Button btn, HBox bar) {
        setCardTabActive(btn, bar);
        activeTelemetryTab = tab;
        renderTelemetryGrid();
    }

    private void renderTelemetryGrid() {
        telemetryGrid.getChildren().clear();
        double jitter = (rng.nextDouble() - 0.5) * 0.08;
        if ("Telemetry".equals(activeTelemetryTab)) {
            addTelRow(0, 0, "Altitude / Dist", "142.8M km");
            addTelRow(0, 1, "Velocity", String.format("%.2f km/s", 24.12 + jitter));
            addTelRow(0, 2, "Inclination", "98.7°");
            addTelRow(0, 3, "Eccentricity", "0.0012");
            addTelRow(0, 4, "Orbital Period", "94.7 min");
            addTelRow(0, 5, "Core Temp", String.format("%.1f °C", 21.4 + jitter * 5));
            addTelRow(1, 0, "Roll (ECI)", String.format("%+.2f°", 0.12 + jitter));
            addTelRow(1, 1, "Pitch (ECI)", String.format("%+.2f°", -0.06 + jitter));
            addTelRow(1, 2, "Yaw (ECI)", String.format("%+.2f°", 0.03 + jitter));
            addTelRow(1, 3, "Solar Array", "98%");
            addTelRow(1, 4, "Battery SoC", "86%");
            addTelRow(1, 5, "Bus Voltage", "28.4 V");
        } else if ("Attitude".equals(activeTelemetryTab)) {
            addTelRow(0, 0, "Roll (ECI)", "0.12°");
            addTelRow(0, 1, "Pitch (ECI)", "-0.06°");
            addTelRow(0, 2, "Yaw (ECI)", "0.03°");
            addTelRow(0, 3, "Pointing Mode", "NADIR-LOCK");
            addTelRow(1, 0, "Roll Rate", "0.0002 °/s");
            addTelRow(1, 1, "Pitch Rate", "-0.0001 °/s");
            addTelRow(1, 2, "Yaw Rate", "0.0003 °/s");
            addTelRow(1, 3, "Reaction Wheels", "NOMINAL");
        } else {
            addTelRow(0, 0, "Solar Array", "98%");
            addTelRow(0, 1, "Battery Charge", "86%");
            addTelRow(0, 2, "Bus Voltage", "28.4 V");
            addTelRow(0, 3, "Bus Current", "4.2 A");
            addTelRow(1, 0, "Array Output", "4.82 kW");
            addTelRow(1, 1, "Battery Temp", "18.6 °C");
            addTelRow(1, 2, "Thermal Loop", "NOMINAL");
            addTelRow(1, 3, "Eclipse Margin", "42 min");
        }
    }

    private void addTelRow(int col, int row, String label, String value) {
        HBox cell = new HBox(8);
        cell.setAlignment(Pos.CENTER_LEFT);
        Label l = new Label(label);
        l.getStyleClass().add("text-secondary");
        l.setStyle("-fx-font-size: 11.5px;");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        Label v = new Label(value);
        v.getStyleClass().add("mono");
        v.setStyle("-fx-font-size: 12px;");
        cell.getChildren().addAll(l, sp, v);
        telemetryGrid.add(cell, col, row);
    }

    private void renderTableRows() {
        tableRowsBox.getChildren().clear();
        if ("Horizons".equals(activeTableTab)) {
            if (horizonsPositions.isEmpty()) {
                Label empty = new Label("Syncing real planetary positions from JPL Horizons…");
                empty.getStyleClass().add("text-muted");
                tableRowsBox.getChildren().add(empty);
                return;
            }
            for (int i = 0; i < Math.min(5, horizonsPositions.size()); i++) {
                NasaPlanetaryPosition p = horizonsPositions.get(i);
                String au = p.distanceAu() != null ? String.format("%.4f AU", p.distanceAu().doubleValue()) : "—";
                String rate = p.rangeRateKps() != null ? String.format("%+.1f km/s", p.rangeRateKps().doubleValue()) : "—";
                tableRowsBox.getChildren().add(compactRow(p.bodyName(), au, rate, new MissionStatusIndicator("JPL", "badge-cyan"), null));
            }
        } else if ("NeoWs".equals(activeTableTab)) {
            if (neos.isEmpty()) {
                Label empty = new Label("Syncing Near-Earth Asteroids from NASA NeoWs…");
                empty.getStyleClass().add("text-muted");
                tableRowsBox.getChildren().add(empty);
                return;
            }
            for (int i = 0; i < Math.min(5, neos.size()); i++) {
                NasaAsteroid a = neos.get(i);
                tableRowsBox.getChildren().add(compactRow(
                        a.name(),
                        DateUtil.formatDate(a.closeApproachDate()),
                        FormatUtil.distanceKm(a.missDistanceKm()),
                        new MissionStatusIndicator(a.potentiallyHazardous() ? "PHA" : "NEO", a.potentiallyHazardous() ? "badge-danger" : "badge-muted"),
                        null));
            }
        } else {
            for (int i = 0; i < Math.min(5, activeMissions.size()); i++) {
                Mission m = activeMissions.get(i);
                tableRowsBox.getChildren().add(compactRow(
                        m.getMissionCode(),
                        m.getPlanetName(),
                        DateUtil.formatDate(m.getLaunchDate()),
                        MissionStatusIndicator.of(m.getMissionStatus()),
                        () -> ctx.openMission(m)));
            }
        }
    }

    private HBox compactRow(String c1, String c2, String c3, Node badge, Runnable onClick) {
        HBox r = new HBox(10);
        r.setAlignment(Pos.CENTER_LEFT);
        r.getStyleClass().add("mission-row");
        Label l1 = new Label(c1); l1.setStyle("-fx-font-size: 12px; -fx-font-weight: 500; -fx-text-fill: #EAF2FB;");
        l1.setMinWidth(90);
        Label l2 = new Label(c2 != null ? c2 : "—"); l2.getStyleClass().add("mono-sm");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        Label l3 = new Label(c3 != null ? c3 : "—"); l3.getStyleClass().add("mono-sm");
        r.getChildren().addAll(l1, l2, sp, l3, badge);
        if (onClick != null) r.setOnMouseClicked(e -> onClick.run());
        return r;
    }

    private void stepHero(int delta) {
        if (activeMissions.isEmpty()) return;
        heroIndex = (heroIndex + delta + activeMissions.size()) % activeMissions.size();
        renderHeroMission(true);
    }

    private void renderHeroMission(boolean animate) {
        if (activeMissions.isEmpty()) return;
        Mission m = activeMissions.get(heroIndex);
        heroCodeLbl.setText(m.getMissionCode());
        heroBadgeHost.getChildren().setAll(MissionStatusIndicator.of(m.getMissionStatus()));
        heroSubLbl.setText(m.getMissionName() + " · " + (m.getSpacecraftName() != null ? m.getSpacecraftName() : "Unassigned"));
        String cap = m.getSpacecraftCapacity() != null ? m.getCrewCount() + "/" + m.getSpacecraftCapacity() : String.valueOf(m.getCrewCount());
        heroMetaRight.setText("TARGET  " + (m.getPlanetName() != null ? m.getPlanetName().toUpperCase() : "DEEP SPACE")
                + "\nLAUNCH  " + DateUtil.formatDate(m.getLaunchDate())
                + "\nCREW    " + cap);

        calloutCode.setText(m.getMissionCode());
        calloutDetails.setText("Target: " + (m.getPlanetName() != null ? m.getPlanetName() : "—")
                + "\nPriority: " + (m.getPriority() != null ? m.getPriority().label() : "—")
                + "\nCraft: " + (m.getSpacecraftName() != null ? m.getSpacecraftName() : "TBD"));

        renderStepper(m.getMissionStatus());

        String p = m.getPlanetName() == null ? "" : m.getPlanetName().toLowerCase();
        if (p.contains("earth")) currentGlobeImage = ImageCatalog.load("earth_orbit.jpg");
        else if (p.contains("mars")) currentGlobeImage = ImageCatalog.load("mars.jpg");
        else if (p.contains("saturn") || p.contains("titan")) currentGlobeImage = ImageCatalog.load("saturn_backlit.jpg");
        else if (p.contains("moon")) currentGlobeImage = ImageCatalog.load("moon.jpg");
        else if (p.contains("jupiter") || p.contains("europa")) currentGlobeImage = ImageCatalog.load("jupiter.jpg");
        else currentGlobeImage = ImageCatalog.forPlanet(m.getPlanetName());

        if (globeView.getParent() instanceof StackPane sp) layoutGlobe(sp);
        if (animate) {
            FadeTransition ft = new FadeTransition(Duration.millis(260), globeView);
            ft.setFromValue(0.3); ft.setToValue(1.0); ft.play();
        }
    }

    private void layoutGlobe(StackPane viewport) {
        if (currentGlobeImage == null || viewport.getWidth() <= 0 || viewport.getHeight() <= 0) return;
        double w = viewport.getWidth();
        double h = viewport.getHeight();
        globeView.setImage(currentGlobeImage);
        globeView.setViewport(null);
        globeView.setPreserveRatio(true);
        double size = Math.min(w * 0.56, h * 0.88);
        globeView.setFitHeight(size);
        globeView.setFitWidth(0);
        double imgRatio = currentGlobeImage.getWidth() / currentGlobeImage.getHeight();
        double renderedW = size * imgRatio;
        globeView.relocate((w - renderedW) * 0.54, (h - size) * 0.50);
        if (imgRatio < 1.18) {
            globeView.setClip(new Circle(renderedW / 2.0, size / 2.0, Math.min(renderedW, size) * 0.46));
        } else {
            globeView.setClip(null);
        }

        orbitCanvas.setWidth(w);
        orbitCanvas.setHeight(h);
        orbitCanvas.relocate(0, 0);
    }

    /** Draws glowing cyan orbital trajectory ellipses + moving satellite marker over the globe. */
    private void drawOrbitRing() {
        double w = orbitCanvas.getWidth();
        double h = orbitCanvas.getHeight();
        if (w <= 0 || h <= 0) return;
        GraphicsContext gc = orbitCanvas.getGraphicsContext2D();
        gc.clearRect(0, 0, w, h);

        double cx = w * 0.54;
        double cy = h * 0.50;
        double rx = Math.min(w * 0.30, h * 0.52);
        double ry = rx * 0.38;

        gc.save();
        gc.translate(cx, cy);
        gc.rotate(-22);

        // Outer subtle orbit track
        gc.setStroke(Color.rgb(43, 200, 255, 0.42));
        gc.setLineWidth(1.4);
        gc.strokeOval(-rx, -ry, rx * 2, ry * 2);

        // Secondary inclined track
        gc.rotate(38);
        gc.setStroke(Color.rgb(42, 214, 148, 0.25));
        gc.setLineWidth(1.0);
        gc.strokeOval(-rx * 0.92, -ry * 0.92, rx * 1.84, ry * 1.84);

        // Animated satellite marker on primary track
        gc.rotate(-38);
        double sx = Math.cos(orbitAngle) * rx;
        double sy = Math.sin(orbitAngle) * ry;
        gc.setFill(Color.rgb(43, 200, 255, 0.28));
        gc.fillOval(sx - 9, sy - 9, 18, 18);
        gc.setFill(Color.web("#2BC8FF"));
        gc.fillOval(sx - 3.5, sy - 3.5, 7, 7);
        gc.restore();
    }

    private void startAnimations() {
        tickTimer = new Timeline(new KeyFrame(Duration.millis(800), e -> {
            orbitAngle = (orbitAngle + 0.06) % (Math.PI * 2);
            drawOrbitRing();
            updateCountdown();
            if (rng.nextInt(3) == 0) {
                signalValLbl.setText(String.format("%.1f dBHz", 44.5 + rng.nextDouble() * 1.8));
                rateValLbl.setText(String.format("%.1f Mbps", 13.4 + rng.nextDouble() * 1.6));
                if ("Telemetry".equals(activeTelemetryTab)) renderTelemetryGrid();
            }
        }));
        tickTimer.setCycleCount(Timeline.INDEFINITE);
        tickTimer.play();
    }

    private void updateCountdown() {
        if (nextLaunchMission == null || nextLaunchMission.getLaunchDate() == null) {
            nextCountdownLbl.setText("NO SCHEDULED LAUNCH");
            return;
        }
        nextCountdownLbl.setText(DateUtil.countdown(LocalDateTime.now(), nextLaunchMission.getLaunchDate().atTime(8, 0)));
    }

    public void refresh() {
        AsyncRunner.run(() -> {
            DashboardService.DashboardSnapshot snap = ctx.services().dashboard().loadSnapshot();
            Optional<NasaApodEntry> apod = ctx.services().apod().getLatestCached();
            Optional<Path> apodPath = apod.flatMap(e -> ctx.services().apod().ensureLocalImage(e));
            List<NasaPlanetaryPosition> positions = ctx.services().horizons().getCachedPositions();
            List<NasaAsteroid> asteroids = ctx.services().neoWs().getCachedApproaches(8);
            return new Object[]{snap, apod, apodPath, positions, asteroids};
        }, res -> {
            DashboardService.DashboardSnapshot snap = (DashboardService.DashboardSnapshot) res[0];
            @SuppressWarnings("unchecked") Optional<NasaApodEntry> apod = (Optional<NasaApodEntry>) res[1];
            @SuppressWarnings("unchecked") Optional<Path> apodPath = (Optional<Path>) res[2];
            @SuppressWarnings("unchecked") List<NasaPlanetaryPosition> positions = (List<NasaPlanetaryPosition>) res[3];
            @SuppressWarnings("unchecked") List<NasaAsteroid> asteroids = (List<NasaAsteroid>) res[4];
            applySnapshot(snap, apod.orElse(null), apodPath.orElse(null), positions, asteroids);
        }, err -> ctx.toastError("Dashboard error: " + AlertUtil.friendlyMessage(err)));
    }

    private void applySnapshot(DashboardService.DashboardSnapshot snap,
                               NasaApodEntry apod, Path apodPath,
                               List<NasaPlanetaryPosition> positions,
                               List<NasaAsteroid> asteroids) {
        this.activeMissions = snap.activeMissionList();
        this.horizonsPositions = positions;
        this.neos = asteroids;
        this.nextLaunchMission = snap.nextLaunch();

        kpiMissions.setText(String.valueOf(snap.totalMissions()));
        kpiActive.setText(String.valueOf(snap.activeMissions()));
        kpiCrew.setText(snap.availableAstronauts() + "/" + snap.totalAstronauts());
        kpiFleet.setText(snap.operationalSpacecraft() + "/" + snap.totalSpacecraft());

        if (nextLaunchMission != null) {
            nextMissionLbl.setText(nextLaunchMission.getMissionCode() + " · " + nextLaunchMission.getMissionName());
            nextDateLbl.setText("Launch " + DateUtil.formatDate(nextLaunchMission.getLaunchDate()) + " · " + nextLaunchMission.getPlanetName());
            updateCountdown();
        }

        if (!positions.isEmpty()) {
            NasaPlanetaryPosition marsOrFirst = positions.stream()
                    .filter(p -> "Mars".equalsIgnoreCase(p.bodyName())).findFirst().orElse(positions.get(0));
            horizonsTrackLbl.setText(marsOrFirst.bodyName() + "  (" + DateUtil.formatDate(marsOrFirst.observationDate()) + ")\n"
                    + "R.A. " + marsOrFirst.rightAscension() + "\n"
                    + "DEC  " + marsOrFirst.declination() + "\n"
                    + "Dist " + String.format("%.4f AU", marsOrFirst.distanceAu().doubleValue()));
            nasaLinkBadge.setText("ONLINE");
        }

        if (apod != null) {
            apodTitleLbl.setText(apod.title());
            apodMetaLbl.setText("Captured " + DateUtil.formatDate(apod.apodDate()) + " · " + apod.dataSource());
            if (apodPath != null) {
                Image img = new Image(apodPath.toUri().toString(), false);
                ImageCatalog.applyCover(apodView, img, 400, 192);
            }
        }

        heroIndex = 0;
        renderHeroMission(false);
        renderTableRows();

        recentEventsBox.getChildren().clear();
        List<MissionLog> logs = snap.recentLogs();
        for (int i = 0; i < Math.min(3, logs.size()); i++) {
            MissionLog l = logs.get(i);
            HBox row = new HBox(8);
            row.setAlignment(Pos.CENTER_LEFT);
            Label ts = new Label(DateUtil.formatTime(l.getLogDate()));
            ts.getStyleClass().add("mono-sm");
            ts.setMinWidth(46);
            Label msg = new Label(l.getMissionCode() + " — " + l.getTitle());
            msg.setStyle("-fx-font-size: 11.5px; -fx-text-fill: #C7DBF2;");
            HBox.setHgrow(msg, Priority.ALWAYS);
            row.getChildren().addAll(ts, msg);
            recentEventsBox.getChildren().add(row);
        }

        ctx.refreshAlertBadge();
    }
}
