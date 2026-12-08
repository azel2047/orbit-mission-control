package com.orbit.util;

import com.orbit.config.AppConfig;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.prefs.Preferences;

/** Date/time formatting with a user-configurable 24h / 12h clock (default 24h). */
public final class DateUtil {

    private static final String PREF_KEY = "time.format.24h";
    private static final Preferences PREFS = Preferences.userRoot().node("com/orbit");
    private static volatile Boolean use24h;

    public static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);
    public static final DateTimeFormatter ISO_DATE = DateTimeFormatter.ISO_LOCAL_DATE;

    private DateUtil() {
    }

    public static boolean is24Hour() {
        if (use24h == null) {
            boolean def = AppConfig.get().use24HourClock();
            use24h = PREFS.getBoolean(PREF_KEY, def);
        }
        return use24h;
    }

    public static void set24Hour(boolean value) {
        use24h = value;
        PREFS.putBoolean(PREF_KEY, value);
    }

    private static DateTimeFormatter timeFormatter() {
        return DateTimeFormatter.ofPattern(is24Hour() ? "HH:mm" : "hh:mm a", Locale.ENGLISH);
    }

    public static String formatDate(LocalDate d) {
        return d == null ? "—" : DATE.format(d);
    }

    public static String formatTime(LocalDateTime t) {
        return t == null ? "—" : timeFormatter().format(t);
    }

    public static String formatDateTime(LocalDateTime t) {
        return t == null ? "—" : DATE.format(t) + "  " + timeFormatter().format(t);
    }

    /** Mission-elapsed style countdown, e.g. "T−41d 06h 12m" or "T+12d 03h 00m". */
    public static String countdown(LocalDateTime now, LocalDateTime target) {
        if (target == null) return "—";
        Duration d = Duration.between(now, target);
        String sign = d.isNegative() ? "T+" : "T−";
        d = d.abs();
        long days = d.toDays();
        long hours = d.minusDays(days).toHours();
        long mins = d.minusDays(days).minusHours(hours).toMinutes();
        long secs = d.minusDays(days).minusHours(hours).minusMinutes(mins).getSeconds();
        return String.format("%s%dd %02dh %02dm %02ds", sign, days, hours, mins, secs);
    }

    public static long daysBetween(LocalDate a, LocalDate b) {
        return ChronoUnit.DAYS.between(a, b);
    }

    /** Relative description such as "3h ago" or "2d ago". */
    public static String relative(LocalDateTime t, LocalDateTime now) {
        if (t == null) return "—";
        Duration d = Duration.between(t, now);
        if (d.isNegative()) return "scheduled";
        if (d.toMinutes() < 1) return "just now";
        if (d.toHours() < 1) return d.toMinutes() + "m ago";
        if (d.toDays() < 1) return d.toHours() + "h ago";
        if (d.toDays() < 60) return d.toDays() + "d ago";
        return formatDate(t.toLocalDate());
    }
}
