package com.javarice.gwds.ui.table;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.function.Function;

/**
 * Describes one table column: header text, display kind, preferred width and value getter.
 * Values stay raw (numbers, dates) so sorting is correct; the renderer formats them.
 */
public final class Column<T> {

    public enum Kind { TEXT, ID, INTEGER, CURRENCY, DECIMAL, KM, PERCENT, DATE, DATETIME, STATUS, IMAGE }

    private final String header;
    private final Kind kind;
    private final int width;
    private final Function<T, Object> getter;
    private final Function<T, javax.swing.Icon> iconGetter;

    private Column(String header, Kind kind, int width, Function<T, Object> getter,
                   Function<T, javax.swing.Icon> iconGetter) {
        this.header = header;
        this.kind = kind;
        this.width = width;
        this.getter = getter;
        this.iconGetter = iconGetter;
    }

    public static <T> Column<T> of(String header, Kind kind, int width, Function<T, Object> getter) {
        return new Column<>(header, kind, width, getter, null);
    }

    public static <T> Column<T> text(String header, int width, Function<T, Object> getter) {
        return new Column<>(header, Kind.TEXT, width, getter, null);
    }

    /** Text column whose cell renders a leading thumbnail icon beside the formatted text. */
    public static <T> Column<T> withIcon(String header, int width, Function<T, Object> getter,
                                         Function<T, javax.swing.Icon> iconGetter) {
        return new Column<>(header, Kind.TEXT, width, getter, iconGetter);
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

    public boolean hasIcon() {
        return iconGetter != null;
    }

    @SuppressWarnings("unchecked")
    public javax.swing.Icon iconOf(Object row) {
        return iconGetter == null || row == null ? null : iconGetter.apply((T) row);
    }

    public Class<?> type() {
        switch (kind) {
            case ID:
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
