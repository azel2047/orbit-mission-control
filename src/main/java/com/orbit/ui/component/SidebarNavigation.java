package com.orbit.ui.component;

import com.orbit.model.Role;
import com.orbit.model.User;
import javafx.animation.FadeTransition;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Deep-navy vertical mission control navigation rail matching the reference:
 * ORBIT emblem top, glowing cyan active selection, live red Alerts counter pill,
 * and bottom Network Connected + Ground Station status block.
 */
public class SidebarNavigation extends VBox {

    private final Map<String, Button> items = new LinkedHashMap<>();
    private final Label alertBadge = new Label("0");
    private final Label networkStatusLbl = new Label("Connected · PostgreSQL");

    public SidebarNavigation(User user, Consumer<String> onNavigate) {
        getStyleClass().add("sidebar");
        setPrefWidth(212);
        setMinWidth(196);
        setMaxWidth(220);
        setSpacing(4);

        // Brand header
        HBox brand = new HBox(10);
        brand.setAlignment(Pos.CENTER_LEFT);
        brand.setPadding(new Insets(2, 6, 16, 6));
        brand.setStyle("-fx-cursor: hand;");
        Label emblem = new Label("◎");
        emblem.setStyle("-fx-font-size: 24px; -fx-text-fill: #2BC8FF;");
        VBox brandText = new VBox(0);
        Label title = new Label("ORBIT");
        title.getStyleClass().add("sidebar-brand-title");
        Label sub = new Label("MISSION OPERATIONS");
        sub.getStyleClass().add("sidebar-brand-sub");
        brandText.getChildren().addAll(title, sub);
        brand.getChildren().addAll(emblem, brandText);
        brand.setOnMouseClicked(e -> onNavigate.accept("dashboard"));

        getChildren().add(brand);

        addItem("dashboard", "Dashboard", onNavigate, false);
        addItem("missions", "Missions", onNavigate, false);
        addItem("fleet", "Spacecraft", onNavigate, false);
        addItem("astronauts", "Astronauts", onNavigate, false);
        addItem("crew", "Crew Roster", onNavigate, false);
        addItem("explore", "Explore 3D", onNavigate, false);
        addItem("live", "NASA Live Data", onNavigate, false);
        addItem("logs", "Alerts & Logs", onNavigate, true);
        addItem("reports", "Reports", onNavigate, false);
        if (user.getRole() == Role.ADMIN) {
            addItem("users", "Users", onNavigate, false);
        }

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        // Bottom Network & Ground Station status
        VBox footer = new VBox(8);
        footer.setPadding(new Insets(14, 8, 4, 8));
        footer.setStyle("-fx-border-color: #162030 transparent transparent transparent; -fx-border-width: 1 0 0 0;");

        HBox netRow = new HBox(8);
        netRow.setAlignment(Pos.CENTER_LEFT);
        Label netDot = new Label("●");
        netDot.setStyle("-fx-text-fill: #22C55E; -fx-font-size: 8.5px;");
        FadeTransition pulse = new FadeTransition(Duration.millis(1300), netDot);
        pulse.setFromValue(1.0); pulse.setToValue(0.35);
        pulse.setAutoReverse(true); pulse.setCycleCount(Timeline.INDEFINITE);
        pulse.play();

        VBox netTxt = new VBox(1);
        Label netTitle = new Label("PostgreSQL + NASA");
        netTitle.setStyle("-fx-text-fill: #EEF3F8; -fx-font-size: 11.5px; -fx-font-weight: 500;");
        networkStatusLbl.setStyle("-fx-text-fill: #22C55E; -fx-font-size: 10px;");
        netTxt.getChildren().addAll(netTitle, networkStatusLbl);
        netRow.getChildren().addAll(netDot, netTxt);

        VBox stationBox = new VBox(2);
        Label stTitle = new Label("Deep Space Network");
        stTitle.setStyle("-fx-text-fill: #8B9BB4; -fx-font-size: 11px;");
        Label stSub = new Label("ssd.jpl.nasa.gov · api.nasa.gov");
        stSub.setStyle("-fx-font-family: 'JetBrains Mono'; -fx-font-size: 9px; -fx-text-fill: #52637A;");
        stationBox.getChildren().addAll(stTitle, stSub);

        footer.getChildren().addAll(netRow, stationBox);
        getChildren().addAll(spacer, footer);
        setActive("dashboard");
    }

    private void addItem(String key, String label, Consumer<String> onNavigate, boolean withAlertBadge) {
        HBox content = new HBox(10);
        content.setAlignment(Pos.CENTER_LEFT);
        javafx.scene.layout.StackPane iconWrap = new javafx.scene.layout.StackPane(SvgIcons.icon(key, "#7B93B2"));
        iconWrap.setPrefSize(18, 18);
        iconWrap.setMinSize(18, 18);
        Label txt = new Label(label);
        txt.setStyle("-fx-text-fill: inherit;");
        content.getChildren().addAll(iconWrap, txt);

        if (withAlertBadge) {
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            alertBadge.getStyleClass().add("sidebar-alert-pill");
            alertBadge.setVisible(false);
            alertBadge.setManaged(false);
            content.getChildren().addAll(sp, alertBadge);
        }

        Button btn = new Button();
        btn.setGraphic(content);
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.getStyleClass().add("sidebar-item");
        btn.setOnAction(e -> onNavigate.accept(key));
        items.put(key, btn);
        getChildren().add(btn);
    }

    public void setActive(String route) {
        items.forEach((k, b) -> {
            b.getStyleClass().remove("sidebar-item-active");
            if (k.equals(route)) b.getStyleClass().add("sidebar-item-active");
        });
    }

    public void setCriticalAlertCount(int count) {
        alertBadge.setText(String.valueOf(count));
        boolean show = count > 0;
        alertBadge.setVisible(show);
        alertBadge.setManaged(show);
    }
}
