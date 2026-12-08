package com.orbit.controller;

import com.orbit.integration.jpl.HorizonsService;
import com.orbit.model.external.ExternalApiStatus;
import com.orbit.model.external.NasaApodEntry;
import com.orbit.model.external.NasaAsteroid;
import com.orbit.model.external.NasaExoplanet;
import com.orbit.model.external.NasaPlanetaryPosition;
import com.orbit.ui.component.DataTable;
import com.orbit.ui.component.LoadingSkeleton;
import com.orbit.ui.component.MissionStatusIndicator;
import com.orbit.ui.component.SectionHeader;
import com.orbit.util.AlertUtil;
import com.orbit.util.AsyncRunner;
import com.orbit.util.DateUtil;
import com.orbit.util.FormatUtil;
import com.orbit.util.ImageCatalog;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Dedicated Live Data Center displaying REAL astronomical data from NASA & JPL APIs
 * (APOD, NeoWs, JPL Horizons, JPL SBDB, Exoplanet Archive), API health/freshness status,
 * manual synchronization, historical APOD lookup, on-demand Horizons ephemeris & SBDB lookup.
 */
public class LiveDataCenterController {

    private final AppContext ctx;
    private final ScrollPane root = new ScrollPane();
    private final VBox page = new VBox(24);

    private final HBox apiStatusStrip = new HBox(12);
    private final Button syncAllBtn = new Button("↻ SYNC ALL NASA & JPL");
    private final ProgressIndicator syncSpinner = new ProgressIndicator();

    // APOD panel
    private final ImageView apodImage = ImageCatalog.coverView(ImageCatalog.load("nebula_carina.jpg"), 440, 260);
    private final Label apodTitle = new Label("Loading NASA APOD…");
    private final Label apodMeta = new Label("");
    private final Label apodDesc = new Label("");
    private final DatePicker apodDatePicker = new DatePicker(LocalDate.now());

    // Horizons panel
    private final DataTable<NasaPlanetaryPosition> horizonsTable = new DataTable<>("No JPL Horizons positions cached yet. Click Sync to calculate.");
    private final ComboBox<String> horizonsBodyPicker = new ComboBox<>();
    private final DatePicker horizonsDatePicker = new DatePicker(LocalDate.now());

    // NeoWs + SBDB panel
    private final DataTable<NasaAsteroid> asteroidTable = new DataTable<>("No Near-Earth Asteroids cached yet. Click Sync to retrieve.");
    private final TextField sbdbQueryField = new TextField();
    private final Label sbdbResultLabel = new Label("Search any asteroid or comet (e.g. 433, 101955, 99942, 1P) via JPL SBDB.");

    // Exoplanets panel
    private final DataTable<NasaExoplanet> exoplanetTable = new DataTable<>("No exoplanets cached yet. Click Sync to query Caltech/IPAC TAP.");

    public LiveDataCenterController(AppContext ctx) {
        this.ctx = ctx;
        buildUi();
        loadFromCacheAndMaybeSync();
    }

    public Node getView() { return root; }

    private void buildUi() {
        root.setFitToWidth(true);
        root.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        root.setContent(page);
        page.setPadding(new Insets(26, 28, 36, 28));
        page.getStyleClass().add("orbit-shell");

        syncSpinner.setPrefSize(18, 18);
        syncSpinner.setVisible(false);
        syncSpinner.setManaged(false);
        syncAllBtn.getStyleClass().add("btn-primary");
        syncAllBtn.setOnAction(e -> triggerSync(true));

        Label realBadge = new Label("REAL ASTRONOMICAL DATA · NASA & JPL");
        realBadge.getStyleClass().addAll("badge", "badge-cyan");

        SectionHeader header = new SectionHeader("EXTERNAL TELEMETRY & EPHEMERIDES",
                "Live Astronomical Data Center", realBadge, syncSpinner, syncAllBtn);

        // API Status Strip
        apiStatusStrip.setAlignment(Pos.CENTER_LEFT);
        VBox statusSection = new VBox(8);
        Label stKicker = new Label("EXTERNAL API HEALTH & CACHE FRESHNESS");
        stKicker.getStyleClass().add("kicker-muted");
        statusSection.getChildren().addAll(stKicker, apiStatusStrip);

        // 1. APOD Spotlight
        VBox apodSection = buildApodSection();

        // 2. JPL Horizons Planetary Positions
        VBox horizonsSection = buildHorizonsSection();

        // 3. NeoWs Near-Earth Asteroids & JPL SBDB Lookup
        VBox asteroidSection = buildAsteroidSection();

        // 4. NASA Exoplanet Archive
        VBox exoSection = buildExoplanetSection();

        page.getChildren().addAll(header, statusSection, apodSection, horizonsSection, asteroidSection, exoSection);
    }

