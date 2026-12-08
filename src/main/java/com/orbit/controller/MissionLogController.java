package com.orbit.controller;

import com.orbit.model.Mission;
import com.orbit.model.MissionLog;
import com.orbit.model.Severity;
import com.orbit.session.UserSession;
import com.orbit.ui.component.MissionStatusIndicator;
import com.orbit.ui.component.ModalDialog;
import com.orbit.ui.component.SearchField;
import com.orbit.ui.component.SectionHeader;
import com.orbit.util.AlertUtil;
import com.orbit.util.AsyncRunner;
import com.orbit.util.DateUtil;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

/** Live Operations / Mission Logs timeline with severity badges, filtering, and log entry creation. */
public class MissionLogController {

    private final AppContext ctx;
    private final VBox root = new VBox(14);
    private final VBox timelineBox = new VBox(8);

    private final ComboBox<Mission> missionFilter = new ComboBox<>();
    private final ComboBox<Severity> severityFilter = new ComboBox<>();
    private final ComboBox<String> typeFilter = new ComboBox<>();
    private final SearchField searchField;

    public MissionLogController(AppContext ctx) {
        this.ctx = ctx;
        this.searchField = new SearchField("Search titles & descriptions…", q -> load());
        buildUi();
        loadMissions();
        load();
    }

    public Node getView() { return root; }

    public void filterSeverity(Severity sev) {
        severityFilter.setValue(sev);
        load();
    }

    private void buildUi() {
        root.setPadding(new Insets(22, 24, 22, 24));
        root.getStyleClass().add("orbit-shell");

        boolean canWrite = UserSession.current().map(UserSession::canWrite).orElse(false);

        Button newLogBtn = new Button("+ RECORD LOG");
        newLogBtn.getStyleClass().add("btn-primary");
        newLogBtn.setVisible(canWrite);
        newLogBtn.setManaged(canWrite);
        newLogBtn.setOnAction(e -> openNewLogDialog());

        Button refreshBtn = new Button("↻ Refresh");
        refreshBtn.getStyleClass().add("btn-outline");
        refreshBtn.setOnAction(e -> load());

        SectionHeader header = new SectionHeader("LIVE OPERATIONS", "Mission Activity Timeline", refreshBtn, newLogBtn);

        HBox filters = new HBox(10);
        filters.setAlignment(Pos.CENTER_LEFT);
        missionFilter.setPromptText("All missions");
        missionFilter.setPrefWidth(210);
        missionFilter.setOnAction(e -> load());

        severityFilter.setPromptText("All severities");
        severityFilter.getItems().add(null);
        severityFilter.getItems().addAll(Severity.values());
        severityFilter.setOnAction(e -> load());

        typeFilter.setPromptText("All types");
        typeFilter.getItems().addAll(null, "LAUNCH", "NAVIGATION", "SYSTEMS", "COMMS", "CREW", "SCIENCE", "PREPARATION", "RECOVERY", "DECISION", "PLANNING");
        typeFilter.setOnAction(e -> load());

        searchField.setPrefWidth(240);

        Button clearBtn = new Button("Clear");
        clearBtn.getStyleClass().add("btn-ghost");
        clearBtn.setOnAction(e -> {
            missionFilter.setValue(null);
            severityFilter.setValue(null);
            typeFilter.setValue(null);
            searchField.clear();
            load();
        });
        filters.getChildren().addAll(missionFilter, severityFilter, typeFilter, searchField, clearBtn);

        ScrollPane scroll = new ScrollPane(timelineBox);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        root.getChildren().addAll(header, filters, scroll);
    }

    private void loadMissions() {
        AsyncRunner.run(() -> ctx.services().missions().findAll(),
                list -> {
                    missionFilter.getItems().clear();
                    missionFilter.getItems().add(null);
                    missionFilter.getItems().addAll(list);
                }, err -> {});
    }

    public void load() {
        Long mId = missionFilter.getValue() != null ? missionFilter.getValue().getMissionId() : null;
        Severity sev = severityFilter.getValue();
        String type = typeFilter.getValue();
        String kw = searchField.getText();
        AsyncRunner.run(() -> ctx.services().missions().filterLogs(mId, sev, type, kw),
                this::renderLogs,
                err -> ctx.toastError(AlertUtil.friendlyMessage(err)));
    }

