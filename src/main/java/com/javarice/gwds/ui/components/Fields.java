package com.javarice.gwds.ui.components;

import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.theme.Theme;
import java.awt.Dimension;
import java.awt.Font;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Collection;
import javax.swing.JComboBox;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;

/**
 * Factory and parsing helpers for form inputs.
 */
public final class Fields {

    private Fields() {
    }

    public static JTextField text(String value) {
        return new ModernTextField(value);
    }

    public static JTextArea area(int rows) {
        return area("", rows);
    }

    public static JTextArea area(String value, int rows) {
        JTextArea a = new JTextArea(value == null ? "" : value, rows, 20);
        a.setUI(new javax.swing.plaf.basic.BasicTextAreaUI());
        ModernTextField.style(a);
        a.setLineWrap(true);
        a.setWrapStyleWord(true);
        a.setBorder(new EmptyBorder(7, 12, 7, 12));
        // Tab moves to the next field instead of inserting literal tabs in wholesale forms
        a.setFocusTraversalKeys(java.awt.KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
        a.setFocusTraversalKeys(java.awt.KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
        return a;
    }

    /** Theme-aware checkbox with consistent typography. */
    public static javax.swing.JCheckBox checkBox(String text, boolean selected) {
        javax.swing.JCheckBox cb = new javax.swing.JCheckBox(text, selected);
        cb.setOpaque(false);
        cb.setFont(Theme.font(Font.PLAIN, 13));
        cb.setForeground(Theme.text());
        return cb;
    }

    /** Text area inside a rounded frame that matches ModernTextField (yellow ring on focus). */
    public static JScrollPane scroll(JTextArea area) {
        JScrollPane sp = new JScrollPane(area) {
            @Override
            protected void paintComponent(java.awt.Graphics g) {
                ModernTextField.paintFieldBackground(g, this, area.isFocusOwner());
            }
        };
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.setViewportBorder(null);
        sp.setBorder(new EmptyBorder(3, 3, 3, 3));
        sp.setPreferredSize(new Dimension(200, area.getRows() * 20 + 22));
        return sp;
    }

    public static <T> JComboBox<T> combo(Collection<T> items) {
        JComboBox<T> c = new JComboBox<>();
        for (T t : items) {
            c.addItem(t);
        }
        c.setPreferredSize(new Dimension(200, 38));
        c.setFont(Theme.font(Font.PLAIN, 13));
        return c;
    }

    public static String value(JTextField f) {
        return f.getText().trim();
    }

    public static double parseDouble(JTextField f, String field) throws ValidationException {
        String t = f.getText().trim().replace(",", "").replace("₱", "").replace("%", "");
        if (t.isEmpty()) {
            throw new ValidationException(field + " is required.");
        }
        try {
            return Double.parseDouble(t);
        } catch (NumberFormatException e) {
            throw new ValidationException(field + " must be a number (for example 1250.00). \"" + f.getText().trim() + "\" is not valid.");
        }
    }

    public static int parseInt(JTextField f, String field) throws ValidationException {
        String t = f.getText().trim().replace(",", "");
        if (t.isEmpty()) {
            throw new ValidationException(field + " is required.");
        }
        try {
            return Integer.parseInt(t);
        } catch (NumberFormatException e) {
            throw new ValidationException(field + " must be a whole number. \"" + f.getText().trim() + "\" is not valid.");
        }
    }

    public static LocalDate parseDate(JTextField f, String field) throws ValidationException {
        String t = f.getText().trim();
        if (t.isEmpty()) {
            throw new ValidationException(field + " is required.");
        }
        try {
            return LocalDate.parse(t);
        } catch (DateTimeParseException e) {
            throw new ValidationException(field + " must use the format YYYY-MM-DD (for example 2026-11-26).");
        }
    }
}
