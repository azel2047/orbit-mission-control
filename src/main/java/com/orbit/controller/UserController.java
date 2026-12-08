package com.orbit.controller;

import com.orbit.model.Role;
import com.orbit.model.User;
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
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** ADMIN-only User Management module. Protects the last active administrator account. */
public class UserController {

    private final AppContext ctx;
    private final VBox root = new VBox(14);
    private final DataTable<User> table = new DataTable<>("No users found.");
    private final SearchField searchField;
    private final ComboBox<Role> roleFilter = new ComboBox<>();

    public UserController(AppContext ctx) {
        this.ctx = ctx;
        this.searchField = new SearchField("Search username, name, email…", q -> load());
        buildUi();
        load();
    }

    public Node getView() { return root; }

    private void buildUi() {
        root.setPadding(new Insets(22, 24, 22, 24));
        root.getStyleClass().add("orbit-shell");

        Button addBtn = new Button("+ CREATE USER");
        addBtn.getStyleClass().add("btn-primary");
        addBtn.setOnAction(e -> openUserForm(null));

        Button refreshBtn = new Button("↻ Refresh");
        refreshBtn.getStyleClass().add("btn-outline");
        refreshBtn.setOnAction(e -> load());

        SectionHeader header = new SectionHeader("ADMINISTRATION", "User Account Management", refreshBtn, addBtn);

        HBox filters = new HBox(10);
        filters.setAlignment(Pos.CENTER_LEFT);
        searchField.setPrefWidth(270);
        roleFilter.setPromptText("All roles");
        roleFilter.getItems().add(null);
        roleFilter.getItems().addAll(Role.values());
        roleFilter.setOnAction(e -> load());
        filters.getChildren().addAll(searchField, roleFilter);

        TableColumn<User, String> userCol = new TableColumn<>("USERNAME");
        userCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getUsername()));
        userCol.setPrefWidth(140);

        TableColumn<User, String> nameCol = new TableColumn<>("FULL NAME");
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getFullName()));
        nameCol.setPrefWidth(190);

        TableColumn<User, String> emailCol = new TableColumn<>("EMAIL");
        emailCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getEmail() != null ? c.getValue().getEmail() : "—"));
        emailCol.setPrefWidth(210);

        TableColumn<User, Role> roleCol = new TableColumn<>("ROLE");
        roleCol.setCellValueFactory(c -> new javafx.beans.property.SimpleObjectProperty<>(c.getValue().getRole()));
        roleCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Role item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setGraphic(null); return; }
                String v = switch (item) {
                    case ADMIN -> "badge-gold";
                    case OPERATOR -> "badge-cyan";
                    case VIEWER -> "badge-muted";
                };
                setGraphic(new MissionStatusIndicator(item.name(), v));
            }
        });
        roleCol.setPrefWidth(115);

        TableColumn<User, Boolean> activeCol = new TableColumn<>("STATUS");
        activeCol.setCellValueFactory(c -> new javafx.beans.property.SimpleObjectProperty<>(c.getValue().isActive()));
        activeCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Boolean item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setGraphic(null); return; }
                setGraphic(new MissionStatusIndicator(item ? "ACTIVE" : "DISABLED", item ? "badge-success" : "badge-danger"));
            }
        });
        activeCol.setPrefWidth(100);

        TableColumn<User, String> createdCol = new TableColumn<>("CREATED");
        createdCol.setCellValueFactory(c -> new SimpleStringProperty(DateUtil.formatDateTime(c.getValue().getCreatedAt())));
        createdCol.setPrefWidth(155);

        TableColumn<User, Void> actCol = new TableColumn<>("ACTIONS");
        actCol.setPrefWidth(240);
        actCol.setCellFactory(col -> new TableCell<>() {
            private final Button edit = new Button("Edit");
            private final Button reset = new Button("Reset PW");
            private final Button toggle = new Button();
            private final HBox box = new HBox(6, edit, reset, toggle);
            {
                edit.getStyleClass().add("btn-outline");
                edit.setStyle("-fx-font-size: 11px; -fx-padding: 3 8 3 8;");
                reset.getStyleClass().add("btn-outline");
                reset.setStyle("-fx-font-size: 11px; -fx-padding: 3 8 3 8;");
                toggle.setStyle("-fx-font-size: 11px; -fx-padding: 3 8 3 8;");
                edit.setOnAction(e -> openUserForm(getTableView().getItems().get(getIndex())));
                reset.setOnAction(e -> openResetPasswordDialog(getTableView().getItems().get(getIndex())));
                toggle.setOnAction(e -> toggleActive(getTableView().getItems().get(getIndex())));
            }
            @Override protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) { setGraphic(null); return; }
                User u = getTableView().getItems().get(getIndex());
                toggle.setText(u.isActive() ? "Deactivate" : "Activate");
                toggle.getStyleClass().setAll(u.isActive() ? "btn-danger" : "btn-outline");
                setGraphic(box);
            }
        });

        table.addColumns(userCol, nameCol, emailCol, roleCol, activeCol, createdCol, actCol);
        VBox.setVgrow(table, Priority.ALWAYS);

        root.getChildren().addAll(header, filters, table);
    }

    public void load() {
        AsyncRunner.run(() -> ctx.services().auth().searchUsers(searchField.getText(), roleFilter.getValue()),
                list -> table.setItems(FXCollections.observableArrayList(list)),
                err -> ctx.toastError(AlertUtil.friendlyMessage(err)));
    }

    private void toggleActive(User u) {
        boolean next = !u.isActive();
        if (!AlertUtil.confirm(ctx.stage(), next ? "Activate User" : "Deactivate User",
                (next ? "Reactivate" : "Deactivate") + " account '" + u.getUsername() + "'?",
                next ? "Activate" : "Deactivate")) return;
        AsyncRunner.run(() -> { ctx.services().auth().setUserActive(u.getUserId(), next); return null; },
                ok -> { ctx.toastSuccess("User " + u.getUsername() + (next ? " activated." : " deactivated.")); load(); },
                err -> ctx.toastError(AlertUtil.friendlyMessage(err)));
    }

    private void openUserForm(User existing) {
        boolean isEdit = existing != null;
        GridPane form = new GridPane();
        form.setHgap(12); form.setVgap(10);

        TextField userF = new TextField(isEdit ? existing.getUsername() : "");
        TextField nameF = new TextField(isEdit ? existing.getFullName() : "");
        TextField emailF = new TextField(isEdit && existing.getEmail() != null ? existing.getEmail() : "");
        ComboBox<Role> roleCb = new ComboBox<>(FXCollections.observableArrayList(Role.values()));
        roleCb.setValue(isEdit ? existing.getRole() : Role.OPERATOR);
        PasswordField pwF = new PasswordField();
        pwF.setPromptText("Min 8 chars: upper, lower, digit, symbol");

        addRow(form, 0, "Username *", userF);
        addRow(form, 1, "Full Name *", nameF);
        addRow(form, 2, "Email", emailF);
        addRow(form, 3, "Role *", roleCb);
        if (!isEdit) addRow(form, 4, "Initial Password *", pwF);

        ModalDialog.open(ctx.stage(),
                isEdit ? "Edit User " + existing.getUsername() : "Create User Account",
                "Passwords are stored exclusively as BCrypt hashes.",
                form, isEdit ? "Save Changes" : "Create User",
                () -> {
                    User u = isEdit ? existing : new User();
                    u.setUsername(userF.getText().trim());
                    u.setFullName(nameF.getText().trim());
                    u.setEmail(ValidationUtil.trimToNull(emailF.getText()));
                    u.setRole(roleCb.getValue());
                    if (isEdit) {
                        ctx.services().auth().updateUser(u);
                        return u;
                    }
                    u.setActive(true);
                    return ctx.services().auth().createUser(u, pwF.getText());
                }).ifPresent(saved -> {
                    ctx.toastSuccess(isEdit ? "User updated." : "User '" + saved.getUsername() + "' created.");
                    load();
                });
    }

    private void openResetPasswordDialog(User u) {
        GridPane form = new GridPane();
        form.setHgap(12); form.setVgap(10);
        PasswordField p1 = new PasswordField();
        PasswordField p2 = new PasswordField();
        p1.setPromptText("Min 8 chars: upper, lower, digit, symbol");
        addRow(form, 0, "New Password *", p1);
        addRow(form, 1, "Confirm Password *", p2);

        ModalDialog.open(ctx.stage(), "Reset Password — " + u.getUsername(),
                "The user will be prompted to update their password on next login.",
                form, "Reset Password", () -> {
                    if (!p1.getText().equals(p2.getText())) {
                        throw new com.orbit.exception.ValidationException("Passwords do not match.");
                    }
                    ctx.services().auth().resetPassword(u.getUserId(), p1.getText(), true);
                    return Boolean.TRUE;
                }).ifPresent(ok -> ctx.toastSuccess("Password reset for " + u.getUsername() + "."));
    }

    private void addRow(GridPane g, int r, String lbl, Node f) {
        Label l = new Label(lbl); l.getStyleClass().add("text-secondary"); l.setMinWidth(130);
        g.add(l, 0, r); g.add(f, 1, r);
        GridPane.setHgrow(f, Priority.ALWAYS);
    }
}
