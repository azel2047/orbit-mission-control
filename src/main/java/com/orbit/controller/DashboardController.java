package com.orbit.controller;

import com.orbit.model.Mission;
import com.orbit.model.MissionLog;
import com.orbit.model.MissionStatus;
import com.orbit.model.external.NasaApodEntry;
import com.orbit.model.external.NasaAsteroid;
import com.orbit.model.external.NasaPlanetaryPosition;
import com.orbit.service.DashboardService;
import com.orbit.ui.component.MissionStatusIndicator;
import com.orbit.ui.component.Planet3DViewport;
import com.orbit.util.AlertUtil;
import com.orbit.util.AsyncRunner;
import com.orbit.util.DateUtil;
import com.orbit.util.FormatUtil;
import com.orbit.util.ImageCatalog;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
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
 * Mission Control Dashboard featuring:
 *  - Interactive JavaFX 3D Planet & Orbiting Spacecraft viewport (drag to rotate 360°, scroll to zoom)
 *  - Dynamic JPL Horizons live ephemeris matching the active planet
 *  - Zero-clipping layout calibrated for 1280x800, 1440x900, and larger desktop screens
 *  - Real NASA APOD, NASA NeoWs, and JPL Horizons data clearly separated from simulated vehicle telemetry
 */
public class DashboardController {

    private final AppContext ctx;
    private final ScrollPane root = new ScrollPane();
    private final VBox page = new VBox(12);

    // 3D Orbital Viewport
    private final Planet3DViewport planet3D = new Planet3DViewport();
    private final Label heroCodeLbl = new Label("ARES-01");
    private final HBox heroBadgeHost = new HBox();
    private final Label heroSubLbl = new Label("Mars Exploration · Kepler Voyager");
    private final Label heroMetaRight = new Label("");
    private final Label calloutCode = new Label("ARES-01");
    private final Label calloutDetails = new Label("");

    private final Label nextMissionLbl = new Label("—");
    private final Label nextDateLbl = new Label("—");
    private final Label nextCountdownLbl = new Label("—");
    private final Label horizonsTrackLbl = new Label("Syncing JPL Horizons…");

    // Telemetry & Comms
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
    private final StackPane apodFrame = new StackPane();
    private final ImageView apodView = new ImageView();
    private Image currentApodImage;
    private final Label apodTitleLbl = new Label("Loading NASA APOD…");
    private final Label apodMetaLbl = new Label("science.nasa.gov/wp-json/wp/v2/apod-basic");

    // Bottom-right Mission Status Stepper & Recent Events
    private final HBox stepperBox = new HBox(0);
    private final VBox payloadsBox = new VBox(5);
    private final VBox recentEventsBox = new VBox(5);

    private List<Mission> activeMissions = new ArrayList<>();
    private List<NasaPlanetaryPosition> horizonsPositions = List.of();
    private List<NasaAsteroid> neos = List.of();
    private Mission nextLaunchMission;
    private int heroIndex = 0;

    private Timeline tickTimer;
    private final Random rng = new Random(7);

    public DashboardController(AppContext ctx) {
        this.ctx = ctx;
        buildLayout();
        startTickTimer();
        refresh();
    }

    public Node getView() { return root; }

    public void dispose() {
        planet3D.dispose();
        if (tickTimer != null) tickTimer.stop();
    }

    private void buildLayout() {
        root.setFitToWidth(true);
        root.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        root.setContent(page);
        page.setPadding(new Insets(12, 16, 18, 16));
        page.getStyleClass().add("orbit-shell");

        // ---- TOP ROW: 63% 3D Orbital Viewport | 37% Telemetry & Comms ----
        GridPane topRow = new GridPane();
        topRow.setHgap(12);
        ColumnConstraints tc1 = new ColumnConstraints(); tc1.setPercentWidth(63); tc1.setHgrow(Priority.ALWAYS);
        ColumnConstraints tc2 = new ColumnConstraints(); tc2.setPercentWidth(37); tc2.setHgrow(Priority.ALWAYS);
        topRow.getColumnConstraints().addAll(tc1, tc2);

        topRow.add(buildOrbitalViewportCard(), 0, 0);
        topRow.add(buildTelemetryAndCommsColumn(), 1, 0);

        // ---- BOTTOM ROW: 3 Balanced Cards --------------------------------
        GridPane bottomRow = new GridPane();
        bottomRow.setHgap(12);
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
        javafx.application.Platform.runLater(() -> root.setVvalue(0));
    }

