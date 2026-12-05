package com.javarice.gwds.ui.table;

import com.javarice.gwds.ui.components.StatusBadge;
import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.util.Format;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;

/**
 * Applies the application's table look: roomy rows, zebra striping, formatted
 * values, status pills and a flat header with sort indicators.
 */
public final class TableStyler {

    private static final Color STRIPE = com.javarice.gwds.ui.theme.ThemePalette.STONE;
    private static final Color SELECTED = Theme.ACCENT_TINT;
    private static final Color HOVER = com.javarice.gwds.ui.theme.ThemePalette.WARM_SLATE;
    /** Record codes such as ORD-50012, RST-90001 or plain numeric IDs: shown in mono. */
    private static final java.util.regex.Pattern CODE = java.util.regex.Pattern.compile("([A-Z]{2,4}-)?[0-9]+");

    private TableStyler() {
    }

    public static <T> void apply(JTable table, List<Column<T>> columns) {
        table.setRowHeight(38);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFillsViewportHeight(true);
        table.setBackground(Color.WHITE);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFont(Theme.font(Font.PLAIN, 13));
        table.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        JTableHeader header = table.getTableHeader();
        header.setReorderingAllowed(false);
        header.setPreferredSize(new Dimension(10, 38));
        header.setDefaultRenderer(new HeaderRenderer(table));
        for (int i = 0; i < columns.size(); i++) {
            Column<T> c = columns.get(i);
            TableColumn tc = table.getColumnModel().getColumn(i);
            tc.setPreferredWidth(c.width());
            tc.setCellRenderer(c.kind() == Column.Kind.STATUS ? new PillRenderer()
                    : c.kind() == Column.Kind.IMAGE ? new ImageRenderer() : new CellRenderer(c.kind()));
        }
    }

    static Color rowColor(JTable table, int row, boolean selected) {
        if (selected) {
            return SELECTED;
        }
        if (table instanceof FitTable && ((FitTable) table).getHoverRow() == row) {
            return HOVER;
        }
        return row % 2 == 0 ? Color.WHITE : STRIPE;
    }

    public static String format(Column.Kind kind, Object value) {
        if (value == null) {
            return "";
        }
        switch (kind) {
            case CURRENCY:
                return Format.peso(((Number) value).doubleValue());
            case DECIMAL:
                return Format.number(((Number) value).doubleValue());
            case KM:
                return Format.km(((Number) value).doubleValue());
            case PERCENT:
                return Format.percent(((Number) value).doubleValue());
            case DATE:
                return Format.date((LocalDate) value);
            case DATETIME:
                return Format.dateTime((LocalDateTime) value);
            case INTEGER:
                return String.format("%,d", ((Number) value).intValue());
            default:
                return String.valueOf(value);
        }
    }

    /** Formats plain values. */
    static final class CellRenderer extends DefaultTableCellRenderer {
        private final Column.Kind kind;

        CellRenderer(Column.Kind kind) {
            this.kind = kind;
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, format(kind, value), isSelected, false, row, column);
            setBackground(rowColor(table, row, isSelected));
            setForeground(Theme.TEXT);
            boolean numeric = kind == Column.Kind.CURRENCY || kind == Column.Kind.DECIMAL || kind == Column.Kind.KM
                    || kind == Column.Kind.PERCENT || kind == Column.Kind.INTEGER;
            setHorizontalAlignment(numeric ? SwingConstants.RIGHT : SwingConstants.LEFT);
            // numbers, peso amounts and record codes in mono so digits line up
            boolean code = CODE.matcher(getText()).matches();
            int style = column == 0 ? Font.BOLD : Font.PLAIN;
            boolean mono = numeric || code;
            setFont(mono ? Theme.mono(style, 13) : Theme.font(style, 13));
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.HAIRLINE),
                    new EmptyBorder(mono ? monoShift(table, style) : 0, 14, 0, 14)));
            setToolTipText(getText().length() > 24 ? getText() : null);
            return this;
        }

        @Override
        public boolean isOpaque() {
            return true;
        }

        /**
         * Top inset that puts a mono cell's baseline on the sans cells' baseline. Labels centre text
         * by ascent and descent, and Consolas has a different ratio than Segoe UI, so without this its
         * digits sit about 2 px high. A top inset moves the centre down by half its size.
         */
        private static int monoShift(JTable table, int style) {
            java.awt.FontMetrics sans = table.getFontMetrics(Theme.font(style, 13));
            java.awt.FontMetrics mono = table.getFontMetrics(Theme.mono(style, 13));
            return Math.max(0, (sans.getAscent() - sans.getDescent()) - (mono.getAscent() - mono.getDescent()));
        }
    }

    /** Centers an icon (supplier logo) on the striped row background. */
    static final class ImageRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, "", isSelected, false, row, column);
            setIcon(value instanceof javax.swing.Icon ? (javax.swing.Icon) value : null);
            setHorizontalAlignment(SwingConstants.CENTER);
            setBackground(rowColor(table, row, isSelected));
            setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.HAIRLINE));
            return this;
        }
    }

    /** Draws a coloured status pill. */
    static final class PillRenderer implements TableCellRenderer {
        private final StatusBadge pill = new StatusBadge();

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            pill.setText(value == null ? "" : value.toString());
            pill.setRowBackground(rowColor(table, row, isSelected));
            pill.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.HAIRLINE));
            return pill;
        }
    }

    /** Flat header with sort arrow. */
    static final class HeaderRenderer extends DefaultTableCellRenderer {
        private final JTable table;

        HeaderRenderer(JTable table) {
            this.table = table;
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            String text = value == null ? "" : value.toString();
            RowSorter<?> sorter = table.getRowSorter();
            if (sorter != null && !sorter.getSortKeys().isEmpty()) {
                RowSorter.SortKey key = sorter.getSortKeys().get(0);
                if (table.convertColumnIndexToModel(column) == key.getColumn() && key.getSortOrder() != SortOrder.UNSORTED) {
                    text += key.getSortOrder() == SortOrder.ASCENDING ? "  ▲" : "  ▼";
                }
            }
            JLabel l = (JLabel) super.getTableCellRendererComponent(t, text, false, false, row, column);
            l.setFont(Theme.font(Font.BOLD, 12));
            l.setForeground(Theme.BRAND); // cobalt slate: the brief's "crisp blue data headers"
            l.setBackground(Theme.SURFACE_ALT);
            l.setOpaque(true);
            Class<?> type = table.getModel().getColumnClass(table.convertColumnIndexToModel(column));
            l.setHorizontalAlignment(type == Double.class || type == Integer.class ? SwingConstants.RIGHT : SwingConstants.LEFT);
            l.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER), new EmptyBorder(0, 14, 0, 14)));
            return l;
        }
    }
}
