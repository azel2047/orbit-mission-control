package com.orbit.controller;

import com.orbit.model.Mission;
import com.orbit.model.Severity;
import com.orbit.model.User;
import com.orbit.service.ServiceRegistry;
import com.orbit.session.UserSession;
import com.orbit.ui.component.ModalDialog;
import com.orbit.ui.component.SidebarNavigation;
import com.orbit.ui.component.TopNavigation;
import com.orbit.util.AsyncRunner;
import javafx.animation.FadeTransition;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * Main authenticated shell combining the deep-navy vertical SidebarNavigation rail,
 * compact Mission Control TopNavigation bar, smooth fade transitions, and background NASA sync.
 */
public class MainShell {

    private final Stage stage;
    private final ServiceRegistry services;
    private final Runnable onSignOut;

    private final StackPane rootStack = new StackPane();
    private final BorderPane outerLayout = new BorderPane();
    private final BorderPane contentShell = new BorderPane();
    private final SidebarNavigation sidebar;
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

        this.sidebar = new SidebarNavigation(user, this::navigate);
        this.topNav = new TopNavigation(
                user,
                this::navigate,
                this::handleGlobalSearch,
                () -> {
                    navigate("logs");
                    MissionLogController c = new MissionLogController(ctx);
                    c.filterSeverity(Severity.CRITICAL);
                    setCenterSmooth(c.getView());
                },
                () -> navigate(currentRoute),
                () -> openChangePasswordDialog(false),
                this::signOut);

        contentShell.setTop(topNav);
        contentShell.getStyleClass().add("orbit-shell");

        outerLayout.setLeft(sidebar);
        outerLayout.setCenter(contentShell);
        outerLayout.getStyleClass().add("orbit-shell");

        rootStack.getChildren().add(outerLayout);
        navigate("dashboard");
        refreshAlertCount();
        backgroundNasaSync();

        if (user.isMustChangePassword()) {
            javafx.application.Platform.runLater(() -> openChangePasswordDialog(true));
        }
    }

    public StackPane getView() { return rootStack; }

    public void dispose() {
        topNav.stop();
        if (dashboardController != null) dashboardController.dispose();
    }

    private void backgroundNasaSync() {
        AsyncRunner.run(() -> services.nasaSync().syncAll(false),
                report -> {
                    if (report.succeeded() > 0 && dashboardController != null && "dashboard".equals(currentRoute)) {
                        dashboardController.refresh();
                    }
                }, err -> {});
    }

    public void navigate(String route) {
        if (dashboardController != null && !"dashboard".equals(route)) {
            dashboardController.dispose();
            dashboardController = null;
        }
        currentRoute = route;
        sidebar.setActive(route);

        switch (route) {
            case "dashboard" -> {
                dashboardController = new DashboardController(ctx);
                setCenterSmooth(dashboardController.getView());
            }
            case "missions" -> setCenterSmooth(new MissionController(ctx).getView());
            case "crew" -> setCenterSmooth(new CrewController(ctx).getView());
            case "fleet", "spacecraft" -> {
                sidebar.setActive("fleet");
                setCenterSmooth(new SpacecraftController(ctx).getView());
            }
            case "astronauts" -> setCenterSmooth(new AstronautController(ctx).getView());
            case "explore" -> setCenterSmooth(new PlanetController(ctx).getView());
            case "live" -> setCenterSmooth(new LiveDataCenterController(ctx).getView());
            case "logs" -> setCenterSmooth(new MissionLogController(ctx).getView());
            case "reports" -> setCenterSmooth(new ReportController(ctx).getView());
            case "users" -> {
                if (UserSession.current().map(UserSession::isAdmin).orElse(false)) {
                    setCenterSmooth(new UserController(ctx).getView());
                } else {
                    ctx.toastError("Administrator privileges required.");
                }
            }
            default -> navigate("dashboard");
        }
    }

    private void setCenterSmooth(Node view) {
        view.setOpacity(0.0);
        contentShell.setCenter(view);
        FadeTransition ft = new FadeTransition(Duration.millis(160), view);
        ft.setFromValue(0.0);
        ft.setToValue(1.0);
        ft.play();
    }

    private void openMissionDetail(Mission m) {
        if (dashboardController != null) {
            dashboardController.dispose();
            dashboardController = null;
        }
        currentRoute = "missions";
        sidebar.setActive("missions");
        MissionController mc = new MissionController(ctx);
        mc.selectAndInspect(m);
        setCenterSmooth(mc.getView());
    }

    private void openExploreCategory(String category) {
        if (dashboardController != null) {
            dashboardController.dispose();
            dashboardController = null;
        }
        currentRoute = "explore";
        sidebar.setActive("explore");
        PlanetController pc = new PlanetController(ctx);
        pc.filterByType(category);
        setCenterSmooth(pc.getView());
    }

    private void handleGlobalSearch(String keyword) {
        if (keyword == null || keyword.isBlank()) return;
        if (dashboardController != null) {
            dashboardController.dispose();
            dashboardController = null;
        }
        currentRoute = "missions";
        sidebar.setActive("missions");
        MissionController mc = new MissionController(ctx);
        mc.applySearch(keyword);
        setCenterSmooth(mc.getView());
    }

    private void refreshAlertCount() {
        AsyncRunner.run(() -> services.logDAO().countBySeverity(Severity.CRITICAL),
                count -> {
                    topNav.setCriticalAlertCount(count);
                    sidebar.setCriticalAlertCount(count);
                }, err -> {});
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
