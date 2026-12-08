package com.orbit.controller;

import com.orbit.model.Astronaut;
import com.orbit.model.AstronautStatus;
import com.orbit.model.MedicalStatus;
import com.orbit.model.MissionCrew;
import com.orbit.session.UserSession;
import com.orbit.ui.component.AstronautProfile;
import com.orbit.ui.component.DataTable;
import com.orbit.ui.component.MissionStatusIndicator;
import com.orbit.ui.component.ModalDialog;
import com.orbit.ui.component.SearchField;
import com.orbit.ui.component.SectionHeader;
import com.orbit.util.AlertUtil;
import com.orbit.util.AsyncRunner;
import com.orbit.util.DateUtil;
import com.orbit.util.ValidationUtil;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Astronaut Management: directory table, profile drawer, mission history, medical & status management, CRUD. */
public class AstronautController {

    private final AppContext ctx;
    private final VBox root = new VBox(14);
    private final DataTable<Astronaut> table = new DataTable<>("No astronauts found.");
    private final SearchField searchField;
    private final ComboBox<AstronautStatus> statusFilter = new ComboBox<>();
    private final VBox detailPane = new VBox(12);
    private Astronaut selected;

    public AstronautController(AppContext ctx) {
        this.ctx = ctx;
        this.searchField = new SearchField("Search name, nationality, specialization…", q -> load());
        buildUi();
        load();
    }

    public Node getView() { return root; }