    private VBox buildOrbitalViewportCard() {
        VBox card = new VBox(0);
        card.getStyleClass().add("orbit-card");
        card.setMinWidth(0);
        card.setPrefHeight(418);

        // Header bar inside 3D card
        HBox header = new HBox(10);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(12, 16, 8, 16));
        header.setStyle("-fx-border-color: transparent transparent #151F2E transparent; -fx-border-width: 0 0 1 0;");

        VBox titleBox = new VBox(2);
        HBox codeRow = new HBox(8);
        codeRow.setAlignment(Pos.CENTER_LEFT);
        heroCodeLbl.setStyle("-fx-font-size: 16.5px; -fx-font-weight: 600; -fx-text-fill: #EEF3F8;");
        codeRow.getChildren().addAll(heroCodeLbl, heroBadgeHost);
        heroSubLbl.getStyleClass().add("text-secondary");
        heroSubLbl.setStyle("-fx-font-size: 11px;");
        titleBox.getChildren().addAll(codeRow, heroSubLbl);

        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        heroMetaRight.getStyleClass().add("mono-sm");
        heroMetaRight.setStyle("-fx-font-size: 10px; -fx-text-alignment: RIGHT;");
        header.getChildren().addAll(titleBox, sp, heroMetaRight);

        // Real Interactive 3D Viewport + Minimal Floating HUD
        StackPane viewport = new StackPane();
        viewport.setMinSize(0, 340);
        viewport.setPrefHeight(358);
        VBox.setVgrow(viewport, Priority.ALWAYS);

        // Left floating HUD: Next Launch + Live JPL Horizons
        VBox leftHud = new VBox(8);
        leftHud.setMaxWidth(205);
        leftHud.setMaxHeight(Region.USE_PREF_SIZE);
        leftHud.setPickOnBounds(false);
        StackPane.setAlignment(leftHud, Pos.TOP_LEFT);
        StackPane.setMargin(leftHud, new Insets(10, 0, 0, 14));

        VBox passCard = new VBox(3);
        passCard.setPadding(new Insets(9, 11, 9, 11));
        passCard.getStyleClass().add("orbit-glass-overlay");
        Label pKicker = new Label("NEXT LAUNCH");
        pKicker.getStyleClass().add("kpi-label");
        nextMissionLbl.setStyle("-fx-font-size: 11.5px; -fx-font-weight: 600; -fx-text-fill: #EEF3F8;");
        nextDateLbl.getStyleClass().add("mono-sm");
        nextDateLbl.setStyle("-fx-font-size: 10px;");
        nextCountdownLbl.setStyle("-fx-font-family: 'JetBrains Mono'; -fx-font-size: 12px; -fx-text-fill: #38BDF8;");
        passCard.getChildren().addAll(pKicker, nextMissionLbl, nextDateLbl, nextCountdownLbl);
        passCard.setStyle(passCard.getStyle() + "; -fx-cursor: hand;");
        passCard.setOnMouseClicked(e -> { if (nextLaunchMission != null) ctx.openMission(nextLaunchMission); });

        VBox trackCard = new VBox(3);
        trackCard.setPadding(new Insets(9, 11, 9, 11));
        trackCard.getStyleClass().add("orbit-glass-overlay");
        Label tkLbl = new Label("JPL HORIZONS · LIVE");
        tkLbl.setStyle("-fx-font-family: 'JetBrains Mono'; -fx-font-size: 9.5px; -fx-text-fill: #38BDF8;");
        horizonsTrackLbl.getStyleClass().add("mono-sm");
        horizonsTrackLbl.setStyle("-fx-font-size: 10px; -fx-text-fill: #CBD5E1;");
        horizonsTrackLbl.setWrapText(true);
        trackCard.getChildren().addAll(tkLbl, horizonsTrackLbl);

        leftHud.getChildren().addAll(passCard, trackCard);

