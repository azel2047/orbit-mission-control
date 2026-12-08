package com.orbit.ui.component;

import javafx.animation.AnimationTimer;
import javafx.application.ConditionalFeature;
import javafx.application.Platform;
import javafx.scene.AmbientLight;
import javafx.scene.Group;
import javafx.scene.PerspectiveCamera;
import javafx.scene.PointLight;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.Cylinder;
import javafx.scene.shape.Sphere;
import javafx.scene.transform.Rotate;

import java.io.InputStream;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Interactive 3D Planet & Orbiting Spacecraft Viewport.
 * <ul>
 *   <li>On GPU-accelerated desktops (macOS/Windows/Linux with {@code SCENE3D}): uses native hardware
 *       JavaFX 3D ({@link SubScene}, {@link Sphere}, {@link PhongMaterial}, {@link PointLight}, 3D rings & spacecraft).</li>
 *   <li>On software/headless pipelines without {@code SCENE3D}: automatically uses a real-time 3D ray-projected
 *       textured sphere renderer on {@link Canvas} with Lambertian sunlight, atmospheric rim glow, and 3D depth-sorted orbit.</li>
 * </ul>
 * Both modes support 360° mouse-drag rotation and scroll zoom.
 */
public class Planet3DViewport extends StackPane {

    private static final Map<String, Image> TEXTURE_CACHE = new ConcurrentHashMap<>();

    private final boolean hardware3D = Platform.isSupported(ConditionalFeature.SCENE3D);

    // Hardware 3D nodes (only constructed when hardware3D == true)
    private Sphere planetSphere;
    private Group saturnRings;
    private Group orbitGroup;
    private PerspectiveCamera camera;
    private SubScene subScene;
    private Rotate userRotateX, userRotateY, spinRotateY, orbitRotateY;

    // Software 3D ray-shaded Canvas fallback (only constructed when hardware3D == false)
    private Canvas swCanvas;
    private int[] texPixels;
    private int texW, texH;
    private String currentKey = "mars";
    private boolean showOrbit = true;

    // Shared interactive camera/orientation state
    private double yawDeg = 0;
    private double pitchDeg = -14;
    private double spinDeg = 0;
    private double orbitDeg = 0;
    private double zoomScale = 1.0;
    private double cameraDistance = -470;

    private double dragAnchorX, dragAnchorY;
    private double anchorYaw, anchorPitch;
    private boolean dragging = false;
    private AnimationTimer timer;

    public Planet3DViewport() {
        setMinSize(200, 200);
        setStyle("-fx-background-color: transparent; -fx-cursor: open-hand;");

        if (hardware3D) {
            initHardware3D();
        } else {
            initSoftware3D();
        }

        installMouseControls();
        setPlanet("Mars");
        startAnimation();
    }

    // =========================================================================
    // HARDWARE JAVAFX 3D (macOS / Windows / GPU Linux)
    // =========================================================================
    private void initHardware3D() {
        planetSphere = new Sphere(118, 64);
        saturnRings = new Group();
        orbitGroup = new Group();
        userRotateX = new Rotate(pitchDeg, Rotate.X_AXIS);
        userRotateY = new Rotate(yawDeg, Rotate.Y_AXIS);
        spinRotateY = new Rotate(0, Rotate.Y_AXIS);
        orbitRotateY = new Rotate(0, Rotate.Y_AXIS);

        planetSphere.getTransforms().add(spinRotateY);
        buildSaturnRings();
        saturnRings.setVisible(false);

        Group planetPivot = new Group(planetSphere, saturnRings);
        buildOrbitAndSpacecraft();
        orbitGroup.getTransforms().addAll(new Rotate(22, Rotate.Z_AXIS), new Rotate(14, Rotate.X_AXIS));

        Group world = new Group(planetPivot, orbitGroup);
        world.getTransforms().addAll(userRotateX, userRotateY);

        PointLight sunLight = new PointLight(Color.web("#FFF8EE"));
        sunLight.setTranslateX(-520);
        sunLight.setTranslateY(-220);
        sunLight.setTranslateZ(-480);
        AmbientLight ambient = new AmbientLight(Color.rgb(46, 60, 84));

        camera = new PerspectiveCamera(true);
        camera.setNearClip(0.1);
        camera.setFarClip(4000);
        camera.setFieldOfView(35);
        camera.setTranslateZ(cameraDistance);

        subScene = new SubScene(new Group(world, sunLight, ambient), 520, 350, true, SceneAntialiasing.BALANCED);
        subScene.setFill(Color.TRANSPARENT);
        subScene.setCamera(camera);
        subScene.setManaged(false);

        widthProperty().addListener((o, a, w) -> subScene.setWidth(Math.max(1, w.doubleValue())));
        heightProperty().addListener((o, a, h) -> subScene.setHeight(Math.max(1, h.doubleValue())));
        getChildren().add(subScene);
    }

