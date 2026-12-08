package com.orbit.controller;

import com.orbit.model.Mission;
import com.orbit.model.Planet;
import com.orbit.session.UserSession;
import com.orbit.ui.component.MissionStatusIndicator;
import com.orbit.ui.component.ModalDialog;
import com.orbit.ui.component.PlanetCard;
import com.orbit.ui.component.SearchField;
import com.orbit.ui.component.SectionHeader;
import com.orbit.util.AlertUtil;
import com.orbit.util.AsyncRunner;
import com.orbit.util.FormatUtil;
import com.orbit.util.ImageCatalog;
import com.orbit.util.ValidationUtil;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Planet Exploration catalog with large planetary imagery, scientific reference specs and mission history. */
public class PlanetController {

    private final AppContext ctx;
    private final VBox root = new VBox(14);
    private final FlowPane cardsPane = new FlowPane(16, 16);
    private final SearchField searchField;
    private final ComboBox<String> typeFilter = new ComboBox<>();
    private final VBox detailPane = new VBox(12);
    private Planet selected;

    public PlanetController(AppContext ctx) {
        this.ctx = ctx;
        this.searchField = new SearchField("Search planets, moons, asteroids…", q -> load());
        buildUi();
        load();
    }

    public Node getView() { return root; }

    public void filterByType(String type) {
        typeFilter.setValue(type);
        load();
    }

    private void buildUi() {
        root.setPadding(new Insets(22, 24, 22, 24));
        root.getStyleClass().add("orbit-shell");

        boolean canWrite = UserSession.current().map(UserSession::canWrite).orElse(false);

        Button addBtn = new Button("+ ADD DESTINATION");
        addBtn.getStyleClass().add("btn-primary");
        addBtn.setVisible(canWrite);
        addBtn.setManaged(canWrite);
        addBtn.setOnAction(e -> openForm(null));

        Button refreshBtn = new Button("↻ Refresh");
        refreshBtn.getStyleClass().add("btn-outline");
        refreshBtn.setOnAction(e -> load());

        SectionHeader header = new SectionHeader("CELESTIAL CATALOG", "Planetary Exploration", refreshBtn, addBtn);

        HBox filters = new HBox(10);
        filters.setAlignment(Pos.CENTER_LEFT);
        searchField.setPrefWidth(270);
        typeFilter.setPromptText("All categories");
        typeFilter.getItems().addAll(null, "Planet", "Terrestrial Planet", "Gas Giant", "Ice Giant", "Moon", "Asteroid", "Star", "Exoplanet");
        typeFilter.setOnAction(e -> load());
        Button clearBtn = new Button("Clear");
        clearBtn.getStyleClass().add("btn-ghost");
        clearBtn.setOnAction(e -> { searchField.clear(); typeFilter.setValue(null); load(); });
        filters.getChildren().addAll(searchField, typeFilter, clearBtn);

        ScrollPane cardsScroll = new ScrollPane(cardsPane);
        cardsScroll.setFitToWidth(true);
        HBox.setHgrow(cardsScroll, Priority.ALWAYS);

        detailPane.setPadding(new Insets(16));
        detailPane.getStyleClass().add("orbit-surface");
        ScrollPane detailScroll = new ScrollPane(detailPane);
        detailScroll.setFitToWidth(true);
        detailScroll.setPrefWidth(375);
        detailScroll.setMinWidth(330);
        renderDetail(null);

        HBox body = new HBox(16, cardsScroll, detailScroll);
        VBox.setVgrow(body, Priority.ALWAYS);
        root.getChildren().addAll(header, filters, body);
    }

    public void load() {
        AsyncRunner.run(() -> ctx.services().planets().filter(searchField.getText(), typeFilter.getValue()),
                list -> {
                    cardsPane.getChildren().clear();
                    if (list.isEmpty()) {
                        Label empty = new Label("No destinations match the selected filter.");
                        empty.getStyleClass().add("text-muted");
                        cardsPane.getChildren().add(empty);
                    } else {
                        for (Planet p : list) {
                            cardsPane.getChildren().add(new PlanetCard(p, pl -> {
                                selected = pl;
                                renderDetail(pl);
                            }));
                        }
                        if (selected != null) {
                            list.stream().filter(p -> p.getPlanetId() == selected.getPlanetId()).findFirst()
                                    .ifPresentOrElse(this::renderDetail, () -> { selected = list.get(0); renderDetail(selected); });
                        } else {
                            selected = list.get(0);
                            renderDetail(selected);
                        }
                    }
                }, err -> ctx.toastError(AlertUtil.friendlyMessage(err)));
    }

