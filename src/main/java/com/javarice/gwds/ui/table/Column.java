package com.javarice.gwds.ui.table;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.function.Function;

/**
 * Describes one table column: header text, display kind, preferred width and value getter.
 * Values stay raw (numbers, dates) so sorting is correct; the renderer formats them.
 */
public final class Column<T> {

    public enum Kind { TEXT, INTEGER, CURRENCY, DECIMAL, KM, PERCENT, DATE, DATETIME, STATUS, IMAGE }

    private final String header;
    private final Kind kind;
    private final int width;
    private final Function<T, Object> getter;

    private Column(String header, Kind kind, int width, Function<T, Object> getter) {
        this.header = header;
        this.kind = kind;
        this.width = width;
        this.getter = getter;
    }

    public static <T> Column<T> of(String header, Kind kind, int width, Function<T, Object> getter) {
        return new Column<>(header, kind, width, getter);
    }

    public static <T> Column<T> text(String header, int width, Function<T, Object> getter) {
        return new Column<>(header, Kind.TEXT, width, getter);
    }

    public String header() {
        return header;
    }

    public Kind kind() {
        return kind;
    }

    public int width() {
        return width;
    }

    public Object value(T row) {
        return getter.apply(row);
    }

    public Class<?> type() {
        switch (kind) {
            case INTEGER:
                return Integer.class;
            case CURRENCY:
            case DECIMAL:
            case KM:
            case PERCENT:
                return Double.class;
            case DATE:
                return LocalDate.class;
            case DATETIME:
                return LocalDateTime.class;
            case IMAGE:
                return javax.swing.Icon.class;
            default:
                return String.class;
        }
    }
}