        // Right floating mission callout
        VBox callout = new VBox(3);
        callout.setMaxSize(170, Region.USE_PREF_SIZE);
        callout.setPadding(new Insets(8, 11, 8, 11));
        callout.getStyleClass().add("orbit-glass-overlay");
        calloutCode.setStyle("-fx-font-family: 'JetBrains Mono'; -fx-font-size: 11.5px; -fx-font-weight: 600; -fx-text-fill: #38BDF8;");
        calloutDetails.getStyleClass().add("mono-sm");
        calloutDetails.setStyle("-fx-font-size: 10px; -fx-text-fill: #CBD5E1;");
        callout.getChildren().addAll(calloutCode, calloutDetails);
        StackPane.setAlignment(callout, Pos.TOP_RIGHT);
        StackPane.setMargin(callout, new Insets(10, 14, 0, 0));

        // Bottom-left 3D interaction hint
        Label hint3D = new Label("3D INTERACTIVE · DRAG TO ORBIT · SCROLL TO ZOOM");
        hint3D.setStyle("-fx-font-family: 'JetBrains Mono'; -fx-font-size: 9px; -fx-text-fill: #64748B;");
        hint3D.setMouseTransparent(true);
        StackPane.setAlignment(hint3D, Pos.BOTTOM_LEFT);
        StackPane.setMargin(hint3D, new Insets(0, 0, 10, 14));

        // Bottom-right controls (zoom + / - / reset + cycle missions + inspect)
        HBox controls = new HBox(5);
        controls.setAlignment(Pos.CENTER_RIGHT);
        controls.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        Button zoomOut = smallBtn("−", () -> planet3D.zoomBy(-45));
        Button zoomIn = smallBtn("+", () -> planet3D.zoomBy(45));
        Button reset3d = smallBtn("3D", planet3D::resetView);
        Button prev = smallBtn("‹", () -> stepHero(-1));
        Button next = smallBtn("›", () -> stepHero(1));
        Button openBtn = new Button("Inspect");
        openBtn.getStyleClass().add("btn-primary");
        openBtn.setStyle("-fx-font-size: 11px; -fx-padding: 5 11 5 11;");
        openBtn.setOnAction(e -> {
            if (!activeMissions.isEmpty()) ctx.openMission(activeMissions.get(heroIndex));
        });
        controls.getChildren().addAll(zoomOut, zoomIn, reset3d, prev, next, openBtn);
        StackPane.setAlignment(controls, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(controls, new Insets(0, 14, 10, 0));

        viewport.getChildren().addAll(planet3D, leftHud, callout, hint3D, controls);
        card.getChildren().addAll(header, viewport);
        return card;
    }

    private Button smallBtn(String text, Runnable action) {
        Button b = new Button(text);
        b.getStyleClass().add("btn-outline");
        b.setStyle("-fx-font-size: 11px; -fx-padding: 4 8 4 8;");
        b.setMinWidth(Region.USE_PREF_SIZE);
        b.setOnAction(e -> action.run());
        return b;
    }