    private void buildUi() {
        root.setPadding(new Insets(22, 24, 22, 24));
        root.getStyleClass().add("orbit-shell");

        boolean canWrite = UserSession.current().map(UserSession::canWrite).orElse(false);

        Button addBtn = new Button("+ ADD ASTRONAUT");
        addBtn.getStyleClass().add("btn-primary");
        addBtn.setVisible(canWrite);
        addBtn.setManaged(canWrite);
        addBtn.setOnAction(e -> openForm(null));

        Button refreshBtn = new Button("↻ Refresh");
        refreshBtn.getStyleClass().add("btn-outline");
        refreshBtn.setOnAction(e -> load());

        SectionHeader header = new SectionHeader("PERSONNEL DIRECTORY", "Astronaut Corps", refreshBtn, addBtn);

        HBox filters = new HBox(10);
        filters.setAlignment(Pos.CENTER_LEFT);
        searchField.setPrefWidth(280);
        statusFilter.setPromptText("All availability");
        statusFilter.getItems().add(null);
        statusFilter.getItems().addAll(AstronautStatus.values());
        statusFilter.setOnAction(e -> load());
        Button clearBtn = new Button("Clear");
        clearBtn.getStyleClass().add("btn-ghost");
        clearBtn.setOnAction(e -> { searchField.clear(); statusFilter.setValue(null); load(); });
        filters.getChildren().addAll(searchField, statusFilter, clearBtn);

        TableColumn<Astronaut, String> nameCol = new TableColumn<>("FULL NAME");
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getFullName()));
        nameCol.setPrefWidth(190);

        TableColumn<Astronaut, String> specCol = new TableColumn<>("SPECIALIZATION");
        specCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getSpecialization()));
        specCol.setPrefWidth(170);

        TableColumn<Astronaut, String> natCol = new TableColumn<>("NATIONALITY");
        natCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getNationality()));
        natCol.setPrefWidth(120);

        TableColumn<Astronaut, String> expCol = new TableColumn<>("EXP");
        expCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getExperienceYears() + " yrs"));
        expCol.setPrefWidth(70);

        TableColumn<Astronaut, String> medCol = new TableColumn<>("MEDICAL");
        medCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getMedicalStatus() != null ? c.getValue().getMedicalStatus().label() : "—"));
        medCol.setPrefWidth(120);

        TableColumn<Astronaut, AstronautStatus> stCol = new TableColumn<>("AVAILABILITY");
        stCol.setCellValueFactory(c -> new javafx.beans.property.SimpleObjectProperty<>(c.getValue().getStatus()));
        stCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(AstronautStatus item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty || item == null ? null : MissionStatusIndicator.of(item));
            }
        });
        stCol.setPrefWidth(125);

        table.addColumns(nameCol, specCol, natCol, expCol, medCol, stCol);
        table.getSelectionModel().selectedItemProperty().addListener((o, a, sel) -> {
            selected = sel;
            renderDetail(sel);
        });
        HBox.setHgrow(table, Priority.ALWAYS);

        detailPane.setPadding(new Insets(16));
        detailPane.getStyleClass().add("orbit-surface");
        ScrollPane scroll = new ScrollPane(detailPane);
        scroll.setFitToWidth(true);
        scroll.setPrefWidth(360);
        scroll.setMinWidth(320);
        renderDetail(null);

        HBox body = new HBox(16, table, scroll);
        VBox.setVgrow(body, Priority.ALWAYS);

        root.getChildren().addAll(header, filters, body);
    }

    public void load() {
        AsyncRunner.run(() -> ctx.services().astronauts().filter(searchField.getText(), statusFilter.getValue()),
                list -> {
                    table.setItems(FXCollections.observableArrayList(list));
                    if (selected != null) {
                        list.stream().filter(a -> a.getAstronautId() == selected.getAstronautId()).findFirst()
                                .ifPresent(a -> { table.getSelectionModel().select(a); renderDetail(a); });
                    } else if (!list.isEmpty()) {
                        table.getSelectionModel().selectFirst();
                    }
                }, err -> ctx.toastError(AlertUtil.friendlyMessage(err)));
    }

    private void renderDetail(Astronaut a) {
        detailPane.getChildren().clear();
        if (a == null) {
            Label empty = new Label("Select an astronaut to view qualifications and mission history.");
            empty.getStyleClass().add("text-muted");
            empty.setWrapText(true);
            detailPane.getChildren().add(empty);
            return;
        }
        detailPane.getChildren().add(new AstronautProfile(a));

        GridPane meta = new GridPane();
        meta.setHgap(14); meta.setVgap(6);
        addMeta(meta, 0, "GENDER", a.getGender());
        addMeta(meta, 1, "DATE OF BIRTH", DateUtil.formatDate(a.getDateOfBirth())
                + (a.getAge() != null ? "  (" + a.getAge() + " yrs)" : ""));
        addMeta(meta, 2, "MEDICAL", a.getMedicalStatus() != null ? a.getMedicalStatus().label() : "—");
        addMeta(meta, 3, "EXPERIENCE", a.getExperienceYears() + " years");
        detailPane.getChildren().add(meta);

        boolean canWrite = UserSession.current().map(UserSession::canWrite).orElse(false);
        if (canWrite) {
            Button editBtn = new Button("Edit Profile");
            editBtn.getStyleClass().add("btn-outline");
            editBtn.setOnAction(e -> openForm(a));
            Button delBtn = new Button("Delete");
            delBtn.getStyleClass().add("btn-danger");
            delBtn.setOnAction(e -> deleteAstronaut(a));
            detailPane.getChildren().addAll(new Separator(), new HBox(8, editBtn, delBtn));
        }

        VBox historyBox = new VBox(6);
        Label hk = new Label("MISSION HISTORY");
        hk.getStyleClass().add("kpi-label");
        historyBox.getChildren().add(hk);
        detailPane.getChildren().addAll(new Separator(), historyBox);

        AsyncRunner.run(() -> ctx.services().astronauts().missionHistory(a.getAstronautId()),
                hist -> {
                    if (hist.isEmpty()) {
                        Label none = new Label("No mission assignments recorded.");
                        none.getStyleClass().add("text-muted");
                        historyBox.getChildren().add(none);
                    } else {
                        for (MissionCrew mc : hist) {
                            HBox row = new HBox(8);
                            row.setAlignment(Pos.CENTER_LEFT);
                            Label lbl = new Label(mc.getMissionCode() + " · " + mc.getCrewRole());
                            lbl.getStyleClass().add("text-primary");
                            HBox.setHgrow(lbl, Priority.ALWAYS);
                            row.getChildren().addAll(lbl, MissionStatusIndicator.of(mc.getMissionStatus()));
                            historyBox.getChildren().add(row);
                        }
                    }
                }, err -> {});
    }

    private void addMeta(GridPane g, int r, String k, String v) {
        Label kl = new Label(k); kl.getStyleClass().add("kpi-label");
        Label vl = new Label(v != null ? v : "—"); vl.getStyleClass().add("mono-sm"); vl.setStyle("-fx-text-fill: #F2F0EA;");
        g.add(kl, 0, r); g.add(vl, 1, r);
    }

    private void deleteAstronaut(Astronaut a) {
        if (!AlertUtil.confirm(ctx.stage(), "Delete Astronaut",
                "Delete astronaut profile for " + a.getFullName() + "?", "Delete")) return;
        AsyncRunner.run(() -> { ctx.services().astronauts().delete(a.getAstronautId()); return null; },
                ok -> { selected = null; ctx.toastSuccess("Astronaut removed."); load(); },
                err -> ctx.toastError(AlertUtil.friendlyMessage(err)));
    }

    private void openForm(Astronaut existing) {
        boolean isEdit = existing != null;
        GridPane form = new GridPane();
        form.setHgap(12); form.setVgap(10);

        TextField nameF = new TextField(isEdit ? existing.getFullName() : "");
        TextField natF = new TextField(isEdit && existing.getNationality() != null ? existing.getNationality() : "");
        ComboBox<String> genderCb = new ComboBox<>(FXCollections.observableArrayList("Female", "Male", "Non-binary", "Other"));
        genderCb.setEditable(true);
        genderCb.setValue(isEdit && existing.getGender() != null ? existing.getGender() : "Female");
        DatePicker dobDp = new DatePicker(isEdit ? existing.getDateOfBirth() : LocalDate.of(1990, 1, 1));
        TextField specF = new TextField(isEdit && existing.getSpecialization() != null ? existing.getSpecialization() : "");
        TextField expF = new TextField(isEdit ? String.valueOf(existing.getExperienceYears()) : "5");
        ComboBox<MedicalStatus> medCb = new ComboBox<>(FXCollections.observableArrayList(MedicalStatus.values()));
        medCb.setValue(isEdit && existing.getMedicalStatus() != null ? existing.getMedicalStatus() : MedicalStatus.FIT);
        ComboBox<AstronautStatus> stCb = new ComboBox<>(FXCollections.observableArrayList(AstronautStatus.values()));
        stCb.setValue(isEdit ? existing.getStatus() : AstronautStatus.AVAILABLE);

        addRow(form, 0, "Full Name *", nameF);
        addRow(form, 1, "Nationality", natF);
        addRow(form, 2, "Gender", genderCb);
        addRow(form, 3, "Date of Birth", dobDp);
        addRow(form, 4, "Specialization", specF);
        addRow(form, 5, "Experience (yrs)", expF);
        addRow(form, 6, "Medical Status", medCb);
        addRow(form, 7, "Availability *", stCb);

        ModalDialog.open(ctx.stage(),
                isEdit ? "Edit Astronaut" : "Add Astronaut",
                "Personnel record persisted in PostgreSQL.",
                form, isEdit ? "Save" : "Add Astronaut",
                () -> {
                    List<String> errs = new ArrayList<>();
                    Integer exp = ValidationUtil.parseInteger(expF.getText(), "Experience years", errs);
                    if (!errs.isEmpty()) throw new com.orbit.exception.ValidationException(errs);
                    Astronaut a = isEdit ? existing : new Astronaut();
                    a.setFullName(nameF.getText().trim());
                    a.setNationality(ValidationUtil.trimToNull(natF.getText()));
                    String g = genderCb.getEditor().getText() != null && !genderCb.getEditor().getText().isBlank()
                            ? genderCb.getEditor().getText().trim() : genderCb.getValue();
                    a.setGender(ValidationUtil.trimToNull(g));
                    a.setDateOfBirth(dobDp.getValue());
                    a.setSpecialization(ValidationUtil.trimToNull(specF.getText()));
                    a.setExperienceYears(exp != null ? exp : 0);
                    a.setMedicalStatus(medCb.getValue());
                    a.setStatus(stCb.getValue());
                    if (isEdit) { ctx.services().astronauts().update(a); return a; }
                    return ctx.services().astronauts().create(a);
                }).ifPresent(saved -> {
                    selected = saved;
                    ctx.toastSuccess(isEdit ? "Astronaut updated." : "Astronaut added.");
                    load();
                });
    }

    private void addRow(GridPane g, int r, String lbl, Node f) {
        Label l = new Label(lbl); l.getStyleClass().add("text-secondary"); l.setMinWidth(120);
        g.add(l, 0, r); g.add(f, 1, r);
        GridPane.setHgrow(f, Priority.ALWAYS);
    }
}
