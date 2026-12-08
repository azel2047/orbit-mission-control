package com.orbit.ui.component;

import com.orbit.model.User;
import com.orbit.util.DateUtil;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Horizontal top navigation bar matching the editorial ORBIT header:
 * Brand left | Missions · Fleet · Explore · Live · Reports center | Search · Alerts · User right.
 */
public class TopNavigation extends HBox {

    private final Map<String, Button> navButtons = new LinkedHashMap<>();
    private final SearchField searchField;
    private final Button alertBtn = new Button("● 0");
    private final Button avatarBtn = new Button();

    public TopNavigation(User user,
                         Consumer<String> onNavigate,
                         Consumer<String> onGlobalSearch,
                         Runnable onShowAlerts,
                         Runnable onToggleClock,
                         Runnable onChangePassword,
                         Runnable onSignOut) {
        getStyleClass().add("top-nav");
        setAlignment(Pos.CENTER_LEFT);
        setSpacing(16);

        // Left: ORBIT brand
        VBox brand = new VBox(0);
        brand.setAlignment(Pos.CENTER_LEFT);
        brand.setStyle("-fx-cursor: hand;");
        Label logo = new Label("◉  ORBIT");
        logo.getStyleClass().add("brand-title");
        Label sub = new Label("MISSION CONTROL");
        sub.getStyleClass().add("brand-sub");
        brand.getChildren().addAll(logo, sub);
        brand.setOnMouseClicked(e -> onNavigate.accept("dashboard"));

        // Center: primary navigation
        HBox nav = new HBox(4);
        nav.setAlignment(Pos.CENTER);
        addNav(nav, "dashboard", "Overview", onNavigate);
        addNav(nav, "missions", "Missions", onNavigate);
        addNav(nav, "fleet", "Fleet", onNavigate);
        addNav(nav, "explore", "Explore", onNavigate);
        addNav(nav, "live", "Live", onNavigate);
        addNav(nav, "reports", "Reports", onNavigate);

        Region leftSpacer = new Region();
        Region rightSpacer = new Region();
        HBox.setHgrow(leftSpacer, Priority.ALWAYS);
        HBox.setHgrow(rightSpacer, Priority.ALWAYS);

        // Right: global search, alerts, user avatar menu
        searchField = new SearchField("Search missions, crew, destinations…", onGlobalSearch);
        searchField.setPrefWidth(220);

        alertBtn.getStyleClass().add("btn-ghost");
        alertBtn.setStyle("-fx-font-family: 'JetBrains Mono'; -fx-font-size: 11px;");
        alertBtn.setOnAction(e -> onShowAlerts.run());

        avatarBtn.setText(user.initials() + "  " + user.getUsername());
        avatarBtn.getStyleClass().add("btn-outline");
        avatarBtn.setStyle("-fx-font-size: 11.5px; -fx-padding: 5 11 5 11;");

        ContextMenu menu = new ContextMenu();
        MenuItem roleInfo = new MenuItem(user.getFullName() + " — " + user.getRole().label());
        roleInfo.setDisable(true);
        MenuItem clockToggle = new MenuItem();
        Runnable refreshClockText = () -> clockToggle.setText("Clock format: " + (DateUtil.is24Hour() ? "24-hour" : "12-hour") + " (switch)");
        refreshClockText.run();
        clockToggle.setOnAction(e -> {
            DateUtil.set24Hour(!DateUtil.is24Hour());
            refreshClockText.run();
            onToggleClock.run();
        });
        MenuItem changePw = new MenuItem("Change Password…");
        changePw.setOnAction(e -> onChangePassword.run());
        MenuItem signOut = new MenuItem("Sign Out");
        signOut.setOnAction(e -> onSignOut.run());

        menu.getItems().addAll(roleInfo, new SeparatorMenuItem(), clockToggle, changePw, new SeparatorMenuItem(), signOut);
        avatarBtn.setOnAction(e -> menu.show(avatarBtn, javafx.geometry.Side.BOTTOM, 0, 4));

        HBox right = new HBox(10, searchField, alertBtn, avatarBtn);
        right.setAlignment(Pos.CENTER_RIGHT);

        getChildren().addAll(brand, leftSpacer, nav, rightSpacer, right);
        setActive("dashboard");
    }

    private void addNav(HBox parent, String key, String label, Consumer<String> onNavigate) {
        Button b = new Button(label);
        b.getStyleClass().add("nav-item");
        b.setOnAction(e -> onNavigate.accept(key));
        navButtons.put(key, b);
        parent.getChildren().add(b);
    }

    public void setActive(String key) {
        navButtons.forEach((k, b) -> {
            b.getStyleClass().remove("nav-item-active");
            if (k.equals(key)) b.getStyleClass().add("nav-item-active");
        });
    }

    public void setCriticalAlertCount(int count) {
        alertBtn.setText("● " + count);
        alertBtn.setStyle("-fx-font-family: 'JetBrains Mono'; -fx-font-size: 11px; -fx-text-fill: "
                + (count > 0 ? "#D87979" : "#686868") + ";");
    }
}
