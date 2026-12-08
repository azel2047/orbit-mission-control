package com.orbit.ui.component;

import com.orbit.model.Mission;
import com.orbit.util.ImageCatalog;
import javafx.animation.FadeTransition;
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
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Refined cinematic MissionHero with balanced aspect framing (no excessive planetary zoom),
 * smooth crossfade transitions between slides, and subtle readability-only bottom vignette.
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
        setMinSize(0, 340);
        setPrefSize(620, 415);
        setMaxHeight(450);
        setStyle("-fx-background-color: #090909;");

        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(widthProperty());
        clip.heightProperty().bind(heightProperty());
        setClip(clip);

        background.setManaged(false);
        background.setSmooth(true);
        background.setPreserveRatio(true);
        widthProperty().addListener((o, a, b) -> layoutImage());
        heightProperty().addListener((o, a, b) -> layoutImage());

        // Subtle dark vignette only at the bottom for editorial text contrast
        Region vignette = new Region();
        vignette.setStyle("""
                -fx-background-color: linear-gradient(to bottom,
                    rgba(9,9,9,0.12) 0%,
                    rgba(9,9,9,0.00) 42%,
                    rgba(9,9,9,0.72) 78%,
                    rgba(9,9,9,0.96) 100%);
                """);

        VBox overlay = new VBox(8);
        overlay.setAlignment(Pos.BOTTOM_LEFT);
        overlay.setPadding(new Insets(24, 32, 24, 32));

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
        descLabel.setMaxWidth(520);
        descLabel.setStyle("-fx-font-size: 13px;");

        HBox actions = new HBox(10);
        actions.setAlignment(Pos.CENTER_LEFT);
        actions.setPadding(new Insets(8, 0, 0, 0));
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
        if (slides.isEmpty()) showEmpty(); else renderCurrent(false);
    }

    private void step(int delta) {
        if (slides.isEmpty()) return;
        index = (index + delta + slides.size()) % slides.size();
        renderCurrent(true);
    }

    private void renderCurrent(boolean animate) {
        Mission m = slides.get(index);
        currentImage = selectBalancedHeroImage(m);
        layoutImage();
        if (animate) {
            FadeTransition ft = new FadeTransition(Duration.millis(280), background);
            ft.setFromValue(0.35);
            ft.setToValue(1.0);
            ft.play();
        }
        statusHost.getChildren().setAll(MissionStatusIndicator.of(m.getMissionStatus()));
        codeLabel.setText(m.getMissionCode());
        destLabel.setText("DESTINATION  " + (m.getPlanetName() != null ? m.getPlanetName().toUpperCase() : "DEEP SPACE"));
        titleLabel.setText(m.getMissionName());
        descLabel.setText(m.getObjectives() != null ? m.getObjectives() : "Orbital mission managed by ORBIT control.");
        viewBtn.setDisable(false);
        rebuildDots();
    }

    /** Chooses wide-aspect astronomical photography so planets sit naturally in frame without zooming. */
    private Image selectBalancedHeroImage(Mission m) {
        String p = m.getPlanetName() == null ? "" : m.getPlanetName().toLowerCase();
        if (p.contains("saturn") || p.contains("titan")) return ImageCatalog.load("saturn_backlit.jpg");
        if (p.contains("moon")) return ImageCatalog.load("orion.jpg");
        if (p.contains("earth")) return ImageCatalog.load("earth_orbit.jpg");
        if (p.contains("jupiter") || p.contains("europa")) return ImageCatalog.load("juno_spacecraft.jpg");
        if (p.contains("mars")) return ImageCatalog.load("mars.jpg");
        if (p.contains("sun")) return ImageCatalog.load("sun.jpg");
        return ImageCatalog.forPlanet(m.getPlanetName());
    }

    private void showEmpty() {
        currentImage = ImageCatalog.load("saturn_backlit.jpg");
        layoutImage();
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
            dot.setOnMouseClicked(e -> { index = target; renderCurrent(true); });
            dotsBox.getChildren().add(dot);
        }
    }

    /**
     * Positions the image cleanly: square planet globes are contained comfortably in the center-right
     * without excessive zoom, while wide astronomical scenes cover the full frame smoothly.
     */
    private void layoutImage() {
        if (currentImage == null || getWidth() <= 0 || getHeight() <= 0) return;
        double w = getWidth();
        double h = getHeight();
        double imgRatio = currentImage.getWidth() / currentImage.getHeight();
        background.setImage(currentImage);
        background.setViewport(null);

        if (imgRatio < 1.18) {
            // Square planetary globe (Mars, Sun, Moon, etc.): contain gracefully without zooming in!
            background.setPreserveRatio(true);
            double fitH = h * 0.88;
            background.setFitHeight(fitH);
            background.setFitWidth(0);
            double renderedW = fitH * imgRatio;
            background.relocate(Math.max(0, (w - renderedW) * 0.62), (h - fitH) * 0.25);
        } else {
            // Wide cinematic scene: cover full viewport cleanly
            background.setPreserveRatio(false);
            background.setFitWidth(w);
            background.setFitHeight(h);
            background.relocate(0, 0);
            ImageCatalog.applyCover(background, currentImage, w, h);
        }
    }
}
