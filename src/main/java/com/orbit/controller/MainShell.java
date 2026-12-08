package com.orbit.controller;

import com.orbit.model.Mission;
import com.orbit.model.Role;
import com.orbit.model.Severity;
import com.orbit.model.User;
import com.orbit.service.ServiceRegistry;
import com.orbit.session.UserSession;
import com.orbit.ui.component.ModalDialog;
import com.orbit.ui.component.TopNavigation;
import com.orbit.util.AlertUtil;
import com.orbit.util.AsyncRunner;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Main authenticated desktop shell:
 * TopNavigation + optional contextual sub-navigation + routed module viewport + toast overlay.
 */
public class MainShell {

    private final Stage stage;
    private final ServiceRegistry services;
    private final Runnable onSignOut;

    private final StackPane rootStack = new StackPane();
    private final BorderPane layout = new BorderPane();
    private final HBox subNav = new HBox(4);
    private final TopNavigation topNav;
    private final AppContext ctx;

    private DashboardController dashboardController;
    private String currentRoute = "dashboard";

    public MainShell(Stage stage, ServiceRegistry services, User user, Runnable onSignOut) {
        this.stage = stage;
        this.services = services;
        this.onSignOut = onSignOut;

        this.ctx = new AppContext(
                stage, services, rootStack,
                this::navigate,
                this::openMissionDetail,
                this::openExploreCategory,
                this::refreshAlertCount);

        this.topNav = new TopNavigation(
                user,
                this::navigate,
                this::handleGlobalSearch,
                () -> {
                    navigate("live");
                    if (layout.getCenter() != null) {
                        MissionLogController c = new MissionLogController(ctx);
                        c.filterSeverity(Severity.CRITICAL);
                        layout.setCenter(c.getView());
                    }
                },
                () -> navigate(currentRoute),
                () -> openChangePasswordDialog(false),
                this::signOut);

        subNav.getStyleClass().add("sub-nav");
        subNav.setAlignment(Pos.CENTER_LEFT);
        subNav.setVisible(false);
        subNav.setManaged(false);

        VBox headerWrap = new VBox(topNav, subNav);
        layout.setTop(headerWrap);
        layout.getStyleClass().add("orbit-shell");

        rootStack.getChildren().add(layout);
        navigate("dashboard");
        refreshAlertCount();

        if (user.isMustChangePassword()) {
            javafx.application.Platform.runLater(() -> openChangePasswordDialog(true));
        }
    }

    public StackPane getView() {
        return rootStack;
    }

    public void dispose() {
        if (dashboardController != null) dashboardController.dispose();
    }

    public void navigate(String route) {
        if (dashboardController != null && !"dashboard".equals(route)) {
            dashboardController.dispose();
            dashboardController = null;
        }
        currentRoute = route;
        configureSubNav(route);

        switch (route) {
            case "dashboard" -> {
                topNav.setActive("dashboard");
                dashboardController = new DashboardController(ctx);
                layout.setCenter(dashboardController.getView());
            }
            case "missions" -> {
                topNav.setActive("missions");
                layout.setCenter(new MissionController(ctx).getView());
            }
            case "crew" -> {
                topNav.setActive("missions");
                layout.setCenter(new CrewController(ctx).getView());
            }
            case "fleet", "spacecraft" -> {
                topNav.setActive("fleet");
                layout.setCenter(new SpacecraftController(ctx).getView());
            }
            case "astronauts" -> {
                topNav.setActive("fleet");
                layout.setCenter(new AstronautController(ctx).getView());
            }
            case "explore" -> {
                topNav.setActive("explore");
                layout.setCenter(new PlanetController(ctx).getView());
            }
            case "live" -> {
                topNav.setActive("live");
                layout.setCenter(new MissionLogController(ctx).getView());
            }
            case "reports" -> {
                topNav.setActive("reports");
                layout.setCenter(new ReportController(ctx).getView());
            }
            case "users" -> {
                if (UserSession.current().map(UserSession::isAdmin).orElse(false)) {
                    topNav.setActive("reports");
                    layout.setCenter(new UserController(ctx).getView());
                } else {
                    ctx.toastError("Administrator privileges required.");
                }
            }
            default -> navigate("dashboard");
        }
    }