    private VBox buildTelemetryAndCommsColumn() {
        VBox col = new VBox(12);
        col.setMinWidth(0);

        // Card 1: Tabbed Telemetry
        VBox telCard = new VBox(8);
        telCard.getStyleClass().add("orbit-card");
        telCard.setPadding(new Insets(10, 14, 12, 14));
        VBox.setVgrow(telCard, Priority.ALWAYS);

        HBox tabBar = new HBox(4);
        tabBar.setAlignment(Pos.CENTER_LEFT);
        tabBar.setStyle("-fx-border-color: transparent transparent #151F2E transparent; -fx-border-width: 0 0 1 0;");
        Button t1 = makeCardTab("Telemetry");
        Button t2 = makeCardTab("Attitude");
        Button t3 = makeCardTab("Power");
        t1.getStyleClass().add("card-tab-active");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        Label simLbl = new Label("SIMULATED");
        simLbl.setStyle("-fx-font-family: 'JetBrains Mono'; -fx-font-size: 9px; -fx-text-fill: #64748B;");
        tabBar.getChildren().addAll(t1, t2, t3, sp, simLbl);

        t1.setOnAction(e -> selectTelemetryTab("Telemetry", t1, tabBar));
        t2.setOnAction(e -> selectTelemetryTab("Attitude", t2, tabBar));
        t3.setOnAction(e -> selectTelemetryTab("Power", t3, tabBar));

        telemetryGrid.setHgap(14);
        telemetryGrid.setVgap(8);
        ColumnConstraints g1 = new ColumnConstraints(); g1.setPercentWidth(50); g1.setHgrow(Priority.ALWAYS);
        ColumnConstraints g2 = new ColumnConstraints(); g2.setPercentWidth(50); g2.setHgrow(Priority.ALWAYS);
        telemetryGrid.getColumnConstraints().addAll(g1, g2);
        renderTelemetryGrid();

        telCard.getChildren().addAll(tabBar, telemetryGrid);

        // Card 2: Communication & NASA Link
        VBox commCard = new VBox(8);
        commCard.getStyleClass().add("orbit-card");
        commCard.setPadding(new Insets(12, 14, 12, 14));

        HBox cHead = new HBox(8);
        cHead.setAlignment(Pos.CENTER_LEFT);
        Label cTitle = new Label("Communication & Data Links");
        cTitle.getStyleClass().add("editorial-h2");
        cTitle.setStyle("-fx-font-size: 13.5px;");
        cHead.getChildren().add(cTitle);

        nasaLinkBadge.getStyleClass().addAll("badge", "badge-live");
        nasaLinkBadge.setMinWidth(Region.USE_PREF_SIZE);
        commCard.getChildren().addAll(
                cHead,
                commRow("Uplink (X-band)", "8.402 GHz", new MissionStatusIndicator("LOCKED", "badge-live")),
                commRow("Downlink (X-band)", "8.255 GHz", new MissionStatusIndicator("LOCKED", "badge-live")),
                commRow("Signal Strength", signalValLbl, null),
                commRow("Data Rate", rateValLbl, null),
                new Separator(),
                commRow("NASA / JPL APIs", "5 Live Feeds", nasaLinkBadge)
        );

        col.getChildren().addAll(telCard, commCard);
        return col;
    }

    private HBox commRow(String label, Object valueOrNode, Node trailingBadge) {
        HBox row = new HBox(8);
        row.setAlignment(Pos.CENTER_LEFT);
        Label l = new Label(label);
        l.getStyleClass().add("text-secondary");
        l.setStyle("-fx-font-size: 11.5px;");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        Node valNode;
        if (valueOrNode instanceof Node n) {
            n.getStyleClass().add("mono");
            n.setStyle("-fx-font-size: 11.5px;");
            valNode = n;
        } else {
            Label v = new Label(String.valueOf(valueOrNode));
            v.getStyleClass().add("mono");
            v.setStyle("-fx-font-size: 11.5px;");
            valNode = v;
        }
        row.getChildren().addAll(l, sp, valNode);
        if (trailingBadge != null) row.getChildren().add(trailingBadge);
        return row;
    }

    private VBox buildEphemerisTableCard() {
        VBox card = new VBox(8);
        card.getStyleClass().add("orbit-card");
        card.setPadding(new Insets(10, 14, 12, 14));
        card.setMinWidth(0);

        HBox tabBar = new HBox(4);
        tabBar.setAlignment(Pos.CENTER_LEFT);
        tabBar.setStyle("-fx-border-color: transparent transparent #151F2E transparent; -fx-border-width: 0 0 1 0;");
        Button t1 = makeCardTab("Horizons");
        Button t2 = makeCardTab("NeoWs");
        Button t3 = makeCardTab("Missions");
        t1.getStyleClass().add("card-tab-active");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        Button viewAll = new Button("All →");
        viewAll.setMinWidth(Region.USE_PREF_SIZE);
        viewAll.getStyleClass().add("btn-ghost");
        viewAll.setStyle("-fx-font-size: 11px; -fx-text-fill: #38BDF8;");
        viewAll.setOnAction(e -> ctx.navigate("Missions".equals(activeTableTab) ? "missions" : "live"));
        tabBar.getChildren().addAll(t1, t2, t3, sp, viewAll);

        t1.setOnAction(e -> { setCardTabActive(t1, tabBar); activeTableTab = "Horizons"; renderTableRows(); });
        t2.setOnAction(e -> { setCardTabActive(t2, tabBar); activeTableTab = "NeoWs"; renderTableRows(); });
        t3.setOnAction(e -> { setCardTabActive(t3, tabBar); activeTableTab = "Missions"; renderTableRows(); });

        tableRowsBox.setMinHeight(168);

        HBox footer = new HBox(12);
        footer.setPadding(new Insets(8, 0, 0, 0));
        footer.setStyle("-fx-border-color: #151F2E transparent transparent transparent; -fx-border-width: 1 0 0 0;");
        footer.getChildren().addAll(
                miniKpi("MISSIONS", kpiMissions),
                miniKpi("ACTIVE", kpiActive),
                miniKpi("CREW", kpiCrew),
                miniKpi("FLEET", kpiFleet)
        );

        card.getChildren().addAll(tabBar, tableRowsBox, footer);
        return card;
    }