    private void buildSaturnRings() {
        double[] radii = {152, 168, 184, 198};
        Color[] colors = {
                Color.rgb(194, 174, 138, 0.45),
                Color.rgb(218, 200, 165, 0.58),
                Color.rgb(176, 158, 128, 0.36),
                Color.rgb(206, 188, 154, 0.48)
        };
        for (int i = 0; i < radii.length; i++) {
            Cylinder ring = new Cylinder(radii[i], 1.2, 64);
            PhongMaterial mat = new PhongMaterial(colors[i]);
            mat.setSpecularColor(Color.rgb(255, 248, 230, 0.2));
            ring.setMaterial(mat);
            saturnRings.getChildren().add(ring);
        }
        saturnRings.getTransforms().add(new Rotate(18, Rotate.Z_AXIS));
    }

    private void buildOrbitAndSpacecraft() {
        double r = 168;
        PhongMaterial trackMat = new PhongMaterial(Color.rgb(56, 189, 248, 0.55));
        int segments = 72;
        for (int i = 0; i < segments; i++) {
            double ang = (2 * Math.PI * i) / segments;
            Sphere dot = new Sphere(0.95, 6);
            dot.setMaterial(trackMat);
            dot.setTranslateX(Math.cos(ang) * r);
            dot.setTranslateZ(Math.sin(ang) * r);
            orbitGroup.getChildren().add(dot);
        }

        Box bus = new Box(9, 7, 9);
        bus.setMaterial(new PhongMaterial(Color.web("#CBD5E1")));
        PhongMaterial panelMat = new PhongMaterial(Color.web("#1D4ED8"));
        panelMat.setSpecularColor(Color.web("#38BDF8"));
        Box leftWing = new Box(20, 0.8, 7); leftWing.setTranslateX(-15); leftWing.setMaterial(panelMat);
        Box rightWing = new Box(20, 0.8, 7); rightWing.setTranslateX(15); rightWing.setMaterial(panelMat);
        Cylinder dish = new Cylinder(3.5, 1.5, 16); dish.setTranslateY(-4.5);
        dish.setMaterial(new PhongMaterial(Color.web("#E2C07D")));

        Group craft = new Group(bus, leftWing, rightWing, dish);
        craft.setTranslateX(r);
        craft.getTransforms().add(new Rotate(25, Rotate.X_AXIS));
        Group spacecraftPivot = new Group(craft);
        spacecraftPivot.getTransforms().add(orbitRotateY);
        orbitGroup.getChildren().add(spacecraftPivot);
    }

    // =========================================================================
    // SOFTWARE 3D SPHERE RENDERER FALLBACK (when SCENE3D unavailable)
    // =========================================================================
    private void initSoftware3D() {
        swCanvas = new Canvas(520, 350);
        swCanvas.setManaged(false);
        widthProperty().addListener((o, a, w) -> { swCanvas.setWidth(Math.max(1, w.doubleValue())); renderSoftwareFrame(); });
        heightProperty().addListener((o, a, h) -> { swCanvas.setHeight(Math.max(1, h.doubleValue())); renderSoftwareFrame(); });
        getChildren().add(swCanvas);
    }

