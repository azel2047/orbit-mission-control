package com.orbit.controller;

import com.orbit.model.Mission;
import com.orbit.model.MissionCrew;
import com.orbit.model.MissionLog;
import com.orbit.model.MissionStatus;
import com.orbit.model.Planet;
import com.orbit.model.Priority;
import com.orbit.model.Spacecraft;
import com.orbit.session.UserSession;
import com.orbit.ui.component.DataTable;
import com.orbit.ui.component.MissionStatusIndicator;
import com.orbit.ui.component.ModalDialog;
import com.orbit.ui.component.SearchField;
import com.orbit.ui.component.SectionHeader;
import com.orbit.util.AlertUtil;
import com.orbit.util.AsyncRunner;
import com.orbit.util.DateUtil;
import com.orbit.util.FormatUtil;
import com.orbit.util.ImageCatalog;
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
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Mission Control module: search, filter, sort, paginate, inspect details, transition status, CRUD. */
public class MissionController {

    private static final int PAGE_SIZE = 10;

    private final AppContext ctx;
    private final VBox root = new VBox(14);
    private final DataTable<Mission> table = new DataTable<>("No missions match the current filters.");

    private final SearchField searchField;
    private final ComboBox<MissionStatus> statusFilter = new ComboBox<>();
    private final ComboBox<Planet> planetFilter = new ComboBox<>();
    private final DatePicker fromDate = new DatePicker();
    private final DatePicker toDate = new DatePicker();
    private final ComboBox<String> sortCombo = new ComboBox<>();
    private final Label pageLabel = new Label("Page 1");
    private final Button prevBtn = new Button("‹ Prev");
    private final Button nextBtn = new Button("Next ›");

    private final VBox detailPane = new VBox(12);
    private int page = 0;
    private int totalFiltered = 0;
    private Mission selected;

    public MissionController(AppContext ctx) {
        this.ctx = ctx;
        this.searchField = new SearchField("Search code, name, destination…", q -> { page = 0; load(); });
        buildUi();
        loadFilterOptions();
        load();
    }

    public Node getView() { return root; }

    public void selectAndInspect(Mission m) {
        if (m == null) return;
        selected = m;
        renderDetail(m);
    }

    public void applySearch(String keyword) {
        searchField.setText(keyword == null ? "" : keyword);
        page = 0;
        load();
    }