    private VBox miniKpi(String lbl, Label val) {
        VBox b = new VBox(1);
        HBox.setHgrow(b, Priority.ALWAYS);
        Label l = new Label(lbl); l.getStyleClass().add("kpi-label");
        val.getStyleClass().add("kpi-value");
        val.setStyle("-fx-font-size: 15px;");
        b.getChildren().addAll(l, val);
        return b;
    }

    private VBox buildLiveImageryCard() {
        VBox card = new VBox(8);
        card.getStyleClass().add("orbit-card");
        card.setPadding(new Insets(10, 14, 12, 14));
        card.setMinWidth(0);

        HBox head = new HBox(8);
        head.setAlignment(Pos.CENTER_LEFT);
        head.setStyle("-fx-border-color: transparent transparent #151F2E transparent; -fx-border-width: 0 0 1 0; -fx-padding: 0 0 6 0;");
        Label title = new Label("NASA APOD · Live Imagery");
        title.getStyleClass().add("editorial-h2");
        title.setStyle("-fx-font-size: 13.5px;");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        Label realLbl = new Label("LIVE NASA");
        realLbl.setStyle("-fx-font-family: 'JetBrains Mono'; -fx-font-size: 9.5px; -fx-text-fill: #38BDF8;");
        head.getChildren().addAll(title, sp, realLbl);

        // Edge-to-edge clipped APOD frame (zero black bars, zero clipping!)
        apodFrame.setMinSize(0, 178);
        apodFrame.setPrefHeight(186);
        apodFrame.setMaxHeight(196);
        apodFrame.setStyle("-fx-background-color: #070B12;");
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(apodFrame.widthProperty());
        clip.heightProperty().bind(apodFrame.heightProperty());
        clip.setArcWidth(6); clip.setArcHeight(6);
        apodFrame.setClip(clip);

        apodView.setManaged(false);
        apodView.setSmooth(true);
        apodView.setPreserveRatio(false);
        apodView.fitWidthProperty().bind(apodFrame.widthProperty());
        apodView.fitHeightProperty().bind(apodFrame.heightProperty());
        currentApodImage = ImageCatalog.load("nebula_carina.jpg");
        apodFrame.widthProperty().addListener((o, a, b) -> ImageCatalog.applyCover(apodView, currentApodImage, apodFrame.getWidth(), apodFrame.getHeight()));
        apodFrame.heightProperty().addListener((o, a, b) -> ImageCatalog.applyCover(apodView, currentApodImage, apodFrame.getWidth(), apodFrame.getHeight()));
        apodFrame.getChildren().add(apodView);

        HBox foot = new HBox(8);
        foot.setAlignment(Pos.CENTER_LEFT);
        VBox meta = new VBox(1);
        meta.setMinWidth(0);
        HBox.setHgrow(meta, Priority.ALWAYS);
        apodTitleLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: 500; -fx-text-fill: #EEF3F8;");
        apodMetaLbl.getStyleClass().add("mono-sm");
        apodMetaLbl.setStyle("-fx-font-size: 10px;");
        meta.getChildren().addAll(apodTitleLbl, apodMetaLbl);

        Button openLive = new Button("Open ↗");
        openLive.setMinWidth(Region.USE_PREF_SIZE);
        openLive.getStyleClass().add("btn-outline");
        openLive.setStyle("-fx-font-size: 11px; -fx-padding: 4 10 4 10;");
        openLive.setOnAction(e -> ctx.navigate("live"));
        foot.getChildren().addAll(meta, openLive);

        card.getChildren().addAll(head, apodFrame, foot);
        return card;
    }

