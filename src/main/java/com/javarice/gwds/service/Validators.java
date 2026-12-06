package com.javarice.gwds.service;

import java.util.regex.Pattern;

/**
 * Reusable validation rules. Every failure becomes a ValidationException with a
 * readable message.
 */
public final class Validators {

    private static final Pattern EMAIL = Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)*\\.[A-Za-z]{2,}$");
    /** PH mobile (09XXXXXXXXX / +639XXXXXXXXX) or Cebu landline (032XXXXXXX / +6332XXXXXXX). */
    private static final Pattern PHONE = Pattern.compile("^(09\\d{9}|\\+639\\d{9}|032\\d{7}|\\+6332\\d{7})$");

    private Validators() {
    }

    public static void require(boolean condition, String message) throws ValidationException {
        if (!condition) {
            throw new ValidationException(message);
        }
    }

    public static String requireText(String value, String field, int maxLength) throws ValidationException {
        String v = value == null ? "" : value.trim();
        require(!v.isEmpty(), field + " is required.");
        require(v.length() <= maxLength, field + " must not exceed " + maxLength + " characters.");
        return v;
    }

    public static String optionalText(String value, String field, int maxLength) throws ValidationException {
        String v = value == null ? "" : value.trim();
        require(v.length() <= maxLength, field + " must not exceed " + maxLength + " characters.");
        return v;
    }

    public static String requireEmail(String value) throws ValidationException {
        String v = requireText(value, "E-mail address", 80);
        require(EMAIL.matcher(v).matches(), "E-mail address \"" + v + "\" is not valid (example: name@business.com).");
        return v.toLowerCase();
    }

    public static String optionalGmail(String value) throws ValidationException {
        String v = optionalText(value, "Gmail address", 80);
        if (v.isEmpty()) {
            return "";
        }
        String lower = v.toLowerCase();
        require(EMAIL.matcher(lower).matches() && (lower.endsWith("@gmail.com") || lower.endsWith("@googlemail.com")),
                "Linked Gmail address \"" + v + "\" must be a valid @gmail.com address.");
        return lower;
    }

    public static String requirePhone(String value, String field) throws ValidationException {
        String v = requireText(value, field, 20).replaceAll("[\\s()-]", "");
        require(PHONE.matcher(v).matches(),
                field + " must be a PH mobile number (09XXXXXXXXX or +639XXXXXXXXX) or a Cebu landline (032XXXXXXX or +6332XXXXXXX).");
        return v;
    }

    public static <T> T requireSelected(T value, String field) throws ValidationException {
        require(value != null, "Please select " + field + ".");
        return value;
    }

    public static double requireRange(double value, double min, double max, String field) throws ValidationException {
        require(!Double.isNaN(value) && value >= min && value <= max,
                field + " must be between " + trim(min) + " and " + trim(max) + ".");
        return value;
    }

    public static int requireRange(int value, int min, int max, String field) throws ValidationException {
        require(value >= min && value <= max, field + " must be between " + min + " and " + max + ".");
        return value;
    }

    /**
     * Rounds a decimal input (price, cost, percent, distance) to 2 places, as the database
     * stores it, so checks run on exactly the value that is saved. NaN is left for the range check.
     */
    public static double cents(double value) {
        return Double.isFinite(value) ? java.math.BigDecimal.valueOf(value)
                .setScale(2, java.math.RoundingMode.HALF_UP).doubleValue() : value;
    }

    private static final java.util.Set<String> COMMON_WEAK_PASSWORDS = java.util.Set.of(
            "123456", "1234567", "12345678", "123456789", "password", "password1", "qwerty",
            "abc123", "letmein", "welcome", "iloveyou", "admin1234", "000000", "111111");

    public static void requireStrongPassword(String password, String username, String field) throws ValidationException {
        if (password == null || password.length() < 6) {
            throw new ValidationException("Password must be at least 6 characters.", field);
        }
        String lower = password.toLowerCase();
        if (username != null && !username.isBlank() && lower.equals(username.trim().toLowerCase())) {
            throw new ValidationException("Password cannot be the same as the username.", field);
        }
        if (COMMON_WEAK_PASSWORDS.contains(lower) || password.chars().distinct().count() <= 1) {
            throw new ValidationException("Password is too weak or predictable. Choose a stronger password.", field);
        }
    }

    private static String trim(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }
}
