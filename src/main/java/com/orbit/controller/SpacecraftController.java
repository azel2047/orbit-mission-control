package com.orbit.controller;

import com.orbit.model.Mission;
import com.orbit.model.Spacecraft;
import com.orbit.model.SpacecraftStatus;
import com.orbit.session.UserSession;
import com.orbit.ui.component.MissionStatusIndicator;
import com.orbit.ui.component.ModalDialog;
import com.orbit.ui.component.SearchField;
import com.orbit.ui.component.SectionHeader;
import com.orbit.ui.component.SpacecraftPanel;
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

/** Spacecraft Fleet Catalog: visual cards, technical specs drawer, launch history, CRUD. */
public class SpacecraftController {

    private final AppContext ctx;
    private final VBox root = new VBox(14);
    private final FlowPane grid = new FlowPane(16, 16);
    private final SearchField searchField;
    private final ComboBox<SpacecraftStatus> statusFilter = new ComboBox<>();
    private final VBox detailPane = new VBox(12);
    private Spacecraft selected;

    public SpacecraftController(AppContext ctx) {
        this.ctx = ctx;
        this.searchField = new SearchField("Search spacecraft, model, manufacturer…", q -> load());
        buildUi();
        load();
    }

    public Node getView() { return root; }

    private void buildUi() {
        root.setPadding(new Insets(22, 24, 22, 24));
        root.getStyleClass().add("orbit-shell");

        boolean canWrite = UserSession.current().map(UserSession::canWrite).orElse(false);

        Button addBtn = new Button("+ ADD SPACECRAFT");
        addBtn.getStyleClass().add("btn-primary");
        addBtn.setVisible(canWrite);
        addBtn.setManaged(canWrite);
        addBtn.setOnAction(e -> openForm(null));

        Button refreshBtn = new Button("↻ Refresh");
        refreshBtn.getStyleClass().add("btn-outline");
        refreshBtn.setOnAction(e -> load());

        SectionHeader header = new SectionHeader("FLEET REGISTRY", "Spacecraft Catalog", refreshBtn, addBtn);

        HBox filters = new HBox(10);
        filters.setAlignment(Pos.CENTER_LEFT);
        searchField.setPrefWidth(280);
        statusFilter.setPromptText("All operational statuses");
        statusFilter.getItems().add(null);
        statusFilter.getItems().addAll(SpacecraftStatus.values());
        statusFilter.setOnAction(e -> load());
        Button clearBtn = new Button("Clear");
        clearBtn.getStyleClass().add("btn-ghost");
        clearBtn.setOnAction(e -> { searchField.clear(); statusFilter.setValue(null); load(); });
        filters.getChildren().addAll(searchField, statusFilter, clearBtn);

        ScrollPane cardsScroll = new ScrollPane(grid);
        cardsScroll.setFitToWidth(true);
        HBox.setHgrow(cardsScroll, Priority.ALWAYS);

        detailPane.setPadding(new Insets(16));
        detailPane.getStyleClass().add("orbit-surface");
        ScrollPane detailScroll = new ScrollPane(detailPane);
        detailScroll.setFitToWidth(true);
        detailScroll.setPrefWidth(365);
        detailScroll.setMinWidth(320);
        renderDetail(null);

        HBox body = new HBox(16, cardsScroll, detailScroll);
        VBox.setVgrow(body, Priority.ALWAYS);
        root.getChildren().addAll(header, filters, body);
    }

    public void load() {
        AsyncRunner.run(() -> ctx.services().spacecraft().filter(searchField.getText(), statusFilter.getValue()),
                list -> {
                    grid.getChildren().clear();
                    if (list.isEmpty()) {
                        Label empty = new Label("No spacecraft match your filters.");
                        empty.getStyleClass().add("text-muted");
                        grid.getChildren().add(empty);
                    } else {
                        for (Spacecraft sc : list) {
                            grid.getChildren().add(new SpacecraftPanel(sc, s -> {
                                selected = s;
                                renderDetail(s);
                            }));
                        }
                        if (selected != null) {
                            list.stream().filter(s -> s.getSpacecraftId() == selected.getSpacecraftId()).findFirst()
                                    .ifPresent(this::renderDetail);
                        } else {
                            selected = list.get(0);
                            renderDetail(selected);
                        }
                    }
                }, err -> ctx.toastError(AlertUtil.friendlyMessage(err)));
    }

