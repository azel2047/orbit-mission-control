package com.orbit.controller;

import com.orbit.model.Astronaut;
import com.orbit.model.AstronautStatus;
import com.orbit.model.Mission;
import com.orbit.model.MissionCrew;
import com.orbit.session.UserSession;
import com.orbit.ui.component.DataTable;
import com.orbit.ui.component.MissionStatusIndicator;
import com.orbit.ui.component.SectionHeader;
import com.orbit.util.AlertUtil;
import com.orbit.util.AsyncRunner;
import com.orbit.util.DateUtil;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Separator;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;

/** Crew Assignment module: assign/remove astronauts with live capacity bar & service-enforced rules. */
public class CrewController {

    private final AppContext ctx;
    private final VBox root = new VBox(16);

    private final ComboBox<Mission> missionPicker = new ComboBox<>();
    private final Label missionMeta = new Label("Select a mission");
    private final Label capacityLbl = new Label("0 / 0 seats");
    private final ProgressBar capacityBar = new ProgressBar(0);

    private final DataTable<MissionCrew> crewTable = new DataTable<>("No crew assigned to this mission yet.");
    private final ComboBox<Astronaut> astronautPicker = new ComboBox<>();
    private final ComboBox<String> rolePicker = new ComboBox<>();
    private final Button assignBtn = new Button("ASSIGN TO MISSION");

    public CrewController(AppContext ctx) {
        this.ctx = ctx;
        buildUi();
        loadMissionsAndAstronauts();
    }

    public Node getView() { return root; }

