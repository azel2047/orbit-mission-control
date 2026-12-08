package com.orbit.ui.component;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.Optional;
import java.util.function.Supplier;

/** Consistent dark-themed modal dialog with inline validation feedback. */
public class ModalDialog<T> extends Dialog<T> {

    private final Label errorLabel = new Label();

    public ModalDialog(Window owner, String title, String subtitle, Node content,
                       String primaryLabel, Supplier<T> onSubmit) {
        if (owner != null) initOwner(owner);
        setTitle(title);
        setHeaderText(null);
        setResizable(true);

        var css = ModalDialog.class.getResource("/css/orbit.css");
        if (css != null) getDialogPane().getStylesheets().add(css.toExternalForm());

        VBox wrapper = new VBox(12);
        wrapper.setPadding(new Insets(18, 22, 12, 22));
        wrapper.setMinWidth(480);

        Label h = new Label(title);
        h.getStyleClass().add("editorial-h2");
        wrapper.getChildren().add(h);
        if (subtitle != null && !subtitle.isBlank()) {
            Label sub = new Label(subtitle);
            sub.getStyleClass().add("text-secondary");
            sub.setWrapText(true);
            wrapper.getChildren().add(sub);
        }

        errorLabel.setWrapText(true);
        errorLabel.setStyle("-fx-text-fill: #D87979; -fx-background-color: #241313; -fx-border-color: #5A2E2E; -fx-padding: 8 10 8 10;");
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);

        wrapper.getChildren().addAll(errorLabel, content);
        getDialogPane().setContent(wrapper);

        ButtonType saveType = new ButtonType(primaryLabel, ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelType = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
        getDialogPane().getButtonTypes().setAll(cancelType, saveType);

        Node saveBtn = getDialogPane().lookupButton(saveType);
        saveBtn.getStyleClass().add("btn-primary");
        Node cancelBtn = getDialogPane().lookupButton(cancelType);
        cancelBtn.getStyleClass().add("btn-outline");

        final Object[] resultHolder = new Object[1];
        saveBtn.addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            clearError();
            try {
                resultHolder[0] = onSubmit.get();
            } catch (RuntimeException ex) {
                showError(ex.getMessage());
                ev.consume();
            }
        });

        setResultConverter(bt -> {
            if (bt == saveType) {
                @SuppressWarnings("unchecked")
                T res = (T) resultHolder[0];
                return res;
            }
            return null;
        });
    }

    public void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    public void clearError() {
        errorLabel.setText("");
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
    }

    public static <T> Optional<T> open(Window owner, String title, String subtitle,
                                       Node content, String primaryLabel, Supplier<T> onSubmit) {
        return new ModalDialog<>(owner, title, subtitle, content, primaryLabel, onSubmit).showAndWait();
    }
}
