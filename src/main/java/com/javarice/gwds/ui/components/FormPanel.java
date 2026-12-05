package com.javarice.gwds.ui.components;

import com.javarice.gwds.ui.theme.Theme;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;

/**
 * Grid form with labels above inputs. Required fields show a red asterisk.
 * Each input is named after its label so it can be located by automated tests.
 * <p>
 * Validation errors are shown inline: {@link #showFieldError(String)} finds the field the
 * service message is about (by its label), outlines it in red, shows the message under it and
 * moves focus there. Editing the field clears its error.
 */
public class FormPanel extends JPanel {

    /** Client property read by ModernTextField.paintFieldBackground to draw the error outline. */
    public static final String INVALID = "grovia.invalid";

    private final int columns;
    private int col;
    private int row;
    private final List<Entry> entries = new ArrayList<>();

    private static final class Entry {
        final String[] tokens;
        final JComponent field;
        final JComponent input;
        final JLabel error;

        Entry(String label, JComponent field, JComponent input, JLabel error) {
            String n = normalize(label.replaceAll("\\(.*?\\)", ""));
            this.tokens = n.isEmpty() ? new String[0] : n.split(" ");
            this.field = field;
            this.input = input;
            this.error = error;
        }
    }

    public FormPanel(int columns) {
        super(new GridBagLayout());
        this.columns = columns;
        setBackground(Theme.surface());
        setBorder(new EmptyBorder(18, Theme.SPACE_LG, 6, Theme.SPACE_LG));
    }

    public <C extends JComponent> C addField(String label, C field, boolean required) {
        return addField(label, field, required, 1, null);
    }

    public <C extends JComponent> C addField(String label, C field, boolean required, int span, String hint) {
        span = Math.min(span, columns);
        if (col + span > columns) {
            nextRow();
        }
        JPanel cell = new JPanel(new BorderLayout(0, 6));
        cell.setOpaque(false);
        JLabel l = new JLabel(required ? "<html>" + label + " <font color='" + Theme.hex(Theme.dangerText()) + "'>*</font></html>" : label);
        l.setFont(Theme.font(Font.BOLD, 12));
        l.setForeground(Theme.text());
        cell.add(l, BorderLayout.NORTH);
        field.setName(label);
        JComponent input = field;
        if (field instanceof JScrollPane) {
            Component view = ((JScrollPane) field).getViewport().getView();
            view.setName(label);
            if (view instanceof JComponent) {
                input = (JComponent) view;
            }
        }
        // screen readers announce the label (and "required") for the input
        l.setLabelFor(input);
        accessible(input, label + (required ? " (required)" : ""), null);
        cell.add(field, BorderLayout.CENTER);

        JPanel south = new JPanel();
        south.setOpaque(false);
        south.setLayout(new BoxLayout(south, BoxLayout.Y_AXIS));
        JLabel error = new JLabel();
        error.setName(label + ".error");
        error.setFont(Theme.font(Font.BOLD, 11));
        error.setForeground(Theme.dangerText());
        error.setVisible(false);
        south.add(error);
        if (hint != null) {
            JLabel h = new JLabel(hint);
            h.setFont(Theme.font(Font.PLAIN, 11));
            h.setForeground(Theme.muted());
            south.add(h);
            accessible(input, null, hint);
        }
        cell.add(south, BorderLayout.SOUTH);

        Entry entry = new Entry(label, field, input, error);
        entries.add(entry);
        clearOnEdit(entry);

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = col;
        gc.gridy = row;
        gc.gridwidth = span;
        gc.weightx = 1;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.anchor = GridBagConstraints.NORTHWEST;
        int half = Theme.SPACE_SM;
        gc.insets = new Insets(0, col == 0 ? 0 : half, 14, col + span >= columns ? 0 : half);
        add(cell, gc);
        col += span;
        if (col >= columns) {
            nextRow();
        }
        return field;
    }