    private void renderDetail(Planet p) {
        detailPane.getChildren().clear();
        if (p == null) {
            Label empty = new Label("Select a destination to inspect physical characteristics and mission history.");
            empty.getStyleClass().add("text-muted");
            empty.setWrapText(true);
            detailPane.getChildren().add(empty);
            return;
        }
        com.orbit.ui.component.Planet3DViewport planet3D = new com.orbit.ui.component.Planet3DViewport();
        planet3D.setPrefSize(338, 220);
        planet3D.setMinHeight(210);
        planet3D.setMaxHeight(225);
        planet3D.setShowOrbit(false);
        planet3D.setPlanet(p.getPlanetName());
        Label dragHint = new Label("3D INTERACTIVE · DRAG TO ROTATE · SCROLL TO ZOOM");
        dragHint.setStyle("-fx-font-family: 'JetBrains Mono'; -fx-font-size: 9px; -fx-text-fill: #64748B;");

        HBox tags = new HBox(8);
        Label type = new Label(p.getPlanetType() != null ? p.getPlanetType().toUpperCase() : "DESTINATION");
        type.getStyleClass().add("kicker");
        Label refTag = new Label("SCIENTIFIC REF");
        refTag.getStyleClass().addAll("badge", "badge-cyan");
        tags.getChildren().addAll(type, refTag);

        Label name = new Label(p.getPlanetName());
        name.getStyleClass().add("editorial-h1");

        GridPane specs = new GridPane();
        specs.setHgap(14); specs.setVgap(6);
        addSpec(specs, 0, "MEAN DISTANCE", FormatUtil.distanceKm(p.getDistanceFromEarth()));
        addSpec(specs, 1, "SURFACE GRAVITY", p.getGravity() != null ? p.getGravity() + " m/s²" : "—");
        addSpec(specs, 2, "DIAMETER", p.getDiameter() != null ? FormatUtil.number(p.getDiameter(), "km") : "—");
        addSpec(specs, 3, "STATUS", p.getExplorationStatus());

        Label atmLbl = new Label("ATMOSPHERE: " + (p.getAtmosphere() != null ? p.getAtmosphere() : "—"));
        atmLbl.getStyleClass().add("mono-sm");
        atmLbl.setWrapText(true);

        Label desc = new Label(p.getDescription() != null ? p.getDescription() : "");
        desc.getStyleClass().add("text-secondary");
        desc.setWrapText(true);

        detailPane.getChildren().addAll(planet3D, dragHint, tags, name, specs, atmLbl, desc);

        boolean canWrite = UserSession.current().map(UserSession::canWrite).orElse(false);
        if (canWrite) {
            Button editBtn = new Button("Edit");
            editBtn.getStyleClass().add("btn-outline");
            editBtn.setOnAction(e -> openForm(p));
            Button delBtn = new Button("Delete");
            delBtn.getStyleClass().add("btn-danger");
            delBtn.setOnAction(e -> deletePlanet(p));
            detailPane.getChildren().addAll(new Separator(), new HBox(8, editBtn, delBtn));
        }

        VBox mBox = new VBox(6);
        HBox mHead = new HBox(8);
        mHead.setAlignment(Pos.CENTER_LEFT);
        Label mk = new Label("ORBIT MISSIONS TARGETING " + p.getPlanetName().toUpperCase());
        mk.getStyleClass().add("kpi-label");
        Label simTag = new Label("SIMULATION");
        simTag.getStyleClass().addAll("badge", "badge-muted");
        mHead.getChildren().addAll(mk, simTag);
        mBox.getChildren().add(mHead);
        detailPane.getChildren().addAll(new Separator(), mBox);

        AsyncRunner.run(() -> ctx.services().planets().missionsForPlanet(p.getPlanetId()),
                missions -> {
                    if (missions.isEmpty()) {
                        Label none = new Label("No ORBIT missions currently target this destination.");
                        none.getStyleClass().add("text-muted");
                        mBox.getChildren().add(none);
                    } else {
                        for (Mission m : missions) {
                            HBox row = new HBox(8);
                            row.setAlignment(Pos.CENTER_LEFT);
                            Label lbl = new Label(m.getMissionCode() + " — " + m.getMissionName());
                            lbl.getStyleClass().add("text-primary");
                            HBox.setHgrow(lbl, Priority.ALWAYS);
                            row.getChildren().addAll(lbl, MissionStatusIndicator.of(m.getMissionStatus()));
                            row.setStyle("-fx-cursor: hand;");
                            row.setOnMouseClicked(e -> ctx.openMission(m));
                            mBox.getChildren().add(row);
                        }
                    }
                }, err -> {});
    }

