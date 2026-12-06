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

    /** Record codes such as ORD-50012, RST-90001 or plain numeric IDs: shown in mono. */
    private static final java.util.regex.Pattern CODE = java.util.regex.Pattern.compile("([A-Z]{2,4}-)?[0-9]+");

    private TableStyler() {
    }

    public static <T> void apply(JTable table, List<Column<T>> columns) {
        table.setRowHeight(38);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFillsViewportHeight(true);
        table.setBackground(Theme.surface());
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
                    : c.kind() == Column.Kind.IMAGE ? new ImageRenderer() : new CellRenderer(c));
        }
    }

    /** Styles a table's JScrollPane so viewport and upper-right corner match Light and Dark modes. */
    public static void styleScrollPane(javax.swing.JScrollPane sp) {
        sp.getViewport().setBackground(Theme.surface());
        sp.setBackground(Theme.surface());
        javax.swing.JPanel corner = new javax.swing.JPanel() {
            @Override
            protected void paintComponent(java.awt.Graphics g) {
                g.setColor(Theme.surfaceAlt());
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(Theme.border());
                g.fillRect(0, getHeight() - 1, getWidth(), 1);
            }
        };
        sp.setCorner(javax.swing.JScrollPane.UPPER_RIGHT_CORNER, corner);
    }

    static Color rowColor(JTable table, int row, boolean selected) {
        if (selected) {
            return Theme.selectedRow();
        }
        if (table instanceof FitTable && ((FitTable) table).getHoverRow() == row) {
            return Theme.rowHover();
        }
        return row % 2 == 0 ? Theme.surface() : Theme.stripe();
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
            case ID:
                return String.valueOf(((Number) value).intValue());
            case INTEGER:
                return String.format("%,d", ((Number) value).intValue());
            default:
                return String.valueOf(value);
        }
    }

    /** Formats plain values, optionally with a leading product/record thumbnail icon. */
    static final class CellRenderer extends DefaultTableCellRenderer {
        private final Column<?> col;

        CellRenderer(Column<?> col) {
            this.col = col;
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Column.Kind kind = col.kind();
            super.getTableCellRendererComponent(table, format(kind, value), isSelected, false, row, column);
            setBackground(rowColor(table, row, isSelected));
            setForeground(Theme.text());
            boolean numeric = kind == Column.Kind.CURRENCY || kind == Column.Kind.DECIMAL || kind == Column.Kind.KM
                    || kind == Column.Kind.PERCENT || kind == Column.Kind.INTEGER || kind == Column.Kind.ID;
            setHorizontalAlignment(numeric ? SwingConstants.RIGHT : SwingConstants.LEFT);
            if (col.hasIcon() && row >= 0 && table.getModel() instanceof RecordTableModel<?> rtm) {
                int mr = table.convertRowIndexToModel(row);
                javax.swing.Icon icon = col.iconOf(rtm.getRow(mr));
                setIcon(icon);
                setIconTextGap(10);
            } else {
                setIcon(null);
            }
            // numbers, peso amounts and record codes in mono so digits line up
            boolean code = CODE.matcher(getText()).matches();
            int style = column == 0 ? Font.BOLD : Font.PLAIN;
            boolean mono = numeric || code;
            setFont(mono ? Theme.mono(style, 13) : Theme.font(style, 13));
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.hairline()),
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
            setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.hairline()));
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
            pill.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.hairline()));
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
            l.setForeground(Theme.brand());
            l.setBackground(Theme.surfaceAlt());
            l.setOpaque(true);
            Class<?> type = table.getModel().getColumnClass(table.convertColumnIndexToModel(column));
            l.setHorizontalAlignment(type == Double.class || type == Integer.class ? SwingConstants.RIGHT : SwingConstants.LEFT);
            l.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.border()), new EmptyBorder(0, 14, 0, 14)));
            return l;
        }
    }
}