    private void renderSoftwareFrame() {
        if (swCanvas == null || texPixels == null) return;
        double w = swCanvas.getWidth();
        double h = swCanvas.getHeight();
        if (w < 20 || h < 20) return;

        GraphicsContext gc = swCanvas.getGraphicsContext2D();
        gc.clearRect(0, 0, w, h);

        double cx = w * 0.52;
        double cy = h * 0.50;
        int radius = (int) Math.max(48, Math.min(w * 0.25, h * 0.37) * zoomScale);
        int diam = radius * 2;

        // Back half of 3D orbit (behind planet)
        if (showOrbit) drawSoftwareOrbitHalf(gc, cx, cy, radius, true);

        // Ray-projected textured 3D sphere with Lambertian directional sunlight
        WritableImage sphereImg = new WritableImage(diam, diam);
        int[] out = new int[diam * diam];
        double totalYaw = Math.toRadians(yawDeg + spinDeg);
        double pitchRad = Math.toRadians(pitchDeg);
        double cosP = Math.cos(pitchRad), sinP = Math.sin(pitchRad);
        boolean isSun = "sun".equals(currentKey);

        // Light vector (upper-left-front)
        double lx = -0.58, ly = -0.34, lz = 0.74;

        for (int py = 0; py < diam; py++) {
            double ny = (py - radius + 0.5) / radius;
            double ny2 = ny * ny;
            int rowOff = py * diam;
            for (int px = 0; px < diam; px++) {
                double nx = (px - radius + 0.5) / radius;
                double r2 = nx * nx + ny2;
                if (r2 > 1.0) continue;
                double nz = Math.sqrt(1.0 - r2);

                // Apply pitch rotation around X
                double ry = ny * cosP - nz * sinP;
                double rz = ny * sinP + nz * cosP;

                // Equirectangular UV lookup
                double lon = Math.atan2(nx, rz) + totalYaw;
                double lat = Math.asin(Math.max(-1.0, Math.min(1.0, ry)));
                double u = (lon / (2.0 * Math.PI)) % 1.0;
                if (u < 0) u += 1.0;
                double v = 0.5 + lat / Math.PI;

                int tx = Math.min(texW - 1, Math.max(0, (int) (u * texW)));
                int ty = Math.min(texH - 1, Math.max(0, (int) (v * texH)));
                int argb = texPixels[ty * texW + tx];

                double shade = isSun ? 1.0 : Math.max(0.14, Math.min(1.05, nx * lx + ny * ly + nz * lz));
                // Subtle atmospheric rim highlight
                double rim = Math.pow(1.0 - nz, 3.0) * (isSun ? 0.35 : 0.18);

                int rC = (argb >> 16) & 0xFF;
                int gC = (argb >> 8) & 0xFF;
                int bC = argb & 0xFF;

                int fr = (int) Math.min(255, rC * shade + (isSun ? 60 : 30) * rim);
                int fg = (int) Math.min(255, gC * shade + (isSun ? 40 : 90) * rim);
                int fb = (int) Math.min(255, bC * shade + (isSun ? 10 : 140) * rim);
                out[rowOff + px] = (0xFF << 24) | (fr << 16) | (fg << 8) | fb;
            }
        }
        sphereImg.getPixelWriter().setPixels(0, 0, diam, diam, PixelFormat.getIntArgbInstance(), out, 0, diam);
        gc.drawImage(sphereImg, cx - radius, cy - radius);

        // Front half of 3D orbit (in front of planet)
        if (showOrbit) drawSoftwareOrbitHalf(gc, cx, cy, radius, false);
    }

    private void drawSoftwareOrbitHalf(GraphicsContext gc, double cx, double cy, double r, boolean backHalf) {
        double orbitR = r * 1.44;
        double tiltY = 0.34;
        double tiltRot = Math.toRadians(-18);
        double cosT = Math.cos(tiltRot), sinT = Math.sin(tiltRot);

        gc.setStroke(Color.rgb(56, 189, 248, backHalf ? 0.24 : 0.58));
        gc.setLineWidth(backHalf ? 1.1 : 1.5);
        gc.beginPath();
        boolean first = true;
        for (int i = 0; i <= 90; i++) {
            double a = (2 * Math.PI * i) / 90.0;
            double z = Math.sin(a);
            if ((backHalf && z >= 0) || (!backHalf && z < 0)) { first = true; continue; }
            double ox = Math.cos(a) * orbitR;
            double oy = z * orbitR * tiltY;
            double sx = cx + ox * cosT - oy * sinT;
            double sy = cy + ox * sinT + oy * cosT;
            if (first) { gc.moveTo(sx, sy); first = false; } else gc.lineTo(sx, sy);
        }
        gc.stroke();

        // Orbiting satellite marker
        double sa = Math.toRadians(orbitDeg);
        double sz = Math.sin(sa);
        if ((backHalf && sz < 0) || (!backHalf && sz >= 0)) {
            double ox = Math.cos(sa) * orbitR;
            double oy = sz * orbitR * tiltY;
            double sx = cx + ox * cosT - oy * sinT;
            double sy = cy + ox * sinT + oy * cosT;
            gc.setFill(Color.rgb(56, 189, 248, 0.28));
            gc.fillOval(sx - 8, sy - 8, 16, 16);
            gc.setFill(Color.web("#38BDF8"));
            gc.fillOval(sx - 3.5, sy - 3.5, 7, 7);
        }
    }

    // =========================================================================
    // SHARED INTERACTION & PUBLIC API
    // =========================================================================
    private void installMouseControls() {
        setOnMousePressed(e -> {
            dragging = true;
            setStyle("-fx-background-color: transparent; -fx-cursor: closed-hand;");
            dragAnchorX = e.getSceneX();
            dragAnchorY = e.getSceneY();
            anchorYaw = yawDeg;
            anchorPitch = pitchDeg;
        });
        setOnMouseDragged(e -> {
            double dx = e.getSceneX() - dragAnchorX;
            double dy = e.getSceneY() - dragAnchorY;
            yawDeg = anchorYaw + dx * 0.45;
            pitchDeg = Math.max(-60, Math.min(60, anchorPitch - dy * 0.45));
            if (hardware3D) {
                userRotateY.setAngle(yawDeg);
                userRotateX.setAngle(pitchDeg);
            } else {
                renderSoftwareFrame();
            }
        });
        setOnMouseReleased(e -> {
            dragging = false;
            setStyle("-fx-background-color: transparent; -fx-cursor: open-hand;");
        });
        setOnScroll(e -> zoomBy(e.getDeltaY() > 0 ? 32 : -32));
    }

