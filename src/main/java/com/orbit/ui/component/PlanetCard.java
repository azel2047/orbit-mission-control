package com.orbit.ui.component;

import com.orbit.model.Planet;
import com.orbit.util.FormatUtil;
import com.orbit.util.ImageCatalog;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

/** Editorial destination card for the Planet Exploration catalog. */
public class PlanetCard extends VBox {

    public PlanetCard(Planet planet, Consumer<Planet> onSelect) {
        getStyleClass().add("catalog-card");
        setPrefWidth(260);
        setMaxWidth(280);

        ImageView img = ImageCatalog.coverView(ImageCatalog.forPlanet(planet.getPlanetName()), 260, 148);

        VBox body = new VBox(5);
        body.setPadding(new Insets(12, 14, 14, 14));

        Label type = new Label(planet.getPlanetType() != null ? planet.getPlanetType().toUpperCase() : "DESTINATION");
        type.getStyleClass().add("kicker");

        Label name = new Label(planet.getPlanetName());
        name.getStyleClass().add("editorial-h2");

        HBox specs = new HBox(12);
        Label dist = new Label(FormatUtil.distanceKm(planet.getDistanceFromEarth()));
        dist.getStyleClass().add("mono-sm");
        Label grav = new Label(planet.getGravity() != null ? planet.getGravity() + " m/s²" : "—");
        grav.getStyleClass().add("mono-sm");
        specs.getChildren().addAll(dist, grav);

        body.getChildren().addAll(type, name, specs);
        getChildren().addAll(img, body);
        if (onSelect != null) setOnMouseClicked(e -> onSelect.accept(planet));
    }
}
