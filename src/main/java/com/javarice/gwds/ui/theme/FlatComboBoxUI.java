package com.javarice.gwds.ui.theme;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JTextField;
import javax.swing.ListCellRenderer;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.ComboPopup;

/**
 * Flat white combo box with a rounded border and chevron, matching the text fields.
 */
public class FlatComboBoxUI extends BasicComboBoxUI {

    /** Client property: TRUE lets each list row take its renderer's height (multi-line entries). */
    public static final String VARIABLE_ROW_HEIGHT = "grovia.variableRowHeight";
    /** Client property: an Integer minimum width for the drop-down list, when entries are wider than the box. */
    public static final String POPUP_MIN_WIDTH = "grovia.popupMinWidth";
    private static final int ROW_HEIGHT = 30;

    public static ComponentUI createUI(JComponent c) {
        return new FlatComboBoxUI();
    }

    @Override
    protected void installDefaults() {
        super.installDefaults();
        comboBox.setOpaque(false);
        comboBox.setBackground(Theme.surface());
        comboBox.setForeground(Theme.text());
        comboBox.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 6));
        comboBox.setFont(Theme.font(java.awt.Font.PLAIN, 13));
    }

    @Override
    protected void installListeners() {
        super.installListeners();
        comboBox.addFocusListener(new FocusListener() {
            @Override
            public void focusGained(FocusEvent e) {
                comboBox.repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                comboBox.repaint();
            }
        });
    }

    @Override
    protected JButton createArrowButton() {
        JButton b = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(isEnabled() ? Theme.muted() : Theme.mutedLight());
                g2.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                int cx = getWidth() / 2 - 2;
                int cy = getHeight() / 2;
                g2.drawPolyline(new int[]{cx - 4, cx, cx + 4}, new int[]{cy - 2, cy + 2, cy - 2}, 3);
                g2.dispose();
            }
        };
        b.setUI(new javax.swing.plaf.basic.BasicButtonUI());
        b.setBorder(BorderFactory.createEmptyBorder());
        b.setContentAreaFilled(false);
        b.setFocusable(false);
        b.setOpaque(false);
        b.setPreferredSize(new Dimension(28, 28));
        return b;
    }

    @Override
    protected ComboPopup createPopup() {
        BasicComboPopup popup = new BasicComboPopup(comboBox) {
            @Override
            public void show() {
                list.setFixedCellHeight(Boolean.TRUE.equals(comboBox.getClientProperty(VARIABLE_ROW_HEIGHT)) ? -1 : ROW_HEIGHT);
                list.setBackground(Theme.surface());
                list.setForeground(Theme.text());
                list.setSelectionBackground(Theme.accentTint());
                list.setSelectionForeground(Theme.text());
                setBorder(BorderFactory.createLineBorder(Theme.border()));
                super.show();
            }

            @Override
            protected Rectangle computePopupBounds(int px, int py, int pw, int ph) {
                Object min = comboBox.getClientProperty(POPUP_MIN_WIDTH);
                return super.computePopupBounds(px, py, min instanceof Integer ? Math.max(pw, (Integer) min) : pw, ph);
            }
        };
        popup.setBorder(BorderFactory.createLineBorder(Theme.border()));
        popup.getList().setSelectionBackground(Theme.accentTint());
        popup.getList().setSelectionForeground(Theme.text());
        return popup;
    }

    @Override
    protected javax.swing.ComboBoxEditor createEditor() {
        javax.swing.ComboBoxEditor editor = super.createEditor();
        if (editor.getEditorComponent() instanceof JTextField) {
            JTextField f = (JTextField) editor.getEditorComponent();
            f.setUI(new javax.swing.plaf.basic.BasicTextFieldUI());
            f.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 0));
            f.setOpaque(false);
            f.setFont(Theme.font(java.awt.Font.PLAIN, 13));
            f.setForeground(Theme.text());
            f.setCaretColor(Theme.text());
            f.setSelectionColor(Theme.accentTint());
            f.setSelectedTextColor(Theme.text());
        }
        return editor;
    }

    @Override
    public void paint(Graphics g, JComponent c) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = c.getWidth();
        int h = c.getHeight();
        boolean focused = comboBox.isFocusOwner() || (comboBox.isEditable() && comboBox.getEditor().getEditorComponent().isFocusOwner());
        g2.dispose();
        com.javarice.gwds.ui.components.ModernTextField.paintFieldBackground(g, c, focused);
        if (!comboBox.isEditable()) {
            Rectangle r = rectangleForCurrentValue();
            paintCurrentValue(g, r, false);
        }
    }

    @Override
    public void paintCurrentValue(Graphics g, Rectangle bounds, boolean hasFocus) {
        @SuppressWarnings("unchecked")
        ListCellRenderer<Object> renderer = (ListCellRenderer<Object>) comboBox.getRenderer();
        java.awt.Component comp = renderer.getListCellRendererComponent(listBox, comboBox.getSelectedItem(), -1, false, false);
        comp.setFont(comboBox.getFont());
        comp.setForeground(comboBox.isEnabled() ? Theme.text() : Theme.muted());
        comp.setBackground(Theme.surface());
        if (comp instanceof JComponent) {
            ((JComponent) comp).setOpaque(false);
        }
        currentValuePane.paintComponent(g, comp, comboBox, bounds.x, bounds.y, bounds.width, bounds.height, false);
    }

    @Override
    public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) {
        // background is painted by paint()
    }

    @Override
    protected Insets getInsets() {
        return new Insets(4, 12, 4, 6);
    }
}
