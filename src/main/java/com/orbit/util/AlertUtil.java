package com.orbit.util;

import com.orbit.exception.AuthorizationException;
import com.orbit.exception.BusinessRuleException;
import com.orbit.exception.DataAccessException;
import com.orbit.exception.ValidationException;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.stage.Window;

import java.util.Optional;

/** Styled confirmation and error dialogs. */
public final class AlertUtil {

    private static final String CSS = AlertUtil.class.getResource("/css/orbit.css") != null
            ? AlertUtil.class.getResource("/css/orbit.css").toExternalForm() : null;

    private AlertUtil() {}

    public static boolean confirm(Window owner, String title, String message, String confirmLabel) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        if (owner != null) alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        ButtonType ok = new ButtonType(confirmLabel, ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
        alert.getButtonTypes().setAll(cancel, ok);
        style(alert);
        Optional<ButtonType> res = alert.showAndWait();
        return res.isPresent() && res.get() == ok;
    }

    public static void error(Window owner, String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        if (owner != null) alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        style(alert);
        alert.showAndWait();
    }

    public static void info(Window owner, String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        if (owner != null) alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        style(alert);
        alert.showAndWait();
    }

    /** Translates service/DAO exceptions into a concise user-facing message. */
    public static String friendlyMessage(Throwable t) {
        if (t == null) return "An unexpected error occurred.";
        if (t instanceof ValidationException || t instanceof BusinessRuleException || t instanceof AuthorizationException) {
            return t.getMessage();
        }
        if (t instanceof DataAccessException dae) {
            return dae.userMessage();
        }
        return t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
    }

    private static void style(Alert alert) {
        if (CSS != null) alert.getDialogPane().getStylesheets().add(CSS);
    }
}
