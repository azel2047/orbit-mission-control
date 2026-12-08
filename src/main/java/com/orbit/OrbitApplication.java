package com.orbit;

import com.orbit.config.AppConfig;
import com.orbit.config.DatabaseConfig;
import com.orbit.controller.LoginController;
import com.orbit.controller.MainShell;
import com.orbit.db.Database;
import com.orbit.db.MigrationRunner;
import com.orbit.model.User;
import com.orbit.service.ServiceRegistry;
import com.orbit.util.AlertUtil;
import com.orbit.util.AsyncRunner;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/** JavaFX Application entry point for ORBIT Space Mission Control System. */
public class OrbitApplication extends Application {

    private static final Logger log = LoggerFactory.getLogger(OrbitApplication.class);

    private Stage primaryStage;
    private ServiceRegistry services;
    private MainShell activeShell;

    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        loadBundledFonts();
        initBackend();

        stage.setTitle("ORBIT — Orbital Research & Beyond Interstellar Tracking");
        stage.setMinWidth(1040);
        stage.setMinHeight(700);
        showLogin();
        stage.show();
    }

    private void initBackend() {
        try {
            AppConfig cfg = AppConfig.get();
            DatabaseConfig dbCfg = DatabaseConfig.fromAppConfig(cfg);
            Database db = new Database(dbCfg);
            if (cfg.autoMigrate()) {
                try {
                    new MigrationRunner(db).migrate();
                } catch (Exception e) {
                    log.warn("Startup migration skipped or failed (will surface on login): {}", e.getMessage());
                }
            }
            this.services = new ServiceRegistry(db);
        } catch (Exception e) {
            log.error("Database configuration error: {}", e.getMessage());
            this.services = null;
        }
    }

    private void showLogin() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/login.fxml"));
            Parent root = loader.load();
            LoginController ctrl = loader.getController();
            ctrl.init(services, this::onAuthenticated);

            Scene scene = new Scene(root, 1280, 800);
            attachStylesheet(scene);
            primaryStage.setScene(scene);
        } catch (IOException e) {
            log.error("Failed to load login screen", e);
            AlertUtil.error(primaryStage, "Startup Error", "Failed to load login screen: " + e.getMessage());
        }
    }

    private void onAuthenticated(User user) {
        if (activeShell != null) activeShell.dispose();
        activeShell = new MainShell(primaryStage, services, user, this::showLogin);
        double w = Math.max(1280, primaryStage.getWidth());
        double h = Math.max(800, primaryStage.getHeight());
        Scene scene = new Scene(activeShell.getView(), w, h);
        attachStylesheet(scene);
        primaryStage.setScene(scene);
    }

    private void attachStylesheet(Scene scene) {
        var css = getClass().getResource("/css/orbit.css");
        if (css != null) scene.getStylesheets().add(css.toExternalForm());
    }

    private void loadBundledFonts() {
        List<String> fonts = List.of(
                "/fonts/Inter-Thin.otf",
                "/fonts/Inter-Light.otf",
                "/fonts/Inter-Regular.otf",
                "/fonts/Inter-Medium.otf",
                "/fonts/Inter-SemiBold.otf",
                "/fonts/JetBrainsMono-Regular.ttf",
                "/fonts/JetBrainsMono-Medium.ttf");
        for (String path : fonts) {
            try (InputStream in = getClass().getResourceAsStream(path)) {
                if (in != null) Font.loadFont(in, 13);
            } catch (Exception e) {
                log.debug("Could not load font {}", path, e);
            }
        }
    }

    @Override
    public void stop() {
        if (activeShell != null) activeShell.dispose();
        AsyncRunner.shutdown();
    }
}