    private VBox buildMissionStatusAndEventsCard() {
        VBox card = new VBox(10);
        card.getStyleClass().add("orbit-card");
        card.setPadding(new Insets(10, 14, 12, 14));
        card.setMinWidth(0);

        Label title = new Label("Mission Status");
        title.getStyleClass().add("editorial-h2");
        title.setStyle("-fx-font-size: 13.5px;");

        stepperBox.setAlignment(Pos.CENTER);
        stepperBox.setPadding(new Insets(2, 4, 2, 4));
        renderStepper(MissionStatus.IN_PROGRESS);

        Label payKicker = new Label("SYSTEMS & PAYLOADS");
        payKicker.getStyleClass().add("kpi-label");

        payloadsBox.getChildren().addAll(
                payloadRow("Optical Navigation & Imaging", "Active downlink", true),
                payloadRow("Deep Space X-Band Transponder", "Nominal lock", true),
                payloadRow("Subsurface Radar Array", "Standby", false)
        );

        HBox evHead = new HBox(8);
        evHead.setAlignment(Pos.CENTER_LEFT);
        Label evLbl = new Label("Recent Events");
        evLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: 600; -fx-text-fill: #EEF3F8;");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        Button allLogs = new Button("All →");
        allLogs.setMinWidth(Region.USE_PREF_SIZE);
        allLogs.getStyleClass().add("btn-ghost");
        allLogs.setStyle("-fx-font-size: 11px; -fx-text-fill: #38BDF8;");
        allLogs.setOnAction(e -> ctx.navigate("logs"));
        evHead.getChildren().addAll(evLbl, sp, allLogs);

        card.getChildren().addAll(title, stepperBox, new Separator(), payKicker, payloadsBox, new Separator(), evHead, recentEventsBox);
        return card;
    }