    private void configureSubNav(String route) {
        subNav.getChildren().clear();
        boolean show = false;
        if ("missions".equals(route) || "crew".equals(route)) {
            addSubBtn("All Missions", "missions", "missions".equals(route));
            addSubBtn("Crew Assignment", "crew", "crew".equals(route));
            show = true;
        } else if ("fleet".equals(route) || "spacecraft".equals(route) || "astronauts".equals(route)) {
            addSubBtn("Spacecraft Fleet", "fleet", !"astronauts".equals(route));
            addSubBtn("Astronaut Corps", "astronauts", "astronauts".equals(route));
            show = true;
        } else if ("reports".equals(route) || "users".equals(route)) {
            addSubBtn("Analytics & CSV Export", "reports", "reports".equals(route));
            if (UserSession.current().map(UserSession::isAdmin).orElse(false)) {
                addSubBtn("User Management (Admin)", "users", "users".equals(route));
            }
            show = true;
        }
        subNav.setVisible(show);
        subNav.setManaged(show);
    }

    private void addSubBtn(String label, String route, boolean active) {
        Button b = new Button(label);
        b.getStyleClass().add("sub-nav-btn");
        if (active) b.getStyleClass().add("sub-nav-btn-active");
        b.setOnAction(e -> navigate(route));
        subNav.getChildren().add(b);
    }

    private void openMissionDetail(Mission m) {
        if (dashboardController != null) {
            dashboardController.dispose();
            dashboardController = null;
        }
        currentRoute = "missions";
        configureSubNav("missions");
        topNav.setActive("missions");
        MissionController mc = new MissionController(ctx);
        mc.selectAndInspect(m);
        layout.setCenter(mc.getView());
    }

    private void openExploreCategory(String category) {
        if (dashboardController != null) {
            dashboardController.dispose();
            dashboardController = null;
        }
        currentRoute = "explore";
        configureSubNav("explore");
        topNav.setActive("explore");
        PlanetController pc = new PlanetController(ctx);
        pc.filterByType(category);
        layout.setCenter(pc.getView());
    }

    private void handleGlobalSearch(String keyword) {
        if (keyword == null || keyword.isBlank()) return;
        if (dashboardController != null) {
            dashboardController.dispose();
            dashboardController = null;
        }
        currentRoute = "missions";
        configureSubNav("missions");
        topNav.setActive("missions");
        MissionController mc = new MissionController(ctx);
        mc.applySearch(keyword);
        layout.setCenter(mc.getView());
    }

    private void refreshAlertCount() {
        AsyncRunner.run(() -> services.logDAO().countBySeverity(Severity.CRITICAL),
                topNav::setCriticalAlertCount, err -> {});
    }

    private void openChangePasswordDialog(boolean promptedFirstLogin) {
        GridPane form = new GridPane();
        form.setHgap(12); form.setVgap(10);
        PasswordField cur = new PasswordField();
        PasswordField next = new PasswordField();
        PasswordField conf = new PasswordField();
        next.setPromptText("Min 8 chars: upper, lower, digit, symbol");

        Label l0 = new Label("Current Password *"); l0.getStyleClass().add("text-secondary");
        Label l1 = new Label("New Password *"); l1.getStyleClass().add("text-secondary");
        Label l2 = new Label("Confirm Password *"); l2.getStyleClass().add("text-secondary");
        form.add(l0, 0, 0); form.add(cur, 1, 0);
        form.add(l1, 0, 1); form.add(next, 1, 1);
        form.add(l2, 0, 2); form.add(conf, 1, 2);
        GridPane.setHgrow(cur, Priority.ALWAYS);
        GridPane.setHgrow(next, Priority.ALWAYS);
        GridPane.setHgrow(conf, Priority.ALWAYS);

        ModalDialog.open(stage,
                promptedFirstLogin ? "Default Password Change Recommended" : "Change Password",
                promptedFirstLogin
                        ? "You signed in with a default/reset password. Please set a personal password now."
                        : "Update your ORBIT account password.",
                form, "Update Password", () -> {
                    if (!next.getText().equals(conf.getText())) {
                        throw new com.orbit.exception.ValidationException("New passwords do not match.");
                    }
                    services.auth().changeOwnPassword(cur.getText(), next.getText());
                    return Boolean.TRUE;
                }).ifPresent(ok -> ctx.toastSuccess("Password updated."));
    }

    private void signOut() {
        dispose();
        services.auth().logout();
        onSignOut.run();
    }
}