    public void addSection(String title) {
        if (col > 0) {
            nextRow();
        }
        JPanel p = new JPanel(new BorderLayout(10, 0));
        p.setOpaque(false);
        JLabel l = new JLabel(title);
        l.setFont(Theme.font(Font.BOLD, 13));
        l.setForeground(Theme.text());
        l.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 3, 0, 0, Theme.ACCENT), new javax.swing.border.EmptyBorder(1, 7, 1, 0)));
        p.add(l, BorderLayout.WEST);
        JSeparator sep = new JSeparator();
        sep.setForeground(Theme.border());
        JPanel sepWrap = new JPanel(new GridBagLayout());
        sepWrap.setOpaque(false);
        GridBagConstraints sc = new GridBagConstraints();
        sc.weightx = 1;
        sc.fill = GridBagConstraints.HORIZONTAL;
        sepWrap.add(sep, sc);
        p.add(sepWrap, BorderLayout.CENTER);
        addFull(p, new Insets(row == 0 ? 0 : 12, 0, 12, 0));
    }

    /** Adds an arbitrary component spanning the full width. */
    public void addFull(JComponent c) {
        addFull(c, new Insets(0, 0, 14, 0));
    }

    private void addFull(JComponent c, Insets insets) {
        if (col > 0) {
            nextRow();
        }
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.gridy = row;
        gc.gridwidth = columns;
        gc.weightx = 1;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.insets = insets;
        add(c, gc);
        nextRow();
    }

    private void nextRow() {
        col = 0;
        row++;
    }

    // ---------------------------------------------------------------- inline validation

    /**
     * Marks the field a validation message refers to. Returns false when the message is not
     * about a single field (for example a stock or business-rule error), which the dialog's
     * banner alone then reports.
     */
    public boolean showFieldError(String message) {
        clearFieldErrors();
        Entry e = match(message);
        if (e == null) {
            return false;
        }
        e.field.putClientProperty(INVALID, Boolean.TRUE);
        // Swing renders HTML wider than requested, so ask for less than the field width (as FormDialog does)
        e.error.setText(Toast.html(message, Math.max(160, (int) (e.field.getWidth() * 0.75))));
        e.error.setVisible(true);
        accessible(e.input, null, "Error: " + message);
        e.field.repaint();
        revalidate();
        e.input.requestFocusInWindow();
        if (e.input instanceof JTextComponent) {
            ((JTextComponent) e.input).selectAll();
        }
        scrollRectToVisible(javax.swing.SwingUtilities.convertRectangle(e.field.getParent(), e.field.getBounds(), this));
        return true;
    }

    public void clearFieldErrors() {
        for (Entry e : entries) {
            clear(e);
        }
    }

    /** Name of the field currently marked invalid, or null (used by the automated UI test). */
    public String invalidFieldName() {
        for (Entry e : entries) {
            if (e.error.isVisible()) {
                return e.field.getName();
            }
        }
        return null;
    }

    private static void clear(Entry e) {
        if (e.error.isVisible() || e.field.getClientProperty(INVALID) != null) {
            e.field.putClientProperty(INVALID, null);
            e.error.setVisible(false);
            e.error.setText("");
            e.field.repaint();
        }
    }

    private void clearOnEdit(Entry e) {
        DocumentListener dl = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent ev) {
                clear(e);
            }

            @Override
            public void removeUpdate(DocumentEvent ev) {
                clear(e);
            }

            @Override
            public void changedUpdate(DocumentEvent ev) {
            }
        };
        if (e.input instanceof JTextComponent) {
            ((JTextComponent) e.input).getDocument().addDocumentListener(dl);
        } else if (e.input instanceof JComboBox) {
            JComboBox<?> combo = (JComboBox<?>) e.input;
            combo.addActionListener(ev -> clear(e));
            Component ed = combo.getEditor().getEditorComponent();
            if (ed instanceof JTextComponent) {
                ((JTextComponent) ed).getDocument().addDocumentListener(dl);
            }
        }
    }

    /**
     * The field whose label (or the first two or more words of it) appears in the message;
     * the longest match wins, then the earliest in the message.
     */
    private Entry match(String message) {
        String msg = " " + normalize(message) + " ";
        Entry best = null;
        int bestLen = 0;
        int bestPos = Integer.MAX_VALUE;
        for (Entry e : entries) {
            int n = e.tokens.length;
            for (int k = n; k >= Math.min(2, n) && k >= 1; k--) {
                String phrase = " " + String.join(" ", java.util.Arrays.copyOf(e.tokens, k)) + " ";
                int pos = msg.indexOf(phrase);
                if (pos >= 0) {
                    int len = phrase.length();
                    if (len > bestLen || (len == bestLen && pos < bestPos)) {
                        best = e;
                        bestLen = len;
                        bestPos = pos;
                    }
                    break;
                }
            }
        }
        return best;
    }

    private static void accessible(JComponent c, String name, String description) {
        javax.accessibility.AccessibleContext ac = c.getAccessibleContext();
        if (ac == null) {
            return; // plain JComponents have no accessibility support
        }
        if (name != null) {
            ac.setAccessibleName(name);
        }
        if (description != null) {
            ac.setAccessibleDescription(description);
        }
    }

    private static String normalize(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
    }
}
