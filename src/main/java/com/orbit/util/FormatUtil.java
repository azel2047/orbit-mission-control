package com.orbit.util;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

/** Concise scientific and financial formatters. */
public final class FormatUtil {

    private FormatUtil() {}

    public static String money(BigDecimal usd) {
        if (usd == null) return "—";
        double v = usd.doubleValue();
        if (v >= 1_000_000_000) return String.format(Locale.US, "$%.2fB", v / 1_000_000_000.0);
        if (v >= 1_000_000) return String.format(Locale.US, "$%.1fM", v / 1_000_000.0);
        return NumberFormat.getCurrencyInstance(Locale.US).format(usd);
    }

    public static String distanceKm(BigDecimal km) {
        if (km == null) return "—";
        double v = km.doubleValue();
        if (v == 0) return "0 km (Origin)";
        if (v >= 1_000_000_000_000.0) return String.format(Locale.US, "%.2f ly", v / 9.461e12);
        if (v >= 1_000_000_000.0) return String.format(Locale.US, "%.2fB km", v / 1e9);
        if (v >= 1_000_000.0) return String.format(Locale.US, "%.1fM km", v / 1e6);
        return String.format(Locale.US, "%,.0f km", v);
    }

    public static String number(BigDecimal n, String unit) {
        if (n == null) return "—";
        return String.format(Locale.US, "%,.2f %s", n.doubleValue(), unit);
    }
}
