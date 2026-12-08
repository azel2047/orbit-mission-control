package com.orbit.ui.component;

import javafx.animation.PauseTransition;
import javafx.scene.control.TextField;
import javafx.util.Duration;

import java.util.function.Consumer;

/** Debounced search input styled for ORBIT. */
public class SearchField extends TextField {

    private final PauseTransition debounce = new PauseTransition(Duration.millis(220));

    public SearchField(String prompt, Consumer<String> onSearch) {
        setPromptText(prompt);
        getStyleClass().add("search-field");
        if (onSearch != null) {
            textProperty().addListener((obs, oldV, newV) -> {
                debounce.setOnFinished(e -> onSearch.accept(newV == null ? "" : newV.trim()));
                debounce.playFromStart();
            });
            setOnAction(e -> {
                debounce.stop();
                onSearch.accept(getText() == null ? "" : getText().trim());
            });
        }
    }
}
