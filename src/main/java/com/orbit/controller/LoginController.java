package com.orbit.controller;

import com.orbit.model.User;
import com.orbit.service.ServiceRegistry;
import com.orbit.util.AlertUtil;
import com.orbit.util.AsyncRunner;
import com.orbit.util.ImageCatalog;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;

import java.util.function.Consumer;

/** Controller for {@code /fxml/login.fxml}. Authenticates against PostgreSQL via BCrypt. */
public class LoginController {

    @FXML private StackPane visualPane;
    @FXML private ImageView heroImage;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private TextField passwordVisibleField;
    @FXML private CheckBox showPasswordCheck;
    @FXML private Button loginButton;
    @FXML private ProgressIndicator loadingIndicator;
    @FXML private Label errorLabel;
    @FXML private Label dbStatusLabel;

    private ServiceRegistry services;
    private Consumer<User> onAuthenticated;
    private Image bgImage;

    @FXML
    public void initialize() {
        bgImage = ImageCatalog.load("saturn_backlit.jpg");
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(visualPane.widthProperty());
        clip.heightProperty().bind(visualPane.heightProperty());
        visualPane.setClip(clip);

        heroImage.fitWidthProperty().bind(visualPane.widthProperty());
        heroImage.fitHeightProperty().bind(visualPane.heightProperty());
        visualPane.widthProperty().addListener((o, a, b) -> ImageCatalog.applyCover(heroImage, bgImage, visualPane.getWidth(), visualPane.getHeight()));
        visualPane.heightProperty().addListener((o, a, b) -> ImageCatalog.applyCover(heroImage, bgImage, visualPane.getWidth(), visualPane.getHeight()));
        ImageCatalog.applyCover(heroImage, bgImage, 840, 800);

        passwordVisibleField.textProperty().bindBidirectional(passwordField.textProperty());
        showPasswordCheck.selectedProperty().addListener((o, a, show) -> {
            passwordVisibleField.setVisible(show);
            passwordVisibleField.setManaged(show);
            passwordField.setVisible(!show);
            passwordField.setManaged(!show);
        });
    }

    public void init(ServiceRegistry services, Consumer<User> onAuthenticated) {
        this.services = services;
        this.onAuthenticated = onAuthenticated;
        checkDatabase();
    }

    private void checkDatabase() {
        if (services == null) {
            dbStatusLabel.setText("Database not configured. Check .env / ORBIT_DB_* variables.");
            dbStatusLabel.setStyle("-fx-text-fill: #D87979;");
            return;
        }
        AsyncRunner.run(() -> {
            services.database().ping();
            return services.database().getConfig().databaseName();
        }, dbName -> {
            dbStatusLabel.setText("PostgreSQL connected: " + dbName);
            dbStatusLabel.setStyle("-fx-text-fill: #79C991;");
        }, err -> {
            dbStatusLabel.setText("PostgreSQL unavailable: " + AlertUtil.friendlyMessage(err));
            dbStatusLabel.setStyle("-fx-text-fill: #D87979;");
        });
    }

    @FXML
    private void handleLogin() {
        clearError();
        if (services == null) {
            showError("Database connection is not configured. See README.md and .env.example.");
            return;
        }
        String user = usernameField.getText() == null ? "" : usernameField.getText().trim();
        String pass = passwordField.getText() == null ? "" : passwordField.getText();
        if (user.isEmpty() || pass.isEmpty()) {
            showError("Please enter both username and password.");
            return;
        }
        setBusy(true);
        AsyncRunner.run(() -> services.auth().login(user, pass),
                authenticated -> {
                    setBusy(false);
                    if (onAuthenticated != null) onAuthenticated.accept(authenticated);
                },
                err -> {
                    setBusy(false);
                    showError(AlertUtil.friendlyMessage(err));
                });
    }

    private void setBusy(boolean busy) {
        loginButton.setDisable(busy);
        loadingIndicator.setVisible(busy);
        loadingIndicator.setManaged(busy);
    }

    private void showError(String msg) {
        errorLabel.setText(msg);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    private void clearError() {
        errorLabel.setText("");
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
    }
}