    public void zoomBy(double delta) {
        if (hardware3D) {
            cameraDistance = Math.max(-760, Math.min(-290, cameraDistance + delta));
            camera.setTranslateZ(cameraDistance);
        } else {
            zoomScale = Math.max(0.68, Math.min(1.38, zoomScale + (delta > 0 ? 0.08 : -0.08)));
            renderSoftwareFrame();
        }
    }

    public void resetView() {
        yawDeg = 0;
        pitchDeg = -14;
        cameraDistance = -470;
        zoomScale = 1.0;
        if (hardware3D) {
            userRotateX.setAngle(pitchDeg);
            userRotateY.setAngle(yawDeg);
            camera.setTranslateZ(cameraDistance);
        } else {
            renderSoftwareFrame();
        }
    }

    public void setPlanet(String planetName) {
        currentKey = resolveTextureKey(planetName);
        Image map = loadTexture(currentKey);
        if (hardware3D) {
            PhongMaterial mat = new PhongMaterial();
            if (map != null) {
                mat.setDiffuseMap(map);
                if ("sun".equals(currentKey)) mat.setSelfIlluminationMap(map);
            } else {
                mat.setDiffuseColor(Color.web("#64748B"));
            }
            mat.setSpecularColor("earth".equals(currentKey) ? Color.rgb(140, 190, 235, 0.45) : Color.rgb(60, 60, 60, 0.15));
            mat.setSpecularPower("earth".equals(currentKey) ? 24 : 8);
            planetSphere.setMaterial(mat);
            saturnRings.setVisible("saturn".equals(currentKey));
        } else if (map != null) {
            texW = (int) map.getWidth();
            texH = (int) map.getHeight();
            texPixels = new int[texW * texH];
            PixelReader pr = map.getPixelReader();
            if (pr != null) pr.getPixels(0, 0, texW, texH, PixelFormat.getIntArgbInstance(), texPixels, 0, texW);
            renderSoftwareFrame();
        }
    }

    public void setShowOrbit(boolean show) {
        this.showOrbit = show;
        if (hardware3D && orbitGroup != null) orbitGroup.setVisible(show);
        else renderSoftwareFrame();
    }

    private static String resolveTextureKey(String name) {
        if (name == null) return "earth";
        String n = name.toLowerCase(Locale.ROOT);
        if (n.contains("earth")) return "earth";
        if (n.contains("mars")) return "mars";
        if (n.contains("jupiter") || n.contains("europa")) return "jupiter";
        if (n.contains("saturn") || n.contains("titan")) return "saturn";
        if (n.contains("mercury")) return "mercury";
        if (n.contains("venus")) return "venus";
        if (n.contains("uranus")) return "uranus";
        if (n.contains("neptune")) return "neptune";
        if (n.contains("moon") || n.contains("luna")) return "moon";
        if (n.contains("sun")) return "sun";
        return "mars";
    }

    private static Image loadTexture(String key) {
        return TEXTURE_CACHE.computeIfAbsent(key, k -> {
            InputStream in = Planet3DViewport.class.getResourceAsStream("/textures/" + k + "_map.jpg");
            if (in == null) in = Planet3DViewport.class.getResourceAsStream("/textures/earth_map.jpg");
            return in != null ? new Image(in) : null;
        });
    }

    private void startAnimation() {
        timer = new AnimationTimer() {
            private long last = 0;
            private long swAcc = 0;
            @Override
            public void handle(long now) {
                if (last == 0) { last = now; return; }
                double dt = Math.min(0.05, (now - last) / 1_000_000_000.0);
                last = now;
                if (!dragging) spinDeg = (spinDeg + dt * 10.0) % 360;
                orbitDeg = (orbitDeg + dt * 24.0) % 360;

                if (hardware3D) {
                    spinRotateY.setAngle(spinDeg);
                    orbitRotateY.setAngle(orbitDeg);
                } else {
                    swAcc += (long) (dt * 1000);
                    if (swAcc >= 55) { // ~18fps smooth software 3D fallback
                        swAcc = 0;
                        renderSoftwareFrame();
                    }
                }
            }
        };
        timer.start();
    }

    public void dispose() {
        if (timer != null) timer.stop();
    }
}