    private void buildUi() {
        root.setPadding(new Insets(22, 24, 22, 24));
        root.getStyleClass().add("orbit-shell");

        boolean canWrite = UserSession.current().map(UserSession::canWrite).orElse(false);

        Button newBtn = new Button("+ NEW MISSION");
        newBtn.getStyleClass().add("btn-primary");
        newBtn.setVisible(canWrite);
        newBtn.setManaged(canWrite);
        newBtn.setOnAction(e -> openMissionForm(null));

        Button refreshBtn = new Button("↻ Refresh");
        refreshBtn.getStyleClass().add("btn-outline");
        refreshBtn.setOnAction(e -> load());

        SectionHeader header = new SectionHeader("MISSION CONTROL", "Space Exploration Missions", refreshBtn, newBtn);

        // Filter bar
        HBox filters = new HBox(10);
        filters.setAlignment(Pos.CENTER_LEFT);
        searchField.setPrefWidth(220);

        statusFilter.setPromptText("All statuses");
        statusFilter.getItems().add(null);
        statusFilter.getItems().addAll(MissionStatus.values());
        statusFilter.setOnAction(e -> { page = 0; load(); });

        planetFilter.setPromptText("All destinations");
        planetFilter.setOnAction(e -> { page = 0; load(); });

        fromDate.setPromptText("Launch from");
        fromDate.setPrefWidth(132);
        fromDate.setOnAction(e -> { page = 0; load(); });

        toDate.setPromptText("Launch to");
        toDate.setPrefWidth(132);
        toDate.setOnAction(e -> { page = 0; load(); });

        sortCombo.getItems().addAll("Launch Date (Newest)", "Launch Date (Oldest)", "Code (A–Z)", "Priority (High)", "Budget (High)");
        sortCombo.getSelectionModel().selectFirst();
        sortCombo.setOnAction(e -> { page = 0; load(); });

        Button clearBtn = new Button("Clear");
        clearBtn.getStyleClass().add("btn-ghost");
        clearBtn.setOnAction(e -> {
            searchField.clear();
            statusFilter.setValue(null);
            planetFilter.setValue(null);
            fromDate.setValue(null);
            toDate.setValue(null);
            page = 0;
            load();
        });

        filters.getChildren().addAll(searchField, statusFilter, planetFilter, fromDate, toDate, sortCombo, clearBtn);

        // Table columns
        TableColumn<Mission, String> codeCol = new TableColumn<>("CODE");
        codeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMissionCode()));
        codeCol.setPrefWidth(105);

        TableColumn<Mission, String> nameCol = new TableColumn<>("MISSION");
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMissionName()));
        nameCol.setPrefWidth(200);

        TableColumn<Mission, String> destCol = new TableColumn<>("DESTINATION");
        destCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPlanetName()));
        destCol.setPrefWidth(115);

        TableColumn<Mission, String> craftCol = new TableColumn<>("SPACECRAFT");
        craftCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getSpacecraftName() != null ? c.getValue().getSpacecraftName() : "Unassigned"));
        craftCol.setPrefWidth(150);

        TableColumn<Mission, String> launchCol = new TableColumn<>("LAUNCH");
        launchCol.setCellValueFactory(c -> new SimpleStringProperty(DateUtil.formatDate(c.getValue().getLaunchDate())));
        launchCol.setPrefWidth(110);

        TableColumn<Mission, MissionStatus> statusCol = new TableColumn<>("STATUS");
        statusCol.setCellValueFactory(c -> new javafx.beans.property.SimpleObjectProperty<>(c.getValue().getMissionStatus()));
        statusCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(MissionStatus item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty || item == null ? null : MissionStatusIndicator.of(item));
            }
        });
        statusCol.setPrefWidth(120);

        TableColumn<Mission, String> crewCol = new TableColumn<>("CREW");
        crewCol.setCellValueFactory(c -> {
            Mission m = c.getValue();
            String cap = m.getSpacecraftCapacity() != null ? "/" + m.getSpacecraftCapacity() : "";
            return new SimpleStringProperty(m.getCrewCount() + cap);
        });
        crewCol.setPrefWidth(65);

        table.addColumns(codeCol, nameCol, destCol, craftCol, launchCol, statusCol, crewCol);
        table.getSelectionModel().selectedItemProperty().addListener((o, a, m) -> {
            selected = m;
            renderDetail(m);
        });

        // Pagination footer
        prevBtn.getStyleClass().add("btn-outline");
        nextBtn.getStyleClass().add("btn-outline");
        prevBtn.setOnAction(e -> { if (page > 0) { page--; load(); } });
        nextBtn.setOnAction(e -> { if ((page + 1) * PAGE_SIZE < totalFiltered) { page++; load(); } });
        pageLabel.getStyleClass().add("mono-sm");
        HBox pager = new HBox(10, prevBtn, pageLabel, nextBtn);
        pager.setAlignment(Pos.CENTER_LEFT);

        VBox leftPane = new VBox(10, table, pager);
        VBox.setVgrow(table, javafx.scene.layout.Priority.ALWAYS);
        HBox.setHgrow(leftPane, javafx.scene.layout.Priority.ALWAYS);

        // Right editorial detail drawer
        detailPane.setPrefWidth(360);
        detailPane.setMinWidth(320);
        detailPane.setPadding(new Insets(16));
        detailPane.getStyleClass().add("orbit-surface");
        ScrollPane detailScroll = new ScrollPane(detailPane);
        detailScroll.setFitToWidth(true);
        detailScroll.setPrefWidth(375);
        detailScroll.setMinWidth(330);
        renderDetail(null);

        HBox body = new HBox(16, leftPane, detailScroll);
        VBox.setVgrow(body, javafx.scene.layout.Priority.ALWAYS);

        root.getChildren().addAll(header, filters, body);
    }

    private void loadFilterOptions() {
        AsyncRunner.run(() -> ctx.services().planets().findAll(),
                planets -> {
                    planetFilter.getItems().clear();
                    planetFilter.getItems().add(null);
                    planetFilter.getItems().addAll(planets);
                }, err -> {});
    }

    public void load() {
        String kw = searchField.getText();
        MissionStatus st = statusFilter.getValue();
        Long planetId = planetFilter.getValue() != null ? planetFilter.getValue().getPlanetId() : null;
        LocalDate from = fromDate.getValue();
        LocalDate to = toDate.getValue();

        String sortSel = sortCombo.getValue();
        String sortBy = "launch_date";
        boolean asc = false;
        if ("Launch Date (Oldest)".equals(sortSel)) { sortBy = "launch_date"; asc = true; }
        else if ("Code (A–Z)".equals(sortSel)) { sortBy = "code"; asc = true; }
        else if ("Priority (High)".equals(sortSel)) { sortBy = "priority"; asc = false; }
        else if ("Budget (High)".equals(sortSel)) { sortBy = "budget"; asc = false; }

        final String fSort = sortBy;
        final boolean fAsc = asc;

        AsyncRunner.run(() -> {
            int count = ctx.services().missions().countFiltered(kw, st, planetId, from, to);
            List<Mission> rows = ctx.services().missions().filter(kw, st, planetId, from, to, fSort, fAsc, PAGE_SIZE, page * PAGE_SIZE);
            return new Object[]{count, rows};
        }, res -> {
            totalFiltered = (Integer) res[0];
            @SuppressWarnings("unchecked")
            List<Mission> rows = (List<Mission>) res[1];
            table.setItems(FXCollections.observableArrayList(rows));
            int totalPages = Math.max(1, (int) Math.ceil(totalFiltered / (double) PAGE_SIZE));
            pageLabel.setText("Page " + (page + 1) + " of " + totalPages + "  (" + totalFiltered + " missions)");
            prevBtn.setDisable(page <= 0);
            nextBtn.setDisable((page + 1) * PAGE_SIZE >= totalFiltered);
            if (selected != null) {
                rows.stream().filter(r -> r.getMissionId() == selected.getMissionId()).findFirst()
                        .ifPresent(r -> { table.getSelectionModel().select(r); renderDetail(r); });
            } else if (!rows.isEmpty()) {
                table.getSelectionModel().selectFirst();
            }
        }, err -> ctx.toastError("Failed to load missions: " + AlertUtil.friendlyMessage(err)));
    }

    private void renderDetail(Mission m) {
        detailPane.getChildren().clear();
        if (m == null) {
            Label empty = new Label("Select a mission to inspect details, crew and status controls.");
            empty.getStyleClass().add("text-muted");
            empty.setWrapText(true);
            detailPane.getChildren().add(empty);
            return;
        }
        ImageView heroImg = ImageCatalog.coverView(ImageCatalog.forMissionHero(m.getPlanetName(), m.getMissionCode()), 326, 150);

        HBox top = new HBox(8, new Label(m.getMissionCode()), MissionStatusIndicator.of(m.getMissionStatus()));
        top.setAlignment(Pos.CENTER_LEFT);
        ((Label) top.getChildren().get(0)).getStyleClass().add("mono-gold");

        Label title = new Label(m.getMissionName());
        title.getStyleClass().add("editorial-h2");
        title.setWrapText(true);

        GridPane meta = new GridPane();
        meta.setHgap(14); meta.setVgap(6);
        addMeta(meta, 0, "DESTINATION", m.getPlanetName());
        addMeta(meta, 1, "SPACECRAFT", m.getSpacecraftName() != null ? m.getSpacecraftName() : "Unassigned");
        addMeta(meta, 2, "TYPE / PRIORITY", (m.getMissionType() != null ? m.getMissionType() : "—") + "  ·  " + (m.getPriority() != null ? m.getPriority().label() : "—"));
        addMeta(meta, 3, "LAUNCH → RETURN", DateUtil.formatDate(m.getLaunchDate()) + "  →  " + DateUtil.formatDate(m.getReturnDate()));
        addMeta(meta, 4, "BUDGET", FormatUtil.money(m.getBudget()));

        Label objLbl = new Label(m.getObjectives() != null ? m.getObjectives() : "No objectives recorded.");
        objLbl.getStyleClass().add("text-secondary");
        objLbl.setWrapText(true);

        detailPane.getChildren().addAll(heroImg, top, title, meta, objLbl);

        boolean canWrite = UserSession.current().map(UserSession::canWrite).orElse(false);
        if (canWrite) {
            // Status transition actions
            var nextStates = m.getMissionStatus().allowedTransitions();
            if (!nextStates.isEmpty()) {
                Label stLbl = new Label("TRANSITION STATUS");
                stLbl.getStyleClass().add("kpi-label");
                HBox transBtns = new HBox(6);
                for (MissionStatus target : nextStates) {
                    Button tb = new Button("→ " + target.label());
                    tb.getStyleClass().add(target == MissionStatus.IN_PROGRESS || target == MissionStatus.COMPLETED ? "btn-primary" : "btn-outline");
                    tb.setStyle("-fx-font-size: 11px; -fx-padding: 5 9 5 9;");
                    tb.setOnAction(e -> transitionStatus(m, target));
                    transBtns.getChildren().add(tb);
                }
                detailPane.getChildren().addAll(new Separator(), stLbl, transBtns);
            }

            Button editBtn = new Button("Edit");
            editBtn.getStyleClass().add("btn-outline");
            editBtn.setOnAction(e -> openMissionForm(m));

            Button crewBtn = new Button("Manage Crew");
            crewBtn.getStyleClass().add("btn-outline");
            crewBtn.setOnAction(e -> ctx.navigate("crew"));

            Button delBtn = new Button("Delete");
            delBtn.getStyleClass().add("btn-danger");
            delBtn.setOnAction(e -> deleteMission(m));

            detailPane.getChildren().addAll(new Separator(), new HBox(8, editBtn, crewBtn, delBtn));
        }

        // Load assigned crew and recent logs asynchronously
        VBox crewBox = new VBox(4);
        Label ck = new Label("ASSIGNED CREW");
        ck.getStyleClass().add("kpi-label");
        crewBox.getChildren().add(ck);

        VBox logBox = new VBox(4);
        Label lk = new Label("RECENT LOGS");
        lk.getStyleClass().add("kpi-label");
        logBox.getChildren().add(lk);

        detailPane.getChildren().addAll(new Separator(), crewBox, new Separator(), logBox);

        AsyncRunner.run(() -> new Object[]{
                ctx.services().missions().crewForMission(m.getMissionId()),
                ctx.services().missions().logsForMission(m.getMissionId())
        }, res -> {
            @SuppressWarnings("unchecked")
            List<MissionCrew> crew = (List<MissionCrew>) res[0];
            @SuppressWarnings("unchecked")
            List<MissionLog> logs = (List<MissionLog>) res[1];
            if (crew.isEmpty()) {
                Label none = new Label("No crew assigned.");
                none.getStyleClass().add("text-muted");
                crewBox.getChildren().add(none);
            } else {
                for (MissionCrew c : crew) {
                    Label row = new Label("• " + c.getAstronautName() + " — " + c.getCrewRole());
                    row.getStyleClass().add("text-primary");
                    crewBox.getChildren().add(row);
                }
            }
            if (logs.isEmpty()) {
                Label none = new Label("No activity logs yet.");
                none.getStyleClass().add("text-muted");
                logBox.getChildren().add(none);
            } else {
                for (int i = 0; i < Math.min(4, logs.size()); i++) {
                    MissionLog l = logs.get(i);
                    Label row = new Label("[" + l.getSeverity().name() + "] " + l.getTitle());
                    row.getStyleClass().add("mono-sm");
                    row.setWrapText(true);
                    logBox.getChildren().add(row);
                }
            }
        }, err -> {});
    }

    private void addMeta(GridPane g, int row, String k, String v) {
        Label kl = new Label(k); kl.getStyleClass().add("kpi-label");
        Label vl = new Label(v != null ? v : "—"); vl.getStyleClass().add("mono-sm"); vl.setStyle("-fx-text-fill: #F2F0EA;");
        g.add(kl, 0, row);
        g.add(vl, 1, row);
    }

    private void transitionStatus(Mission m, MissionStatus target) {
        if (!AlertUtil.confirm(ctx.stage(), "Confirm Status Change",
                "Transition " + m.getMissionCode() + " from " + m.getMissionStatus().label() + " to " + target.label() + "?",
                "Confirm")) return;
        AsyncRunner.run(() -> {
            ctx.services().missions().changeMissionStatus(m.getMissionId(), target);
            return null;
        }, ok -> {
            ctx.toastSuccess(m.getMissionCode() + " is now " + target.label() + ".");
            ctx.refreshAlertBadge();
            load();
        }, err -> ctx.toastError(AlertUtil.friendlyMessage(err)));
    }

    private void deleteMission(Mission m) {
        if (!AlertUtil.confirm(ctx.stage(), "Delete Mission",
                "Permanently delete mission " + m.getMissionCode() + " (" + m.getMissionName() + ") and its crew/logs?",
                "Delete")) return;
        AsyncRunner.run(() -> {
            ctx.services().missions().deleteMission(m.getMissionId());
            return null;
        }, ok -> {
            selected = null;
            ctx.toastSuccess("Mission " + m.getMissionCode() + " deleted.");
            ctx.refreshAlertBadge();
            load();
        }, err -> ctx.toastError(AlertUtil.friendlyMessage(err)));
    }

    private void openMissionForm(Mission existing) {
        boolean isEdit = existing != null;
        List<Planet> planets = ctx.services().planets().findAll();
        List<Spacecraft> crafts = ctx.services().spacecraft().findAll();

        GridPane form = new GridPane();
        form.setHgap(12); form.setVgap(10);

        TextField codeF = new TextField(isEdit ? existing.getMissionCode() : "");
        codeF.setPromptText("e.g. ARES-02");
        TextField nameF = new TextField(isEdit ? existing.getMissionName() : "");
        ComboBox<Planet> planetCb = new ComboBox<>(FXCollections.observableArrayList(planets));
        if (isEdit) planets.stream().filter(p -> p.getPlanetId() == existing.getPlanetId()).findFirst().ifPresent(planetCb::setValue);
        else if (!planets.isEmpty()) planetCb.getSelectionModel().selectFirst();

        ComboBox<Spacecraft> craftCb = new ComboBox<>();
        craftCb.getItems().add(null);
        craftCb.getItems().addAll(crafts);
        if (isEdit && existing.getSpacecraftId() != null) {
            crafts.stream().filter(s -> s.getSpacecraftId() == existing.getSpacecraftId()).findFirst().ifPresent(craftCb::setValue);
        }

        TextField typeF = new TextField(isEdit && existing.getMissionType() != null ? existing.getMissionType() : "Crewed Exploration");
        ComboBox<Priority> prioCb = new ComboBox<>(FXCollections.observableArrayList(Priority.values()));
        prioCb.setValue(isEdit && existing.getPriority() != null ? existing.getPriority() : Priority.MEDIUM);

        DatePicker launchDp = new DatePicker(isEdit ? existing.getLaunchDate() : LocalDate.now().plusMonths(3));
        DatePicker returnDp = new DatePicker(isEdit ? existing.getReturnDate() : LocalDate.now().plusMonths(9));
        TextField budgetF = new TextField(isEdit && existing.getBudget() != null ? existing.getBudget().toPlainString() : "");
        budgetF.setPromptText("USD (e.g. 1500000000)");
        TextArea objF = new TextArea(isEdit && existing.getObjectives() != null ? existing.getObjectives() : "");
        objF.setPrefRowCount(3);

        addFormRow(form, 0, "Mission Code *", codeF);
        addFormRow(form, 1, "Mission Name *", nameF);
        addFormRow(form, 2, "Destination *", planetCb);
        addFormRow(form, 3, "Spacecraft", craftCb);
        addFormRow(form, 4, "Mission Type", typeF);
        addFormRow(form, 5, "Priority", prioCb);
        addFormRow(form, 6, "Launch Date", launchDp);
        addFormRow(form, 7, "Return Date", returnDp);
        addFormRow(form, 8, "Budget (USD)", budgetF);
        addFormRow(form, 9, "Objectives", objF);

        ModalDialog.open(ctx.stage(),
                isEdit ? "Edit Mission " + existing.getMissionCode() : "Create New Mission",
                "All fields are validated and saved directly to PostgreSQL.",
                form, isEdit ? "Save Changes" : "Create Mission",
                () -> {
                    List<String> errs = new ArrayList<>();
                    BigDecimal budget = ValidationUtil.parseDecimal(budgetF.getText(), "Budget", errs);
                    if (!errs.isEmpty()) throw new com.orbit.exception.ValidationException(errs);
                    if (planetCb.getValue() == null) throw new com.orbit.exception.ValidationException("Destination is required.");

                    Mission m = isEdit ? existing : new Mission();
                    m.setMissionCode(codeF.getText().trim().toUpperCase());
                    m.setMissionName(nameF.getText().trim());
                    m.setPlanetId(planetCb.getValue().getPlanetId());
                    m.setSpacecraftId(craftCb.getValue() != null ? craftCb.getValue().getSpacecraftId() : null);
                    m.setMissionType(ValidationUtil.trimToNull(typeF.getText()));
                    m.setPriority(prioCb.getValue());
                    m.setLaunchDate(launchDp.getValue());
                    m.setReturnDate(returnDp.getValue());
                    m.setBudget(budget);
                    m.setObjectives(ValidationUtil.trimToNull(objF.getText()));
                    if (!isEdit) m.setMissionStatus(MissionStatus.PLANNED);

                    if (isEdit) {
                        ctx.services().missions().updateMission(m);
                        return m;
                    } else {
                        return ctx.services().missions().createMission(m);
                    }
                }).ifPresent(saved -> {
                    selected = saved;
                    ctx.toastSuccess(isEdit ? "Mission updated." : "Mission " + saved.getMissionCode() + " created.");
                    load();
                });
    }

    private void addFormRow(GridPane g, int row, String label, Node field) {
        Label l = new Label(label);
        l.getStyleClass().add("text-secondary");
        l.setMinWidth(120);
        g.add(l, 0, row);
        g.add(field, 1, row);
        GridPane.setHgrow(field, javafx.scene.layout.Priority.ALWAYS);
    }
}
