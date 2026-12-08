package com.orbit.ui.component;

import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

/** Styled TableView wrapper with consistent resize policy and empty state. */
public class DataTable<T> extends TableView<T> {

    public DataTable(String emptyText) {
        setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        Label placeholder = new Label(emptyText);
        placeholder.getStyleClass().add("text-muted");
        setPlaceholder(placeholder);
    }

    public void addColumns(TableColumn<T, ?>... cols) {
        getColumns().addAll(cols);
    }
}