    private VBox buildApodSection() {
        VBox box = new VBox(14);
        box.setPadding(new Insets(20));
        box.getStyleClass().add("orbit-surface");

        HBox top = new HBox(10);
        top.setAlignment(Pos.CENTER_LEFT);
        Label k = new Label("ASTRONOMY PICTURE OF THE DAY");
        k.getStyleClass().add("kicker");
        Label src = new Label("REAL · science.nasa.gov/wp-json/wp/v2/apod-basic");
        src.getStyleClass().addAll("badge", "badge-cyan");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);

        apodDatePicker.setPrefWidth(145);
        Button lookupBtn = new Button("Lookup Date");
        lookupBtn.getStyleClass().add("btn-outline");
        lookupBtn.setStyle("-fx-font-size: 11.5px; -fx-padding: 5 11 5 11;");
        lookupBtn.setOnAction(e -> lookupApodDate());
        top.getChildren().addAll(k, src, sp, apodDatePicker, lookupBtn);

        HBox content = new HBox(24);
        content.setAlignment(Pos.TOP_LEFT);
        VBox info = new VBox(8);
        HBox.setHgrow(info, Priority.ALWAYS);
        apodTitle.getStyleClass().add("editorial-h1");
        apodTitle.setWrapText(true);
        apodMeta.getStyleClass().add("mono-sm");
        apodDesc.getStyleClass().add("text-secondary");
        apodDesc.setWrapText(true);
        info.getChildren().addAll(apodTitle, apodMeta, apodDesc);

