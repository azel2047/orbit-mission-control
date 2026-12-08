package com.orbit.ui.component;

import com.orbit.model.Spacecraft;
import com.orbit.util.FormatUtil;
import com.orbit.util.ImageCatalog;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

/** Editorial spacecraft catalog panel. */
public class SpacecraftPanel extends VBox {

    public SpacecraftPanel(Spacecraft sc, Consumer<Spacecraft> onSelect) {
        getStyleClass().add("catalog-card");
        setPrefWidth(300);

        ImageView img = ImageCatalog.coverView(ImageCatalog.forSpacecraft(sc.getSpacecraftName()), 300, 155);

        VBox body = new VBox(6);
        body.setPadding(new Insets(14));

        HBox top = new HBox(8);
        Label model = new Label(sc.getModel() != null ? sc.getModel().toUpperCase() : "VEHICLE");
        model.getStyleClass().add("kicker");
        HBox.setHgrow(model, Priority.ALWAYS);
        top.getChildren().addAll(model, MissionStatusIndicator.of(sc.getOperationalStatus()));

        Label name = new Label(sc.getSpacecraftName());
        name.getStyleClass().add("editorial-h2");

        Label specs = new Label("CREW " + sc.getCapacity() + "  ·  LAUNCHES " + sc.getLaunchCount()
                + "  ·  FUEL " + FormatUtil.number(sc.getFuelCapacity(), "kg"));
        specs.getStyleClass().add("mono-sm");

        body.getChildren().addAll(top, name, specs);
        getChildren().addAll(img, body);
        if (onSelect != null) setOnMouseClicked(e -> onSelect.accept(sc));
    }
}
