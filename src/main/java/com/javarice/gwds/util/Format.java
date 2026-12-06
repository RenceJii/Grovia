package com.javarice.gwds.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Display formatting helpers (Philippine peso, dates, distances, percentages).
 */
public final class Format {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d, yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("MMM d, yyyy  h:mm a");

    private Format() {
    }

    public static String peso(double amount) {
        if (Math.abs(amount) < 0.005) {
            return "₱0.00";
        }
        return amount < 0 ? String.format("-₱%,.2f", -amount) : String.format("₱%,.2f", amount);
    }

    public static String date(LocalDate d) {
        return d == null ? "" : DATE.format(d);
    }

    public static String dateTime(LocalDateTime d) {
        return d == null ? "" : DATE_TIME.format(d);
    }

    public static String km(double km) {
        return String.format("%.1f km", km);
    }

    public static String percent(double p) {
        return (p == Math.rint(p) ? String.format("%.0f", p) : String.format("%.1f", p)) + "%";
    }

    public static String number(double v) {
        return v == Math.rint(v) ? String.format("%.0f", v) : String.format("%.2f", v);
    }

    public static String orDash(String s) {
        return s == null || s.isBlank() ? "—" : s;
    }
}
