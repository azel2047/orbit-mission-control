package com.orbit.ui.component;

import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;

/** Crisp 16px geometric SVG vector icons (no generic emoji/unicode glyphs). */
public final class SvgIcons {

    private SvgIcons() {}

    public static SVGPath icon(String key, String hexColor) {
        SVGPath p = new SVGPath();
        p.setContent(switch (key) {
            case "dashboard"  -> "M3 3h7v7H3V3zm11 0h7v7h-7V3zM3 14h7v7H3v-7zm11 0h7v7h-7v-7z";
            case "missions"   -> "M12 2L4.5 20.3l.7.7L12 18l6.8 3 .7-.7L12 2z";
            case "fleet"      -> "M12 2l3 7h7l-5.5 4.5 2 7.5L12 16.5 5.5 21l2-7.5L2 9h7l3-7z";
            case "astronauts" -> "M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zm0 2c-4.4 0-8 2.2-8 5v2h16v-2c0-2.8-3.6-5-8-5z";
            case "crew"       -> "M16 11a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM8 11a3 3 0 1 0 0-6 3 3 0 0 0 0 6zm0 2c-2.7 0-6 1.3-6 4v2h12v-2c0-2.7-3.3-4-6-4zm8 0c-.5 0-1 .1-1.5.2 1.2.9 2 2.1 2 3.8v2h5v-2c0-2.4-2.8-4-5.5-4z";
            case "explore"    -> "M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20zm0 18a8 8 0 1 1 0-16 8 8 0 0 1 0 16zm-1-11l5-2-2 5-5 2 2-5z";
            case "live"       -> "M4 12a8 8 0 0 1 16 0m-3 0a5 5 0 0 0-10 0m5 0a1.5 1.5 0 1 0 0 .01";
            case "logs"       -> "M12 2L1 21h22L12 2zm0 6l1 7h-2l1-7zm0 9a1.2 1.2 0 1 1 0 2.4 1.2 1.2 0 0 1 0-2.4z";
            case "reports"    -> "M4 19h16v2H4v-2zm2-4h3v4H6v-4zm5-5h3v9h-3v-9zm5-4h3v13h-3V6z";
            case "users"      -> "M12 1a5 5 0 0 1 5 5v2h2a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V10a2 2 0 0 1 2-2h2V6a5 5 0 0 1 5-5zm0 2a3 3 0 0 0-3 3v2h6V6a3 3 0 0 0-3-3z";
            default           -> "M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20z";
        });
        p.setScaleX(0.68);
        p.setScaleY(0.68);
        p.setFill(Color.web(hexColor));
        return p;
    }
}