    private void addSpec(GridPane g, int r, String k, String v) {
        Label kl = new Label(k); kl.getStyleClass().add("kpi-label");
        Label vl = new Label(v != null ? v : "—"); vl.getStyleClass().add("mono-sm"); vl.setStyle("-fx-text-fill: #F2F0EA;");
        g.add(kl, 0, r); g.add(vl, 1, r);
    }

    private void deletePlanet(Planet p) {
        if (!AlertUtil.confirm(ctx.stage(), "Delete Destination",
                "Delete planetary record '" + p.getPlanetName() + "'?", "Delete")) return;
        AsyncRunner.run(() -> { ctx.services().planets().delete(p.getPlanetId()); return null; },
                ok -> { selected = null; ctx.toastSuccess("Destination deleted."); load(); },
                err -> ctx.toastError(AlertUtil.friendlyMessage(err)));
    }

    private void openForm(Planet existing) {
        boolean isEdit = existing != null;
        GridPane form = new GridPane();
        form.setHgap(12); form.setVgap(10);

        TextField nameF = new TextField(isEdit ? existing.getPlanetName() : "");
        ComboBox<String> typeCb = new ComboBox<>(FXCollections.observableArrayList(
                "Terrestrial Planet", "Gas Giant", "Ice Giant", "Moon", "Asteroid", "Star", "Exoplanet"));
        typeCb.setEditable(true);
        typeCb.setValue(isEdit && existing.getPlanetType() != null ? existing.getPlanetType() : "Terrestrial Planet");
        TextField distF = new TextField(isEdit && existing.getDistanceFromEarth() != null ? existing.getDistanceFromEarth().toPlainString() : "");
        TextField gravF = new TextField(isEdit && existing.getGravity() != null ? existing.getGravity().toPlainString() : "");
        TextField diamF = new TextField(isEdit && existing.getDiameter() != null ? existing.getDiameter().toPlainString() : "");
        TextField statusF = new TextField(isEdit && existing.getExplorationStatus() != null ? existing.getExplorationStatus() : "SURVEYED");
        TextField atmF = new TextField(isEdit && existing.getAtmosphere() != null ? existing.getAtmosphere() : "");
        TextArea descF = new TextArea(isEdit && existing.getDescription() != null ? existing.getDescription() : "");
        descF.setPrefRowCount(3);

        addRow(form, 0, "Name *", nameF);
        addRow(form, 1, "Category", typeCb);
        addRow(form, 2, "Distance (km)", distF);
        addRow(form, 3, "Gravity (m/s²)", gravF);
        addRow(form, 4, "Diameter (km)", diamF);
        addRow(form, 5, "Status", statusF);
        addRow(form, 6, "Atmosphere", atmF);
        addRow(form, 7, "Description", descF);

        ModalDialog.open(ctx.stage(),
                isEdit ? "Edit Destination" : "Add Planetary Destination",
                "Enter scientific reference characteristics.",
                form, isEdit ? "Save" : "Add Destination",
                () -> {
                    List<String> errs = new ArrayList<>();
                    BigDecimal dist = ValidationUtil.parseDecimal(distF.getText(), "Distance", errs);
                    BigDecimal grav = ValidationUtil.parseDecimal(gravF.getText(), "Gravity", errs);
                    BigDecimal diam = ValidationUtil.parseDecimal(diamF.getText(), "Diameter", errs);
                    if (!errs.isEmpty()) throw new com.orbit.exception.ValidationException(errs);

                    Planet p = isEdit ? existing : new Planet();
                    p.setPlanetName(nameF.getText().trim());
                    String t = typeCb.getEditor().getText() != null && !typeCb.getEditor().getText().isBlank()
                            ? typeCb.getEditor().getText().trim() : typeCb.getValue();
                    p.setPlanetType(ValidationUtil.trimToNull(t));
                    p.setDistanceFromEarth(dist);
                    p.setGravity(grav);
                    p.setDiameter(diam);
                    p.setExplorationStatus(ValidationUtil.trimToNull(statusF.getText()));
                    p.setAtmosphere(ValidationUtil.trimToNull(atmF.getText()));
                    p.setDescription(ValidationUtil.trimToNull(descF.getText()));
                    if (isEdit) { ctx.services().planets().update(p); return p; }
                    return ctx.services().planets().create(p);
                }).ifPresent(saved -> {
                    selected = saved;
                    ctx.toastSuccess(isEdit ? "Destination updated." : "Destination added.");
                    load();
                });
    }

    private void addRow(GridPane g, int r, String lbl, Node f) {
        Label l = new Label(lbl); l.getStyleClass().add("text-secondary"); l.setMinWidth(120);
        g.add(l, 0, r); g.add(f, 1, r);
        GridPane.setHgrow(f, Priority.ALWAYS);
    }
}
