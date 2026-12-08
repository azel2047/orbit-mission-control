package com.orbit.controller;

import com.orbit.model.Mission;
import com.orbit.service.ServiceRegistry;
import com.orbit.ui.component.NotificationToast;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import java.util.function.Consumer;

/** Shared navigation, toast and service handle passed to every screen controller. */
public final class AppContext {

    private final Stage stage;
    private final ServiceRegistry services;
    private final StackPane toastHost;
    private final Consumer<String> navigator;
    private final Consumer<Mission> missionOpener;
    private final Consumer<String> exploreCategoryOpener;
    private final Runnable refreshAlerts;

    public AppContext(Stage stage, ServiceRegistry services, StackPane toastHost,
                      Consumer<String> navigator, Consumer<Mission> missionOpener,
                      Consumer<String> exploreCategoryOpener, Runnable refreshAlerts) {
        this.stage = stage;
        this.services = services;
        this.toastHost = toastHost;
        this.navigator = navigator;
        this.missionOpener = missionOpener;
        this.exploreCategoryOpener = exploreCategoryOpener;
        this.refreshAlerts = refreshAlerts;
    }

    public Stage stage() { return stage; }
    public ServiceRegistry services() { return services; }

    public void navigate(String route) { navigator.accept(route); }
    public void openMission(Mission m) { missionOpener.accept(m); }
    public void openExploreCategory(String category) { exploreCategoryOpener.accept(category); }
    public void refreshAlertBadge() { refreshAlerts.run(); }

    public void toastSuccess(String msg) { NotificationToast.show(toastHost, msg, NotificationToast.Kind.SUCCESS); }
    public void toastInfo(String msg) { NotificationToast.show(toastHost, msg, NotificationToast.Kind.INFO); }
    public void toastError(String msg) { NotificationToast.show(toastHost, msg, NotificationToast.Kind.ERROR); }
}
