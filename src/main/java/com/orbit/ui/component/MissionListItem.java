package com.orbit.ui.component;

import com.orbit.model.Mission;
import com.orbit.util.DateUtil;
import com.orbit.util.ImageCatalog;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

/** Compact mission list row used in the dashboard right panel and side lists. */
public class MissionListItem extends HBox {

    public MissionListItem(Mission mission, Consumer<Mission> onClick) {
        setSpacing(10);
        setAlignment(Pos.CENTER_LEFT);
        getStyleClass().add("mission-row");

        ImageView thumb = ImageCatalog.coverView(ImageCatalog.forPlanet(mission.getPlanetName()), 32, 32);

        VBox info = new VBox(2);
        info.setMinWidth(0);
        HBox.setHgrow(info, Priority.ALWAYS);
        Label title = new Label(mission.getMissionCode() + " · " + mission.getMissionName());
        title.getStyleClass().add("text-primary");
        title.setStyle("-fx-font-size: 12px;");
        String dest = mission.getPlanetName() != null ? mission.getPlanetName() : "Deep Space";
        String date = mission.getLaunchDate() != null ? DateUtil.formatDate(mission.getLaunchDate()) : "TBD";
        Label sub = new Label(dest + " · " + date);
        sub.getStyleClass().add("mono-sm");
        info.getChildren().addAll(title, sub);

        MissionStatusIndicator badge = MissionStatusIndicator.of(mission.getMissionStatus());
        badge.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);

        getChildren().addAll(thumb, info, badge);
        if (onClick != null) {
            setOnMouseClicked(e -> onClick.accept(mission));
        }
    }
}