    private void renderDetail(Spacecraft sc) {
        detailPane.getChildren().clear();
        if (sc == null) {
            Label empty = new Label("Select a spacecraft to inspect specifications and launch history.");
            empty.getStyleClass().add("text-muted");
            empty.setWrapText(true);
            detailPane.getChildren().add(empty);
            return;
        }
        ImageView img = ImageCatalog.coverView(ImageCatalog.forSpacecraft(sc.getSpacecraftName()), 328, 165);
        HBox top = new HBox(8, MissionStatusIndicator.of(sc.getOperationalStatus()));
        Label name = new Label(sc.getSpacecraftName());
        name.getStyleClass().add("editorial-h2");
        Label model = new Label(sc.getModel() != null ? sc.getModel() : "");
        model.getStyleClass().add("mono-gold");

        GridPane specs = new GridPane();
        specs.setHgap(14); specs.setVgap(6);
        addSpec(specs, 0, "MANUFACTURER", sc.getManufacturer());
        addSpec(specs, 1, "CREW CAPACITY", sc.getCapacity() == 0 ? "Uncrewed (0)" : sc.getCapacity() + " crew");
        addSpec(specs, 2, "FUEL CAPACITY", FormatUtil.number(sc.getFuelCapacity(), "kg"));
        addSpec(specs, 3, "TOTAL LAUNCHES", String.valueOf(sc.getLaunchCount()));

        Label desc = new Label(sc.getDescription() != null ? sc.getDescription() : "No technical summary recorded.");
        desc.getStyleClass().add("text-secondary");
        desc.setWrapText(true);

        detailPane.getChildren().addAll(img, top, name, model, specs, desc);

        boolean canWrite = UserSession.current().map(UserSession::canWrite).orElse(false);
        if (canWrite) {
            Button editBtn = new Button("Edit");
            editBtn.getStyleClass().add("btn-outline");
            editBtn.setOnAction(e -> openForm(sc));
            Button delBtn = new Button("Delete");
            delBtn.getStyleClass().add("btn-danger");
            delBtn.setOnAction(e -> deleteSpacecraft(sc));
            detailPane.getChildren().addAll(new Separator(), new HBox(8, editBtn, delBtn));
        }

        VBox histBox = new VBox(6);
        Label hk = new Label("LAUNCH & MISSION HISTORY");
        hk.getStyleClass().add("kpi-label");
        histBox.getChildren().add(hk);
        detailPane.getChildren().addAll(new Separator(), histBox);

        AsyncRunner.run(() -> ctx.services().spacecraft().launchHistory(sc.getSpacecraftId()),
                missions -> {
                    if (missions.isEmpty()) {
                        Label none = new Label("No missions assigned to this vehicle yet.");
                        none.getStyleClass().add("text-muted");
                        histBox.getChildren().add(none);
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
                            histBox.getChildren().add(row);
                        }
                    }
                }, err -> {});
    }

    private void addSpec(GridPane g, int r, String k, String v) {
        Label kl = new Label(k); kl.getStyleClass().add("kpi-label");
        Label vl = new Label(v != null ? v : "—"); vl.getStyleClass().add("mono-sm"); vl.setStyle("-fx-text-fill: #F2F0EA;");
        g.add(kl, 0, r); g.add(vl, 1, r);
    }

    private void deleteSpacecraft(Spacecraft sc) {
        if (!AlertUtil.confirm(ctx.stage(), "Delete Spacecraft",
                "Delete spacecraft '" + sc.getSpacecraftName() + "'?", "Delete")) return;
        AsyncRunner.run(() -> { ctx.services().spacecraft().delete(sc.getSpacecraftId()); return null; },
                ok -> { selected = null; ctx.toastSuccess("Spacecraft deleted."); load(); },
                err -> ctx.toastError(AlertUtil.friendlyMessage(err)));
    }

    private void openForm(Spacecraft existing) {
        boolean isEdit = existing != null;
        GridPane form = new GridPane();
        form.setHgap(12); form.setVgap(10);

        TextField nameF = new TextField(isEdit ? existing.getSpacecraftName() : "");
        TextField modelF = new TextField(isEdit && existing.getModel() != null ? existing.getModel() : "");
        TextField mfgF = new TextField(isEdit && existing.getManufacturer() != null ? existing.getManufacturer() : "");
        TextField capF = new TextField(isEdit ? String.valueOf(existing.getCapacity()) : "4");
        TextField fuelF = new TextField(isEdit && existing.getFuelCapacity() != null ? existing.getFuelCapacity().toPlainString() : "100000");
        TextField launchF = new TextField(isEdit ? String.valueOf(existing.getLaunchCount()) : "0");
        ComboBox<SpacecraftStatus> stCb = new ComboBox<>(FXCollections.observableArrayList(SpacecraftStatus.values()));
        stCb.setValue(isEdit ? existing.getOperationalStatus() : SpacecraftStatus.OPERATIONAL);
        TextArea descF = new TextArea(isEdit && existing.getDescription() != null ? existing.getDescription() : "");
        descF.setPrefRowCount(3);

        addRow(form, 0, "Name *", nameF);
        addRow(form, 1, "Model", modelF);
        addRow(form, 2, "Manufacturer", mfgF);
        addRow(form, 3, "Crew Capacity *", capF);
        addRow(form, 4, "Fuel Capacity (kg)", fuelF);
        addRow(form, 5, "Launch Count", launchF);
        addRow(form, 6, "Status *", stCb);
        addRow(form, 7, "Description", descF);

        ModalDialog.open(ctx.stage(),
                isEdit ? "Edit Spacecraft" : "Register Spacecraft",
                "Vehicle specifications are stored in PostgreSQL.",
                form, isEdit ? "Save" : "Add Spacecraft",
                () -> {
                    List<String> errs = new ArrayList<>();
                    Integer cap = ValidationUtil.parseInteger(capF.getText(), "Crew capacity", errs);
                    Integer launches = ValidationUtil.parseInteger(launchF.getText(), "Launch count", errs);
                    BigDecimal fuel = ValidationUtil.parseDecimal(fuelF.getText(), "Fuel capacity", errs);
                    if (cap == null) errs.add("Crew capacity is required.");
                    if (!errs.isEmpty()) throw new com.orbit.exception.ValidationException(errs);

                    Spacecraft s = isEdit ? existing : new Spacecraft();
                    s.setSpacecraftName(nameF.getText().trim());
                    s.setModel(ValidationUtil.trimToNull(modelF.getText()));
                    s.setManufacturer(ValidationUtil.trimToNull(mfgF.getText()));
                    s.setCapacity(cap);
                    s.setFuelCapacity(fuel);
                    s.setLaunchCount(launches != null ? launches : 0);
                    s.setOperationalStatus(stCb.getValue());
                    s.setDescription(ValidationUtil.trimToNull(descF.getText()));
                    if (isEdit) { ctx.services().spacecraft().update(s); return s; }
                    return ctx.services().spacecraft().create(s);
                }).ifPresent(saved -> {
                    selected = saved;
                    ctx.toastSuccess(isEdit ? "Spacecraft updated." : "Spacecraft added.");
                    load();
                });
    }

    private void addRow(GridPane g, int r, String lbl, Node f) {
        Label l = new Label(lbl); l.getStyleClass().add("text-secondary"); l.setMinWidth(130);
        g.add(l, 0, r); g.add(f, 1, r);
        GridPane.setHgrow(f, Priority.ALWAYS);
    }
}