    private HBox payloadRow(String name, String desc, boolean active) {
        HBox row = new HBox(8);
        row.setAlignment(Pos.CENTER_LEFT);
        VBox left = new VBox(0);
        left.setMinWidth(0);
        HBox.setHgrow(left, Priority.ALWAYS);
        Label n = new Label(name); n.setStyle("-fx-font-size: 11.5px; -fx-text-fill: #EEF3F8;");
        Label d = new Label(desc); d.setStyle("-fx-font-size: 10px; -fx-text-fill: #64748B;");
        left.getChildren().addAll(n, d);
        MissionStatusIndicator st = new MissionStatusIndicator(active ? "ACTIVE" : "STANDBY", active ? "badge-live" : "badge-muted");
        st.setMinWidth(Region.USE_PREF_SIZE);
        row.getChildren().addAll(left, st);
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
            VBox step = new VBox(3);
            step.setAlignment(Pos.CENTER);
            Circle c = new Circle(7.5, done ? Color.web("#38BDF8") : Color.web("#141E2E"));
            c.setStroke(done ? Color.web("#22C55E") : Color.web("#26364F"));
            c.setStrokeWidth(1.4);
            Label l = new Label(labels[i]);
            l.setStyle("-fx-font-size: 10px; -fx-text-fill: " + (done ? "#EEF3F8" : "#52637A") + ";");
            step.getChildren().addAll(c, l);
            stepperBox.getChildren().add(step);
            if (i < labels.length - 1) {
                Region line = new Region();
                line.setPrefHeight(1.8);
                line.setMaxHeight(1.8);
                line.setStyle("-fx-background-color: " + (i < activeIdx ? "#38BDF8" : "#1C293D") + ";");
                HBox.setHgrow(line, Priority.ALWAYS);
                HBox.setMargin(line, new Insets(0, 6, 14, 6));
                stepperBox.getChildren().add(line);
            }
        }
    }

    private Button makeCardTab(String text) {
        Button b = new Button(text);
        b.getStyleClass().add("card-tab");
        b.setMinWidth(Region.USE_PREF_SIZE);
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
            addTelRow(0, 0, "Distance", "142.8M km");
            addTelRow(0, 1, "Velocity", String.format("%.2f km/s", 24.12 + jitter));
            addTelRow(0, 2, "Inclination", "98.7°");
            addTelRow(0, 3, "Eccentricity", "0.0012");
            addTelRow(0, 4, "Period", "94.7 min");
            addTelRow(0, 5, "Core Temp", String.format("%.1f °C", 21.4 + jitter * 5));
            addTelRow(1, 0, "Roll (ECI)", String.format("%+.2f°", 0.12 + jitter));
            addTelRow(1, 1, "Pitch (ECI)", String.format("%+.2f°", -0.06 + jitter));
            addTelRow(1, 2, "Yaw (ECI)", String.format("%+.2f°", 0.03 + jitter));
            addTelRow(1, 3, "Solar Array", "98%");
            addTelRow(1, 4, "Battery", "86%");
            addTelRow(1, 5, "Bus Volt", "28.4 V");
        } else if ("Attitude".equals(activeTelemetryTab)) {
            addTelRow(0, 0, "Roll (ECI)", "0.12°");
            addTelRow(0, 1, "Pitch (ECI)", "-0.06°");
            addTelRow(0, 2, "Yaw (ECI)", "0.03°");
            addTelRow(0, 3, "Mode", "NADIR");
            addTelRow(1, 0, "Roll Rate", "0.0002 °/s");
            addTelRow(1, 1, "Pitch Rate", "-0.0001 °/s");
            addTelRow(1, 2, "Yaw Rate", "0.0003 °/s");
            addTelRow(1, 3, "Wheels", "NOMINAL");
        } else {
            addTelRow(0, 0, "Solar Array", "98%");
            addTelRow(0, 1, "Battery", "86%");
            addTelRow(0, 2, "Bus Volt", "28.4 V");
            addTelRow(0, 3, "Bus Amp", "4.2 A");
            addTelRow(1, 0, "Output", "4.82 kW");
            addTelRow(1, 1, "Batt Temp", "18.6 °C");
            addTelRow(1, 2, "Thermal", "NOMINAL");
            addTelRow(1, 3, "Margin", "42 min");
        }
    }

    private void addTelRow(int col, int row, String label, String value) {
        HBox cell = new HBox(6);
        cell.setAlignment(Pos.CENTER_LEFT);
        Label l = new Label(label);
        l.getStyleClass().add("text-secondary");
        l.setStyle("-fx-font-size: 11px;");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        Label v = new Label(value);
        v.getStyleClass().add("mono");
        v.setStyle("-fx-font-size: 11.5px;");
        v.setMinWidth(Region.USE_PREF_SIZE);
        cell.getChildren().addAll(l, sp, v);
        telemetryGrid.add(cell, col, row);
    }

    private void renderTableRows() {
        tableRowsBox.getChildren().clear();
        if ("Horizons".equals(activeTableTab)) {
            if (horizonsPositions.isEmpty()) {
                Label empty = new Label("Syncing live positions from JPL Horizons…");
                empty.getStyleClass().add("text-muted");
                tableRowsBox.getChildren().add(empty);
                return;
            }
            for (int i = 0; i < Math.min(5, horizonsPositions.size()); i++) {
                NasaPlanetaryPosition p = horizonsPositions.get(i);
                String au = p.distanceAu() != null ? String.format("%.3f AU", p.distanceAu().doubleValue()) : "—";
                String rate = p.rangeRateKps() != null ? String.format("%+.1f km/s", p.rangeRateKps().doubleValue()) : "—";
                tableRowsBox.getChildren().add(compactRow(p.bodyName(), au, rate, null, () -> {
                    planet3D.setPlanet(p.bodyName());
                    updateHorizonsOverlay(p.bodyName());
                }));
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
                        a.potentiallyHazardous() ? new MissionStatusIndicator("PHA", "badge-danger") : null,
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
        HBox r = new HBox(8);
        r.setAlignment(Pos.CENTER_LEFT);
        r.getStyleClass().add("mission-row");
        r.setStyle("-fx-padding: 6 6 6 6;");
        Label l1 = new Label(c1);
        l1.setStyle("-fx-font-size: 12px; -fx-font-weight: 500; -fx-text-fill: #EEF3F8;");
        l1.setMinWidth(68);
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        Label l2 = new Label(c2 != null ? c2 : "—");
        l2.getStyleClass().add("mono-sm");
        l2.setMinWidth(Region.USE_PREF_SIZE);
        Label l3 = new Label(c3 != null ? c3 : "—");
        l3.getStyleClass().add("mono-sm");
        l3.setStyle("-fx-text-fill: #38BDF8;");
        l3.setMinWidth(Region.USE_PREF_SIZE);
        r.getChildren().addAll(l1, sp, l2, l3);
        if (badge != null) r.getChildren().add(badge);
        if (onClick != null) r.setOnMouseClicked(e -> onClick.run());
        return r;
    }

    private void stepHero(int delta) {
        if (activeMissions.isEmpty()) return;
        heroIndex = (heroIndex + delta + activeMissions.size()) % activeMissions.size();
        renderHeroMission();
    }

    private void renderHeroMission() {
        if (activeMissions.isEmpty()) return;
        Mission m = activeMissions.get(heroIndex);
        heroCodeLbl.setText(m.getMissionCode());
        heroBadgeHost.getChildren().setAll(MissionStatusIndicator.of(m.getMissionStatus()));
        heroSubLbl.setText(m.getMissionName() + " · " + (m.getSpacecraftName() != null ? m.getSpacecraftName() : "Unassigned"));
        String cap = m.getSpacecraftCapacity() != null ? m.getCrewCount() + "/" + m.getSpacecraftCapacity() : String.valueOf(m.getCrewCount());
        heroMetaRight.setText("TARGET " + (m.getPlanetName() != null ? m.getPlanetName().toUpperCase() : "DEEP SPACE")
                + "  ·  LAUNCH " + DateUtil.formatDate(m.getLaunchDate()) + "  ·  CREW " + cap);

        calloutCode.setText(m.getMissionCode());
        calloutDetails.setText("Target: " + (m.getPlanetName() != null ? m.getPlanetName() : "—")
                + "\nPriority: " + (m.getPriority() != null ? m.getPriority().label() : "—")
                + "\nCraft: " + (m.getSpacecraftName() != null ? m.getSpacecraftName() : "TBD"));

        renderStepper(m.getMissionStatus());
        planet3D.setPlanet(m.getPlanetName());
        updateHorizonsOverlay(m.getPlanetName());
    }

    /** Dynamically matches the JPL Horizons HUD overlay to the currently selected planet. */
    private void updateHorizonsOverlay(String targetPlanet) {
        if (horizonsPositions.isEmpty()) return;
        NasaPlanetaryPosition match = horizonsPositions.stream()
                .filter(p -> targetPlanet != null && p.bodyName().equalsIgnoreCase(targetPlanet))
                .findFirst()
                .orElse(horizonsPositions.stream()
                        .filter(p -> "Mars".equalsIgnoreCase(p.bodyName()))
                        .findFirst().orElse(horizonsPositions.get(0)));
        horizonsTrackLbl.setText(match.bodyName() + " (" + DateUtil.formatDate(match.observationDate()) + ")\n"
                + "R.A. " + match.rightAscension() + "\n"
                + "DEC  " + match.declination() + "\n"
                + "Dist " + String.format("%.4f AU", match.distanceAu().doubleValue())
                + (match.rangeRateKps() != null ? String.format(" (%+.1f km/s)", match.rangeRateKps().doubleValue()) : ""));
    }

    private void startTickTimer() {
        tickTimer = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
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
            nextDateLbl.setText(DateUtil.formatDate(nextLaunchMission.getLaunchDate()) + " · " + nextLaunchMission.getPlanetName());
            updateCountdown();
        }

        if (!positions.isEmpty()) nasaLinkBadge.setText("ONLINE");

        if (apod != null) {
            apodTitleLbl.setText(apod.title());
            apodMetaLbl.setText(DateUtil.formatDate(apod.apodDate()) + " · NASA APOD (science.nasa.gov)");
            if (apodPath != null) {
                currentApodImage = new Image(apodPath.toUri().toString(), false);
                ImageCatalog.applyCover(apodView, currentApodImage, apodFrame.getWidth(), apodFrame.getHeight());
            }
        }

        heroIndex = 0;
        renderHeroMission();
        renderTableRows();

        recentEventsBox.getChildren().clear();
        List<MissionLog> logs = snap.recentLogs();
        for (int i = 0; i < Math.min(3, logs.size()); i++) {
            MissionLog l = logs.get(i);
            HBox row = new HBox(8);
            row.setAlignment(Pos.CENTER_LEFT);
            Label ts = new Label(DateUtil.formatTime(l.getLogDate()));
            ts.getStyleClass().add("mono-sm");
            ts.setMinWidth(44);
            Label msg = new Label(l.getMissionCode() + " — " + l.getTitle());
            msg.setStyle("-fx-font-size: 11px; -fx-text-fill: #CBD5E1;");
            HBox.setHgrow(msg, Priority.ALWAYS);
            row.getChildren().addAll(ts, msg);
            recentEventsBox.getChildren().add(row);
        }

        ctx.refreshAlertBadge();
        root.setVvalue(0);
    }
}
