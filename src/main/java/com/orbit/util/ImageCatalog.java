package com.orbit.util;

import javafx.geometry.Rectangle2D;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import java.io.InputStream;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads bundled NASA public-domain imagery from {@code /images/} with caching and
 * aspect-preserving center-crop helpers. Never fetches external URLs at runtime.
 */
public final class ImageCatalog {

    private static final Map<String, Image> CACHE = new ConcurrentHashMap<>();
    private static final String FALLBACK = "saturn.jpg";

    private ImageCatalog() {}

    public static Image load(String filename) {
        String key = (filename == null || filename.isBlank()) ? FALLBACK : filename;
        return CACHE.computeIfAbsent(key, k -> {
            InputStream in = ImageCatalog.class.getResourceAsStream("/images/" + k);
            if (in == null) in = ImageCatalog.class.getResourceAsStream("/images/" + FALLBACK);
            return in != null ? new Image(in) : null;
        });
    }

    public static Image forPlanet(String planetName) {
        if (planetName == null) return load("saturn.jpg");
        String n = planetName.toLowerCase(Locale.ROOT);
        if (n.contains("mars")) return load("mars.jpg");
        if (n.contains("mercury")) return load("mercury.jpg");
        if (n.contains("venus")) return load("venus.jpg");
        if (n.contains("earth")) return load("earth_orbit.jpg");
        if (n.contains("jupiter")) return load("jupiter.jpg");
        if (n.contains("saturn")) return load("saturn.jpg");
        if (n.contains("uranus")) return load("uranus.jpg");
        if (n.contains("neptune")) return load("neptune.jpg");
        if (n.contains("europa")) return load("europa.jpg");
        if (n.contains("titan")) return load("titan.jpg");
        if (n.contains("moon") || n.contains("luna")) return load("moon.jpg");
        if (n.contains("bennu")) return load("bennu.jpg");
        if (n.contains("sun")) return load("sun.jpg");
        if (n.contains("proxima") || n.contains("exoplanet")) return load("exoplanet.jpg");
        return load("nebula_carina.jpg");
    }

    public static Image forMissionHero(String planetName, String missionCode) {
        if (planetName != null) {
            String n = planetName.toLowerCase(Locale.ROOT);
            if (n.contains("mars")) return load("mars.jpg");
            if (n.contains("saturn") || n.contains("titan")) return load("cassini_saturn.jpg");
            if (n.contains("moon")) return load("orion.jpg");
            if (n.contains("jupiter") || n.contains("europa")) return load("juno_spacecraft.jpg");
            if (n.contains("sun")) return load("sun.jpg");
            if (n.contains("earth")) return load("earth_orbit.jpg");
            return forPlanet(planetName);
        }
        return load("cassini_saturn.jpg");
    }

    public static Image forSpacecraft(String name) {
        if (name == null) return load("orion.jpg");
        String n = name.toLowerCase(Locale.ROOT);
        if (n.contains("kepler")) return load("cassini_saturn.jpg");
        if (n.contains("artemis")) return load("orion.jpg");
        if (n.contains("odyssey")) return load("juno_spacecraft.jpg");
        if (n.contains("horizon")) return load("voyager.jpg");
        if (n.contains("tempest")) return load("iss.jpg");
        if (n.contains("nova")) return load("earth_orbit.jpg");
        return load("voyager.jpg");
    }

    /** Creates an ImageView cropped cleanly to cover the requested viewport without distortion. */
    public static ImageView coverView(Image image, double width, double height) {
        ImageView iv = new ImageView();
        iv.setSmooth(true);
        iv.setPreserveRatio(false);
        iv.setFitWidth(width);
        iv.setFitHeight(height);
        applyCover(iv, image, width, height);
        return iv;
    }

    public static void applyCover(ImageView iv, Image image, double targetW, double targetH) {
        iv.setImage(image);
        if (image == null || image.getWidth() <= 0 || image.getHeight() <= 0 || targetW <= 0 || targetH <= 0) {
            return;
        }
        double imgRatio = image.getWidth() / image.getHeight();
        double targetRatio = targetW / targetH;
        double vw, vh, vx, vy;
        if (imgRatio > targetRatio) {
            vh = image.getHeight();
            vw = vh * targetRatio;
            vx = (image.getWidth() - vw) / 2.0;
            vy = 0;
        } else {
            vw = image.getWidth();
            vh = vw / targetRatio;
            vx = 0;
            vy = (image.getHeight() - vh) / 2.0;
        }
        iv.setViewport(new Rectangle2D(vx, vy, vw, vh));
    }
}
