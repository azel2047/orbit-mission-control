package com.orbit.ui.component;

import com.orbit.model.Mission;
import com.orbit.util.ImageCatalog;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Central cinematic hero displaying high-resolution space imagery with subtle editorial overlay
 * and slide controls across featured missions.
 */
public class MissionHero extends StackPane {

    private final ImageView background = new ImageView();
    private final Label codeLabel = new Label();
    private final Label destLabel = new Label();
    private final Label titleLabel = new Label();
    private final Label descLabel = new Label();
    private final HBox statusHost = new HBox();
    private final HBox dotsBox = new HBox(6);
    private final Button viewBtn = new Button("VIEW MISSION");

    private List<Mission> slides = new ArrayList<>();
    private int index = 0;
    private Image currentImage;
    private Consumer<Mission> onOpenMission;

    public MissionHero() {
        setMinSize(0, 380);
        setPrefSize(620, 470);
        setStyle("-fx-background-color: #090909;");

        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(widthProperty());
        clip.heightProperty().bind(heightProperty());
        setClip(clip);

        background.setManaged(false);
        background.setSmooth(true);
        background.setPreserveRatio(false);
        background.fitWidthProperty().bind(widthProperty());
        background.fitHeightProperty().bind(heightProperty());
        widthProperty().addListener((o, a, b) -> updateCrop());
        heightProperty().addListener((o, a, b) -> updateCrop());

        // Subtle dark editorial vignette (no bright gradients)
        Region vignette = new Region();
        vignette.setStyle("""
                -fx-background-color: linear-gradient(to bottom,
                    rgba(9,9,9,0.28) 0%,
                    rgba(9,9,9,0.08) 38%,
                    rgba(9,9,9,0.68) 76%,
                    rgba(9,9,9,0.94) 100%);
                """);

        VBox overlay = new VBox(10);
        overlay.setAlignment(Pos.BOTTOM_LEFT);
        overlay.setPadding(new Insets(28, 32, 26, 32));

        HBox topMeta = new HBox(10);
        topMeta.setAlignment(Pos.CENTER_LEFT);
        codeLabel.getStyleClass().add("mono-gold");
        codeLabel.setStyle("-fx-font-size: 11px;");
        destLabel.getStyleClass().add("mono-sm");
        topMeta.getChildren().addAll(statusHost, codeLabel, destLabel);

        titleLabel.getStyleClass().add("editorial-hero");
        titleLabel.setWrapText(true);

        descLabel.getStyleClass().add("text-secondary");
        descLabel.setWrapText(true);
        descLabel.setMaxWidth(560);
        descLabel.setStyle("-fx-font-size: 13px;");

        HBox actions = new HBox(12);
        actions.setAlignment(Pos.CENTER_LEFT);
        actions.setPadding(new Insets(6, 0, 0, 0));
        viewBtn.getStyleClass().add("btn-primary");
        viewBtn.setOnAction(e -> {
            if (onOpenMission != null && !slides.isEmpty()) onOpenMission.accept(slides.get(index));
        });

        Button prevBtn = new Button("‹");
        prevBtn.getStyleClass().add("btn-outline");
        prevBtn.setOnAction(e -> step(-1));
        Button nextBtn = new Button("›");
        nextBtn.getStyleClass().add("btn-outline");
        nextBtn.setOnAction(e -> step(1));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        dotsBox.setAlignment(Pos.CENTER);

        actions.getChildren().addAll(viewBtn, spacer, dotsBox, prevBtn, nextBtn);
        overlay.getChildren().addAll(topMeta, titleLabel, descLabel, actions);

        getChildren().addAll(background, vignette, overlay);
        showEmpty();
    }

    public void setOnOpenMission(Consumer<Mission> onOpenMission) {
        this.onOpenMission = onOpenMission;
    }

    public void setMissions(List<Mission> missions) {
        this.slides = missions == null ? List.of() : List.copyOf(missions);
        this.index = 0;
        if (slides.isEmpty()) showEmpty(); else renderCurrent();
    }

    private void step(int delta) {
        if (slides.isEmpty()) return;
        index = (index + delta + slides.size()) % slides.size();
        renderCurrent();
    }

    private void renderCurrent() {
        Mission m = slides.get(index);
        currentImage = ImageCatalog.forMissionHero(m.getPlanetName(), m.getMissionCode());
        updateCrop();
        statusHost.getChildren().setAll(MissionStatusIndicator.of(m.getMissionStatus()));
        codeLabel.setText(m.getMissionCode());
        destLabel.setText("DESTINATION  " + (m.getPlanetName() != null ? m.getPlanetName().toUpperCase() : "DEEP SPACE"));
        titleLabel.setText(m.getMissionName());
        descLabel.setText(m.getObjectives() != null ? m.getObjectives() : "Orbital mission managed by ORBIT control.");
        viewBtn.setDisable(false);
        rebuildDots();
    }

    private void showEmpty() {
        currentImage = ImageCatalog.load("cassini_saturn.jpg");
        updateCrop();
        statusHost.getChildren().clear();
        codeLabel.setText("ORBIT");
        destLabel.setText("DEEP SPACE OPERATIONS");
        titleLabel.setText("No Active Missions");
        descLabel.setText("Create a mission in Mission Control to begin tracking.");
        viewBtn.setDisable(true);
        dotsBox.getChildren().clear();
    }

    private void rebuildDots() {
        dotsBox.getChildren().clear();
        int count = Math.min(slides.size(), 6);
        for (int i = 0; i < count; i++) {
            final int target = i;
            Region dot = new Region();
            dot.setMinSize(i == index ? 20 : 6, 3);
            dot.setPrefSize(i == index ? 20 : 6, 3);
            dot.setMaxSize(i == index ? 20 : 6, 3);
            dot.setStyle("-fx-background-color: " + (i == index ? "#C6A675" : "#444444") + "; -fx-cursor: hand;");
            dot.setOnMouseClicked(e -> { index = target; renderCurrent(); });
            dotsBox.getChildren().add(dot);
        }
    }

    private void updateCrop() {
        ImageCatalog.applyCover(background, currentImage, getWidth(), getHeight());
    }
}