    private void buildUi() {
        root.setPadding(new Insets(22, 24, 22, 24));
        root.getStyleClass().add("orbit-shell");

        Button refreshBtn = new Button("↻ Refresh");
        refreshBtn.getStyleClass().add("btn-outline");
        refreshBtn.setOnAction(e -> loadMissionsAndAstronauts());

        SectionHeader header = new SectionHeader("CREW OPERATIONS", "Mission Crew Assignment", refreshBtn);

        // Mission selector + capacity indicator
        HBox missionBar = new HBox(16);
        missionBar.setAlignment(Pos.CENTER_LEFT);
        missionBar.setPadding(new Insets(14, 16, 14, 16));
        missionBar.getStyleClass().add("orbit-surface");

        missionPicker.setPrefWidth(320);
        missionPicker.setPromptText("Select mission…");
        missionPicker.setOnAction(e -> loadSelectedMissionCrew());

        missionMeta.getStyleClass().add("mono-sm");
        VBox capBox = new VBox(4);
        capacityLbl.getStyleClass().add("mono-gold");
        capacityBar.setPrefWidth(190);
        capacityBar.setStyle("-fx-accent: #C6A675;");
        capBox.getChildren().addAll(capacityLbl, capacityBar);

        missionBar.getChildren().addAll(new Label("MISSION"), missionPicker, missionMeta, new javafx.scene.layout.Region(), capBox);
        HBox.setHgrow(missionBar.getChildren().get(3), Priority.ALWAYS);

        // Assigned crew table
        TableColumn<MissionCrew, String> nameCol = new TableColumn<>("ASTRONAUT");
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getAstronautName()));
        nameCol.setPrefWidth(210);

        TableColumn<MissionCrew, String> specCol = new TableColumn<>("SPECIALIZATION");
        specCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getAstronautSpecialization()));
        specCol.setPrefWidth(180);

        TableColumn<MissionCrew, String> roleCol = new TableColumn<>("CREW ROLE");
        roleCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCrewRole()));
        roleCol.setPrefWidth(160);

        TableColumn<MissionCrew, AstronautStatus> stCol = new TableColumn<>("STATUS");
        stCol.setCellValueFactory(c -> new javafx.beans.property.SimpleObjectProperty<>(c.getValue().getAstronautStatus()));
        stCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(AstronautStatus item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty || item == null ? null : MissionStatusIndicator.of(item));
            }
        });
        stCol.setPrefWidth(120);

        TableColumn<MissionCrew, String> atCol = new TableColumn<>("ASSIGNED AT");
        atCol.setCellValueFactory(c -> new SimpleStringProperty(DateUtil.formatDateTime(c.getValue().getAssignedAt())));
        atCol.setPrefWidth(155);

        crewTable.addColumns(nameCol, specCol, roleCol, stCol, atCol);

        boolean canWrite = UserSession.current().map(UserSession::canWrite).orElse(false);
        if (canWrite) {
            TableColumn<MissionCrew, Void> actCol = new TableColumn<>("ACTION");
            actCol.setPrefWidth(100);
            actCol.setCellFactory(col -> new TableCell<>() {
                private final Button rem = new Button("Remove");
                {
                    rem.getStyleClass().add("btn-danger");
                    rem.setStyle("-fx-font-size: 11px; -fx-padding: 3 9 3 9;");
                    rem.setOnAction(e -> removeCrewMember(getTableView().getItems().get(getIndex())));
                }
                @Override protected void updateItem(Void item, boolean empty) {
                    super.updateItem(item, empty);
                    setGraphic(empty ? null : rem);
                }
            });
            crewTable.addColumns(actCol);
        }

        // Assignment panel
        VBox assignCard = new VBox(12);
        assignCard.setPrefWidth(330);
        assignCard.setMinWidth(300);
        assignCard.setPadding(new Insets(16));
        assignCard.getStyleClass().add("orbit-surface");

        Label ak = new Label("ASSIGN ASTRONAUT");
        ak.getStyleClass().add("kicker");
        Label hint = new Label("Only Available astronauts with no overlapping active missions can be assigned, up to the spacecraft's capacity.");
        hint.getStyleClass().add("text-secondary");
        hint.setWrapText(true);
        hint.setStyle("-fx-font-size: 12px;");

        astronautPicker.setPromptText("Select available astronaut…");
        astronautPicker.setMaxWidth(Double.MAX_VALUE);

        rolePicker.setEditable(true);
        rolePicker.getItems().addAll("Commander", "Pilot", "Flight Engineer", "Mission Specialist", "Science Officer", "Medical Officer");
        rolePicker.setValue("Mission Specialist");
        rolePicker.setMaxWidth(Double.MAX_VALUE);

        assignBtn.getStyleClass().add("btn-primary");
        assignBtn.setMaxWidth(Double.MAX_VALUE);
        assignBtn.setDisable(!canWrite);
        assignBtn.setOnAction(e -> assignSelected());

        assignCard.getChildren().addAll(ak, hint, new Separator(),
                new Label("Available Astronaut"), astronautPicker,
                new Label("Crew Role"), rolePicker,
                assignBtn);

        HBox body = new HBox(16, crewTable, assignCard);
        HBox.setHgrow(crewTable, Priority.ALWAYS);
        VBox.setVgrow(body, Priority.ALWAYS);

        root.getChildren().addAll(header, missionBar, body);
    }

    private void loadMissionsAndAstronauts() {
        Mission prev = missionPicker.getValue();
        AsyncRunner.run(() -> new Object[]{
                ctx.services().missions().findAll(),
                ctx.services().astronauts().filter(null, AstronautStatus.AVAILABLE)
        }, res -> {
            @SuppressWarnings("unchecked")
            List<Mission> missions = (List<Mission>) res[0];
            @SuppressWarnings("unchecked")
            List<Astronaut> avail = (List<Astronaut>) res[1];
            missionPicker.setItems(FXCollections.observableArrayList(missions));
            astronautPicker.setItems(FXCollections.observableArrayList(avail));
            if (prev != null) {
                missions.stream().filter(m -> m.getMissionId() == prev.getMissionId()).findFirst()
                        .ifPresentOrElse(missionPicker::setValue, () -> { if (!missions.isEmpty()) missionPicker.getSelectionModel().selectFirst(); });
            } else if (!missions.isEmpty()) {
                missionPicker.getSelectionModel().selectFirst();
            }
            loadSelectedMissionCrew();
        }, err -> ctx.toastError(AlertUtil.friendlyMessage(err)));
    }

    private void loadSelectedMissionCrew() {
        Mission m = missionPicker.getValue();
        if (m == null) return;
        AsyncRunner.run(() -> ctx.services().missions().crewForMission(m.getMissionId()),
                crew -> {
                    crewTable.setItems(FXCollections.observableArrayList(crew));
                    int cap = m.getSpacecraftCapacity() != null ? m.getSpacecraftCapacity() : 0;
                    missionMeta.setText(m.getMissionStatus().label().toUpperCase() + "  ·  "
                            + (m.getSpacecraftName() != null ? m.getSpacecraftName() : "No spacecraft"));
                    capacityLbl.setText(crew.size() + " / " + cap + " CREW SEATS");
                    capacityBar.setProgress(cap <= 0 ? 0 : Math.min(1.0, crew.size() / (double) cap));
                }, err -> ctx.toastError(AlertUtil.friendlyMessage(err)));
    }

    private void assignSelected() {
        Mission m = missionPicker.getValue();
        Astronaut a = astronautPicker.getValue();
        String role = rolePicker.getEditor().getText() != null && !rolePicker.getEditor().getText().isBlank()
                ? rolePicker.getEditor().getText().trim() : rolePicker.getValue();
        if (m == null || a == null) {
            ctx.toastError("Select both a mission and an available astronaut.");
            return;
        }
        AsyncRunner.run(() -> ctx.services().missions().assignCrew(m.getMissionId(), a.getAstronautId(), role),
                created -> {
                    ctx.toastSuccess(a.getFullName() + " assigned to " + m.getMissionCode() + " as " + role + ".");
                    loadMissionsAndAstronauts();
                }, err -> ctx.toastError(AlertUtil.friendlyMessage(err)));
    }

    private void removeCrewMember(MissionCrew c) {
        if (!AlertUtil.confirm(ctx.stage(), "Remove Crew Member",
                "Remove " + c.getAstronautName() + " from " + c.getMissionCode() + "?", "Remove")) return;
        AsyncRunner.run(() -> {
            ctx.services().missions().removeCrew(c.getCrewId());
            return null;
        }, ok -> {
            ctx.toastSuccess(c.getAstronautName() + " removed from mission.");
            loadMissionsAndAstronauts();
        }, err -> ctx.toastError(AlertUtil.friendlyMessage(err)));
    }
}
