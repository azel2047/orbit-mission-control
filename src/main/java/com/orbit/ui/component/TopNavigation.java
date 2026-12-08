package com.orbit.ui.component;

import com.orbit.model.User;
import com.orbit.util.DateUtil;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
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
import javafx.util.Duration;

import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

/**
 * Compact Mission Control top status bar matching the reference:
 * Mission Control · ONLINE | Live UTC Clock | Global View | Search · Bell · User Profile.
 */
public class TopNavigation extends HBox {

    private static final DateTimeFormatter UTC_24 = DateTimeFormatter.ofPattern("'UTC' yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter UTC_12 = DateTimeFormatter.ofPattern("'UTC' yyyy-MM-dd hh:mm:ss a");

    private final Label clockLbl = new Label();
    private final Button alertBtn = new Button("🔔 0");
    private final Timeline clockTimer;

    public TopNavigation(User user,
                         Consumer<String> onNavigate,
                         Consumer<String> onGlobalSearch,
                         Runnable onShowAlerts,
                         Runnable onToggleClock,
                         Runnable onChangePassword,
                         Runnable onSignOut) {
        getStyleClass().add("top-nav");
        setAlignment(Pos.CENTER_LEFT);
        setSpacing(18);

        // Left: Mission Control · ONLINE
        HBox titleGroup = new HBox(8);
        titleGroup.setAlignment(Pos.CENTER_LEFT);
        Label mcIcon = new Label("✦");
        mcIcon.setStyle("-fx-text-fill: #2AD694; -fx-font-size: 13px;");
        Label mcTitle = new Label("Mission Control");
        mcTitle.setStyle("-fx-font-size: 14px; -fx-font-weight: 600; -fx-text-fill: #EAF2FB;");
        Label onlineDot = new Label("● ONLINE");
        onlineDot.setStyle("-fx-font-family: 'JetBrains Mono'; -fx-font-size: 10px; -fx-font-weight: 600; -fx-text-fill: #2AD694;");
        titleGroup.getChildren().addAll(mcIcon, mcTitle, onlineDot);

        // Live UTC clock
        clockLbl.getStyleClass().add("mono-sm");
        clockLbl.setStyle("-fx-text-fill: #A9C2DF; -fx-font-size: 11.5px;");
        updateClock();
        clockTimer = new Timeline(new KeyFrame(Duration.seconds(1), e -> updateClock()));
        clockTimer.setCycleCount(Timeline.INDEFINITE);
        clockTimer.play();

        Button globalBtn = new Button("◌ Global View");
        globalBtn.getStyleClass().add("btn-ghost");
        globalBtn.setStyle("-fx-font-size: 12px;");
        globalBtn.setOnAction(e -> onNavigate.accept("live"));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        // Right: Search, Bell, User Profile Pill
        SearchField searchField = new SearchField("Search missions, crew, bodies…", onGlobalSearch);
        searchField.setPrefWidth(210);

        alertBtn.getStyleClass().add("btn-ghost");
        alertBtn.setStyle("-fx-font-family: 'JetBrains Mono'; -fx-font-size: 11.5px;");
        alertBtn.setOnAction(e -> onShowAlerts.run());

        // User avatar + name/role
        StackPane avatar = new StackPane();
        avatar.setPrefSize(30, 30);
        avatar.setMinSize(30, 30);
        avatar.setStyle("-fx-background-color: #16335A; -fx-border-color: #2BC8FF; -fx-border-width: 1; -fx-background-radius: 15; -fx-border-radius: 15;");
        Label init = new Label(user.initials());
        init.setStyle("-fx-font-family: 'JetBrains Mono'; -fx-font-size: 10.5px; -fx-font-weight: 600; -fx-text-fill: #EAF2FB;");
        avatar.getChildren().add(init);

        VBox userInfo = new VBox(0);
        Label fullName = new Label(user.getFullName());
        fullName.setStyle("-fx-font-size: 12px; -fx-font-weight: 500; -fx-text-fill: #EAF2FB;");
        Label roleLbl = new Label(user.getRole().label());
        roleLbl.setStyle("-fx-font-size: 10px; -fx-text-fill: #7F9BBF;");
        userInfo.getChildren().addAll(fullName, roleLbl);

        HBox profileBtn = new HBox(9, avatar, userInfo);
        profileBtn.setAlignment(Pos.CENTER_LEFT);
        profileBtn.setStyle("-fx-cursor: hand; -fx-padding: 3 6 3 6;");

        ContextMenu menu = new ContextMenu();
        MenuItem clockToggle = new MenuItem();
        Runnable refreshClockText = () -> clockToggle.setText("Clock: " + (DateUtil.is24Hour() ? "24-hour" : "12-hour") + " (switch)");
        refreshClockText.run();
        clockToggle.setOnAction(e -> {
            DateUtil.set24Hour(!DateUtil.is24Hour());
            refreshClockText.run();
            updateClock();
            onToggleClock.run();
        });
        MenuItem changePw = new MenuItem("Change Password…");
        changePw.setOnAction(e -> onChangePassword.run());
        MenuItem signOut = new MenuItem("Sign Out");
        signOut.setOnAction(e -> onSignOut.run());
        menu.getItems().addAll(clockToggle, changePw, new SeparatorMenuItem(), signOut);
        profileBtn.setOnMouseClicked(e -> menu.show(profileBtn, javafx.geometry.Side.BOTTOM, 0, 4));

        getChildren().addAll(titleGroup, clockLbl, globalBtn, spacer, searchField, alertBtn, profileBtn);
    }

    private void updateClock() {
        ZonedDateTime utc = ZonedDateTime.now(ZoneOffset.UTC);
        clockLbl.setText((DateUtil.is24Hour() ? UTC_24 : UTC_12).format(utc));
    }

    public void stop() {
        clockTimer.stop();
    }

    public void setActive(String key) {
        // Active state is displayed in SidebarNavigation.
    }

    public void setCriticalAlertCount(int count) {
        alertBtn.setText("⚑ " + count);
        alertBtn.setStyle("-fx-font-family: 'JetBrains Mono'; -fx-font-size: 11.5px; -fx-text-fill: "
                + (count > 0 ? "#F05D6C" : "#7F9BBF") + ";");
    }
}
