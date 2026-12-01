package com.javarice.gwds.controller;

import com.javarice.gwds.util.Format;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.JComponent;

/**
 * Read-only description of one record, rendered by the details panel and the
 * "View Details" dialog.
 */
public class RecordDetails {

    /** A label/value row, or a section heading when {@code section} is true. */
    public static final class Row {
        public final String label;
        public final String value;
        public final boolean section;

        Row(String label, String value, boolean section) {
            this.label = label;
            this.value = value;
            this.section = section;
        }
    }

    private final String title;
    private final String subtitle;
    private final String status;
    private final List<Row> rows = new ArrayList<>();
    private javax.swing.Icon image;
    private String extraTitle;
    private Supplier<JComponent> extra;

    public RecordDetails(String title, String subtitle, String status) {
        this.title = title;
        this.subtitle = subtitle;
        this.status = status;
    }

    public RecordDetails section(String name) {
        rows.add(new Row(name, "", true));
        return this;
    }

    public RecordDetails field(String label, String value) {
        rows.add(new Row(label, Format.orDash(value), false));
        return this;
    }

    /** Extra component (e.g. order line items). A supplier is used so each view gets its own instance. */
    public RecordDetails extra(String title, Supplier<JComponent> component) {
        this.extraTitle = title;
        this.extra = component;
        return this;
    }

    public String getTitle() {
        return title;
    }

    public String getSubtitle() {
        return subtitle;
    }

    /** Large picture shown above the title (e.g. a supplier logo). */
    public RecordDetails image(javax.swing.Icon icon) {
        this.image = icon;
        return this;
    }

    public javax.swing.Icon getImage() {
        return image;
    }

    public String getStatus() {
        return status;
    }

    public List<Row> getRows() {
        return rows;
    }

    public String getExtraTitle() {
        return extraTitle;
    }

    public Supplier<JComponent> getExtra() {
        return extra;
    }
}