    private void renderLogs(List<MissionLog> logs) {
        timelineBox.getChildren().clear();
        if (logs.isEmpty()) {
            Label empty = new Label("No operational logs match the selected filters.");
            empty.getStyleClass().add("text-muted");
            empty.setPadding(new Insets(24));
            timelineBox.getChildren().add(empty);
            return;
        }
        boolean canWrite = UserSession.current().map(UserSession::canWrite).orElse(false);
        for (MissionLog l : logs) {
            HBox card = new HBox(14);
            card.setAlignment(Pos.TOP_LEFT);
            card.setPadding(new Insets(12, 16, 12, 16));
            card.getStyleClass().add("orbit-surface");

            String stripeColor = switch (l.getSeverity()) {
                case CRITICAL -> "#D87979";
                case WARNING -> "#D7B46A";
                case SUCCESS -> "#79C991";
                default -> "#79C9D6";
            };
            card.setStyle("-fx-border-color: #292929 #292929 #292929 " + stripeColor + "; -fx-border-width: 1 1 1 3;");

            VBox leftCol = new VBox(4);
            leftCol.setMinWidth(155);
            Label ts = new Label(DateUtil.formatDateTime(l.getLogDate()));
            ts.getStyleClass().add("mono-sm");
            Label code = new Label(l.getMissionCode());
            code.getStyleClass().add("mono-gold");
            leftCol.getChildren().addAll(ts, code, MissionStatusIndicator.of(l.getSeverity()));

            VBox main = new VBox(4);
            HBox.setHgrow(main, Priority.ALWAYS);
            HBox titleRow = new HBox(8);
            titleRow.setAlignment(Pos.CENTER_LEFT);
            Label title = new Label(l.getTitle());
            title.getStyleClass().add("text-primary");
            title.setStyle("-fx-font-size: 14px; -fx-font-weight: 500;");
            Label typeBadge = new Label(l.getLogType() != null ? l.getLogType().toUpperCase() : "LOG");
            typeBadge.getStyleClass().addAll("badge", "badge-muted");
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            Label author = new Label(l.getCreatedByUsername() != null ? "by " + l.getCreatedByUsername() : "");
            author.getStyleClass().add("mono-sm");
            titleRow.getChildren().addAll(title, typeBadge, sp, author);

            Label desc = new Label(l.getDescription());
            desc.getStyleClass().add("text-secondary");
            desc.setWrapText(true);
            main.getChildren().addAll(titleRow, desc);

            card.getChildren().addAll(leftCol, main);
            if (canWrite) {
                Button del = new Button("×");
                del.getStyleClass().add("btn-ghost");
                del.setOnAction(e -> {
                    if (AlertUtil.confirm(ctx.stage(), "Delete Log", "Delete log entry '" + l.getTitle() + "'?", "Delete")) {
                        AsyncRunner.run(() -> { ctx.services().missions().deleteLog(l.getLogId()); return null; },
                                ok -> { ctx.toastInfo("Log deleted."); ctx.refreshAlertBadge(); load(); },
                                err -> ctx.toastError(AlertUtil.friendlyMessage(err)));
                    }
                });
                card.getChildren().add(del);
            }
            timelineBox.getChildren().add(card);
        }
    }

    private void openNewLogDialog() {
        List<Mission> missions = ctx.services().missions().findAll();
        GridPane form = new GridPane();
        form.setHgap(12); form.setVgap(10);

        ComboBox<Mission> mCb = new ComboBox<>(FXCollections.observableArrayList(missions));
        if (!missions.isEmpty()) mCb.getSelectionModel().selectFirst();
        ComboBox<Severity> sevCb = new ComboBox<>(FXCollections.observableArrayList(Severity.values()));
        sevCb.setValue(Severity.INFO);
        ComboBox<String> typeCb = new ComboBox<>(FXCollections.observableArrayList(
                "SYSTEMS", "COMMS", "NAVIGATION", "CREW", "SCIENCE", "LAUNCH", "PREPARATION", "RECOVERY", "DECISION"));
        typeCb.setEditable(true);
        typeCb.setValue("SYSTEMS");
        TextField titleF = new TextField();
        titleF.setPromptText("Concise event summary");
        TextArea descF = new TextArea();
        descF.setPrefRowCount(4);

        addRow(form, 0, "Mission *", mCb);
        addRow(form, 1, "Severity *", sevCb);
        addRow(form, 2, "Log Type *", typeCb);
        addRow(form, 3, "Title *", titleF);
        addRow(form, 4, "Description *", descF);

        ModalDialog.open(ctx.stage(), "Record Operational Log",
                "Entries are timestamped and permanently associated with the selected mission.",
                form, "Record Entry", () -> {
                    if (mCb.getValue() == null) throw new com.orbit.exception.ValidationException("Mission is required.");
                    MissionLog log = new MissionLog();
                    log.setMissionId(mCb.getValue().getMissionId());
                    log.setSeverity(sevCb.getValue());
                    String t = typeCb.getEditor().getText() != null && !typeCb.getEditor().getText().isBlank()
                            ? typeCb.getEditor().getText().trim().toUpperCase() : typeCb.getValue();
                    log.setLogType(t);
                    log.setTitle(titleF.getText().trim());
                    log.setDescription(descF.getText().trim());
                    return ctx.services().missions().createLog(log);
                }).ifPresent(created -> {
                    ctx.toastSuccess("Log entry recorded.");
                    ctx.refreshAlertBadge();
                    load();
                });
    }

    private void addRow(GridPane g, int r, String lbl, Node f) {
        Label l = new Label(lbl); l.getStyleClass().add("text-secondary"); l.setMinWidth(105);
        g.add(l, 0, r); g.add(f, 1, r);
        GridPane.setHgrow(f, Priority.ALWAYS);
    }
}