        content.getChildren().addAll(apodImage, info);
        box.getChildren().addAll(top, content);
        return box;
    }

    private VBox buildHorizonsSection() {
        VBox box = new VBox(12);
        box.setPadding(new Insets(20));
        box.getStyleClass().add("orbit-surface");

        HBox head = new HBox(10);
        head.setAlignment(Pos.CENTER_LEFT);
        Label k = new Label("CURRENT PLANETARY POSITIONS (GEOCENTRIC EPHEMERIDES)");
        k.getStyleClass().add("kicker");
        Label src = new Label("REAL · NASA JPL Horizons");
        src.getStyleClass().addAll("badge", "badge-cyan");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);

        HorizonsService.MAJOR_BODIES.forEach((code, name) -> horizonsBodyPicker.getItems().add(code + " — " + name));
        horizonsBodyPicker.getSelectionModel().select("499 — Mars");
        horizonsDatePicker.setPrefWidth(140);
        Button calcBtn = new Button("Compute Ephemeris");
        calcBtn.getStyleClass().add("btn-outline");
        calcBtn.setStyle("-fx-font-size: 11.5px; -fx-padding: 5 11 5 11;");
        calcBtn.setOnAction(e -> computeOnDemandEphemeris());
        head.getChildren().addAll(k, src, sp, horizonsBodyPicker, horizonsDatePicker, calcBtn);

        TableColumn<NasaPlanetaryPosition, String> bodyCol = new TableColumn<>("BODY");
        bodyCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().bodyName() + " (" + c.getValue().bodyCode() + ")"));
        TableColumn<NasaPlanetaryPosition, String> dateCol = new TableColumn<>("OBS. DATE (UT)");
        dateCol.setCellValueFactory(c -> new SimpleStringProperty(DateUtil.formatDate(c.getValue().observationDate())));
        TableColumn<NasaPlanetaryPosition, String> raCol = new TableColumn<>("R.A. (ICRF)");
        raCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().rightAscension()));
        TableColumn<NasaPlanetaryPosition, String> decCol = new TableColumn<>("DEC (ICRF)");
        decCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().declination()));
        TableColumn<NasaPlanetaryPosition, String> auCol = new TableColumn<>("DISTANCE (AU)");
        auCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().distanceAu() != null ? String.format("%.5f AU", c.getValue().distanceAu().doubleValue()) : "—"));
        TableColumn<NasaPlanetaryPosition, String> kmCol = new TableColumn<>("DISTANCE (KM)");
        kmCol.setCellValueFactory(c -> new SimpleStringProperty(FormatUtil.distanceKm(c.getValue().distanceKm())));
        TableColumn<NasaPlanetaryPosition, String> velCol = new TableColumn<>("RANGE RATE");
        velCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().rangeRateKps() != null ? String.format("%+.2f km/s", c.getValue().rangeRateKps().doubleValue()) : "—"));

        horizonsTable.addColumns(bodyCol, dateCol, raCol, decCol, auCol, kmCol, velCol);
        horizonsTable.setPrefHeight(270);
        box.getChildren().addAll(head, horizonsTable);
        return box;
    }

    private VBox buildAsteroidSection() {
        VBox box = new VBox(12);
        box.setPadding(new Insets(20));
        box.getStyleClass().add("orbit-surface");

        HBox head = new HBox(10);
        head.setAlignment(Pos.CENTER_LEFT);
        Label k = new Label("NEAR-EARTH ASTEROIDS & SMALL-BODY ORBITAL DATABASE");
        k.getStyleClass().add("kicker");
        Label src = new Label("REAL · NASA NeoWs + JPL SBDB");
        src.getStyleClass().addAll("badge", "badge-cyan");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);

        sbdbQueryField.setPromptText("SBDB lookup (e.g. 433, Apophis, 1P)");
        sbdbQueryField.setPrefWidth(220);
        Button sbdbBtn = new Button("Query JPL SBDB");
        sbdbBtn.getStyleClass().add("btn-outline");
        sbdbBtn.setStyle("-fx-font-size: 11.5px; -fx-padding: 5 11 5 11;");
        sbdbBtn.setOnAction(e -> querySbdb());
        head.getChildren().addAll(k, src, sp, sbdbQueryField, sbdbBtn);

        sbdbResultLabel.getStyleClass().add("mono-sm");
        sbdbResultLabel.setWrapText(true);

        TableColumn<NasaAsteroid, String> nameCol = new TableColumn<>("OBJECT");
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().name()));
        TableColumn<NasaAsteroid, String> dateCol = new TableColumn<>("APPROACH DATE");
        dateCol.setCellValueFactory(c -> new SimpleStringProperty(DateUtil.formatDate(c.getValue().closeApproachDate())));
        TableColumn<NasaAsteroid, String> diamCol = new TableColumn<>("EST. DIAMETER");
        diamCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().formattedDiameter()));
        TableColumn<NasaAsteroid, String> velCol = new TableColumn<>("REL. VELOCITY");
        velCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().relativeVelocityKps() != null ? String.format("%.2f km/s", c.getValue().relativeVelocityKps().doubleValue()) : "—"));
        TableColumn<NasaAsteroid, String> missCol = new TableColumn<>("MISS DISTANCE");
        missCol.setCellValueFactory(c -> new SimpleStringProperty(FormatUtil.distanceKm(c.getValue().missDistanceKm())));
        TableColumn<NasaAsteroid, String> orbitCol = new TableColumn<>("ORBIT CLASS");
        orbitCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().orbitClass() != null ? c.getValue().orbitClass() : "NEO"));
        TableColumn<NasaAsteroid, Boolean> phaCol = new TableColumn<>("HAZARD");
        phaCol.setCellValueFactory(c -> new javafx.beans.property.SimpleObjectProperty<>(c.getValue().potentiallyHazardous()));
        phaCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Boolean item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setGraphic(null); return; }
                setGraphic(new MissionStatusIndicator(item ? "HAZARDOUS" : "NOMINAL", item ? "badge-danger" : "badge-muted"));
            }
        });

        asteroidTable.addColumns(nameCol, dateCol, diamCol, velCol, missCol, orbitCol, phaCol);
        asteroidTable.setPrefHeight(270);
        box.getChildren().addAll(head, sbdbResultLabel, asteroidTable);
        return box;
    }

    private VBox buildExoplanetSection() {
        VBox box = new VBox(12);
        box.setPadding(new Insets(20));
        box.getStyleClass().add("orbit-surface");

        HBox head = new HBox(10);
        head.setAlignment(Pos.CENTER_LEFT);
        Label k = new Label("CONFIRMED EXOPLANETS");
        k.getStyleClass().add("kicker");
        Label src = new Label("REAL · NASA Exoplanet Archive (Caltech/IPAC TAP)");
        src.getStyleClass().addAll("badge", "badge-cyan");
        head.getChildren().addAll(k, src);

        TableColumn<NasaExoplanet, String> nameCol = new TableColumn<>("EXOPLANET");
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().planetName()));
        TableColumn<NasaExoplanet, String> hostCol = new TableColumn<>("HOST STAR");
        hostCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().hostStar()));
        TableColumn<NasaExoplanet, String> radCol = new TableColumn<>("RADIUS (R⊕)");
        radCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().radiusEarth() != null ? String.format("%.2f R⊕", c.getValue().radiusEarth().doubleValue()) : "—"));
        TableColumn<NasaExoplanet, String> massCol = new TableColumn<>("MASS (M⊕)");
        massCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().massEarth() != null ? String.format("%.2f M⊕", c.getValue().massEarth().doubleValue()) : "—"));
        TableColumn<NasaExoplanet, String> perCol = new TableColumn<>("ORBITAL PERIOD");
        perCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().orbitalPeriodDays() != null ? String.format("%.2f d", c.getValue().orbitalPeriodDays().doubleValue()) : "—"));
        TableColumn<NasaExoplanet, String> yrCol = new TableColumn<>("DISCOVERED");
        yrCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().discoveryYear() != null ? String.valueOf(c.getValue().discoveryYear()) : "—"));
        TableColumn<NasaExoplanet, String> methCol = new TableColumn<>("METHOD");
        methCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().discoveryMethod()));

        exoplanetTable.addColumns(nameCol, hostCol, radCol, massCol, perCol, yrCol, methCol);
        exoplanetTable.setPrefHeight(260);
        box.getChildren().addAll(head, exoplanetTable);
        return box;
    }

    private void loadFromCacheAndMaybeSync() {
        apiStatusStrip.getChildren().setAll(new LoadingSkeleton(2));
        refreshViewsFromDb(() -> {
            // If nothing cached yet, automatically trigger a cache-aware background sync
            if (ctx.services().nasaApodDAO().countAll() == 0 || ctx.services().nasaPositionDAO().countAll() == 0) {
                triggerSync(false);
            }
        });
    }

    private void refreshViewsFromDb(Runnable afterLoad) {
        AsyncRunner.run(() -> {
            List<ExternalApiStatus> statuses = ctx.services().apiStatus().getAllStatuses();
            Optional<NasaApodEntry> apod = ctx.services().apod().getLatestCached();
            Optional<Path> apodPath = apod.flatMap(e -> ctx.services().apod().ensureLocalImage(e));
            List<NasaPlanetaryPosition> positions = ctx.services().horizons().getCachedPositions();
            List<NasaAsteroid> asteroids = ctx.services().neoWs().getCachedApproaches(30);
            List<NasaExoplanet> exos = ctx.services().exoplanets().getCached(25);
            return new Object[]{statuses, apod, apodPath, positions, asteroids, exos};
        }, res -> {
            @SuppressWarnings("unchecked") List<ExternalApiStatus> statuses = (List<ExternalApiStatus>) res[0];
            @SuppressWarnings("unchecked") Optional<NasaApodEntry> apod = (Optional<NasaApodEntry>) res[1];
            @SuppressWarnings("unchecked") Optional<Path> apodPath = (Optional<Path>) res[2];
            @SuppressWarnings("unchecked") List<NasaPlanetaryPosition> positions = (List<NasaPlanetaryPosition>) res[3];
            @SuppressWarnings("unchecked") List<NasaAsteroid> asteroids = (List<NasaAsteroid>) res[4];
            @SuppressWarnings("unchecked") List<NasaExoplanet> exos = (List<NasaExoplanet>) res[5];

            renderStatuses(statuses);
            renderApod(apod.orElse(null), apodPath.orElse(null));
            horizonsTable.setItems(FXCollections.observableArrayList(positions));
            asteroidTable.setItems(FXCollections.observableArrayList(asteroids));
            exoplanetTable.setItems(FXCollections.observableArrayList(exos));
            if (afterLoad != null) afterLoad.run();
        }, err -> ctx.toastError("Failed to read cached NASA data: " + AlertUtil.friendlyMessage(err)));
    }

    private void renderStatuses(List<ExternalApiStatus> statuses) {
        apiStatusStrip.getChildren().clear();
        for (ExternalApiStatus st : statuses) {
            VBox card = new VBox(5);
            card.setPadding(new Insets(12, 14, 12, 14));
            card.getStyleClass().add("orbit-surface");
            HBox.setHgrow(card, Priority.ALWAYS);

            HBox top = new HBox(8);
            top.setAlignment(Pos.CENTER_LEFT);
            Label name = new Label(st.displayName());
            name.getStyleClass().add("text-primary");
            name.setStyle("-fx-font-size: 12.5px; -fx-font-weight: 500;");
            Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
            String variant = switch (st.state()) {
                case "ONLINE" -> "badge-live";
                case "CACHED" -> "badge-cyan";
                case "RATE_LIMITED" -> "badge-warning";
                case "OFFLINE" -> "badge-danger";
                default -> "badge-muted";
            };
            top.getChildren().addAll(name, sp, new MissionStatusIndicator(st.state(), variant));

            String fresh = st.lastSuccessAt() != null
                    ? "Synced " + DateUtil.relative(st.lastSuccessAt(), LocalDateTime.now())
                    : "Not synced yet";
            Label meta = new Label(st.cachedRecordCount() + " cached · " + fresh);
            meta.getStyleClass().add("mono-sm");

            card.getChildren().addAll(top, meta);
            if (st.lastError() != null && !st.lastError().isBlank()) {
                Label err = new Label(st.lastError());
                err.setStyle("-fx-text-fill: #D87979; -fx-font-size: 10.5px;");
                err.setWrapText(true);
                err.setMaxWidth(230);
                card.getChildren().add(err);
            }
            apiStatusStrip.getChildren().add(card);
        }
    }

    private void renderApod(NasaApodEntry e, Path localImg) {
        if (e == null) {
            apodTitle.setText("No APOD cached yet");
            apodMeta.setText("Click 'SYNC ALL NASA & JPL' to retrieve today's Astronomy Picture of the Day.");
            apodDesc.setText("");
            return;
        }
        apodTitle.setText(e.title());
        String credit = e.copyright() != null && !e.copyright().isBlank() ? "  ·  " + e.copyright() : "";
        apodMeta.setText(DateUtil.formatDate(e.apodDate()) + "  ·  " + e.dataSource() + credit);
        apodDesc.setText(e.explanation() != null ? e.explanation() : "");
        Image img = localImg != null
                ? new Image(localImg.toUri().toString(), false)
                : ImageCatalog.load("nebula_carina.jpg");
        ImageCatalog.applyCover(apodImage, img, 440, 260);
    }

    private void triggerSync(boolean force) {
        setSyncing(true);
        AsyncRunner.run(() -> ctx.services().nasaSync().syncAll(force),
                report -> {
                    setSyncing(false);
                    if (report.failed() == 0) {
                        ctx.toastSuccess("NASA & JPL data synchronized (" + report.succeeded() + " updated).");
                    } else {
                        ctx.toastInfo("Sync finished: " + report.succeeded() + " updated, " + report.failed() + " fell back to cache.");
                    }
                    refreshViewsFromDb(null);
                }, err -> {
                    setSyncing(false);
                    ctx.toastError("Sync failed: " + AlertUtil.friendlyMessage(err));
                    refreshViewsFromDb(null);
                });
    }

    private void lookupApodDate() {
        LocalDate d = apodDatePicker.getValue();
        if (d == null) return;
        setSyncing(true);
        AsyncRunner.run(() -> {
            NasaApodEntry entry = ctx.services().apod().sync(d);
            Optional<Path> path = ctx.services().apod().ensureLocalImage(entry);
            return new Object[]{entry, path};
        }, res -> {
            setSyncing(false);
            NasaApodEntry entry = (NasaApodEntry) res[0];
            @SuppressWarnings("unchecked") Optional<Path> path = (Optional<Path>) res[1];
            renderApod(entry, path.orElse(null));
            ctx.toastSuccess("Loaded NASA APOD for " + d + ".");
        }, err -> {
            setSyncing(false);
            ctx.toastError("APOD lookup failed: " + AlertUtil.friendlyMessage(err));
        });
    }

    private void computeOnDemandEphemeris() {
        String sel = horizonsBodyPicker.getValue();
        if (sel == null) return;
        String[] parts = sel.split("—");
        String code = parts[0].trim();
        String name = parts.length > 1 ? parts[1].trim() : code;
        LocalDate d = horizonsDatePicker.getValue() != null ? horizonsDatePicker.getValue() : LocalDate.now();
        setSyncing(true);
        AsyncRunner.run(() -> ctx.services().horizons().fetchPosition(code, name, d),
                pos -> {
                    setSyncing(false);
                    ctx.toastSuccess("Computed JPL Horizons ephemeris for " + name + " (" + d + ").");
                    refreshViewsFromDb(null);
                }, err -> {
                    setSyncing(false);
                    ctx.toastError("Horizons lookup failed: " + AlertUtil.friendlyMessage(err));
                });
    }

    private void querySbdb() {
        String q = sbdbQueryField.getText();
        if (q == null || q.isBlank()) return;
        setSyncing(true);
        AsyncRunner.run(() -> ctx.services().sbdb().lookup(q),
                body -> {
                    setSyncing(false);
                    sbdbResultLabel.setText("JPL SBDB: " + body.name()
                            + " · Class: " + (body.orbitClass() != null ? body.orbitClass() : "—")
                            + " · Period: " + (body.orbitalPeriodDays() != null ? String.format("%.1f d", body.orbitalPeriodDays().doubleValue()) : "—")
                            + " · e=" + (body.eccentricity() != null ? body.eccentricity().toPlainString() : "—")
                            + " · a=" + (body.semiMajorAxisAu() != null ? body.semiMajorAxisAu().toPlainString() + " AU" : "—"));
                    ctx.toastSuccess("Saved " + body.name() + " from JPL SBDB.");
                    refreshViewsFromDb(null);
                }, err -> {
                    setSyncing(false);
                    ctx.toastError("JPL SBDB lookup failed: " + AlertUtil.friendlyMessage(err));
                });
    }

    private void setSyncing(boolean busy) {
        syncAllBtn.setDisable(busy);
        syncSpinner.setVisible(busy);
        syncSpinner.setManaged(busy);
    }
}
