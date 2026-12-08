package com.orbit.util;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.regex.Pattern;

/** Reusable, side-effect free validation helpers. Each {@code check*} appends to an error list. */
public final class ValidationUtil {

    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9._-]{3,50}$");
    private static final Pattern MISSION_CODE = Pattern.compile("^[A-Z0-9]+(-[A-Z0-9]+)*$");

    private ValidationUtil() {
    }

    public static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    public static boolean isValidEmail(String s) {
        return s != null && s.length() <= 120 && EMAIL.matcher(s).matches();
    }

    public static boolean isValidUsername(String s) {
        return s != null && USERNAME.matcher(s).matches();
    }

    /** Mission codes: upper-case letters/digits separated by single dashes, e.g. ARES-01. */
    public static boolean isValidMissionCode(String s) {
        return s != null && s.length() >= 3 && s.length() <= 30 && MISSION_CODE.matcher(s).matches();
    }

    /**
     * Password policy: at least 8 characters with upper-case, lower-case, digit and a symbol.
     */
    public static boolean isStrongPassword(String s) {
        if (s == null || s.length() < 8 || s.length() > 72) return false;
        boolean up = false, low = false, digit = false, sym = false;
        for (char c : s.toCharArray()) {
            if (Character.isUpperCase(c)) up = true;
            else if (Character.isLowerCase(c)) low = true;
            else if (Character.isDigit(c)) digit = true;
            else sym = true;
        }
        return up && low && digit && sym;
    }

    public static void required(List<String> errors, String value, String field) {
        if (isBlank(value)) errors.add(field + " is required.");
    }

    public static void required(List<String> errors, Object value, String field) {
        if (value == null) errors.add(field + " is required.");
    }

    public static void maxLength(List<String> errors, String value, int max, String field) {
        if (value != null && value.length() > max) errors.add(field + " must be at most " + max + " characters.");
    }

    public static void range(List<String> errors, Integer value, int min, int max, String field) {
        if (value != null && (value < min || value > max)) {
            errors.add(field + " must be between " + min + " and " + max + ".");
        }
    }

    public static void nonNegative(List<String> errors, BigDecimal value, String field) {
        if (value != null && value.signum() < 0) errors.add(field + " cannot be negative.");
    }

    public static void notInFuture(List<String> errors, LocalDate date, String field) {
        if (date != null && date.isAfter(LocalDate.now())) errors.add(field + " cannot be in the future.");
    }

    /** Parses an integer, returning {@code null} for blank input; throws for malformed input. */
    public static Integer parseInteger(String text, String field, List<String> errors) {
        if (isBlank(text)) return null;
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            errors.add(field + " must be a whole number.");
            return null;
        }
    }

    public static BigDecimal parseDecimal(String text, String field, List<String> errors) {
        if (isBlank(text)) return null;
        try {
            return new BigDecimal(text.trim().replace(",", ""));
        } catch (NumberFormatException e) {
            errors.add(field + " must be a number.");
            return null;
        }
    }

    public static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
}
