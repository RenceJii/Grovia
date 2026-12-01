package com.javarice.gwds.ui.components;

import com.javarice.gwds.ui.theme.Theme;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicTextFieldUI;

/**
 * Rounded text field with a magnifier icon and placeholder text.
 */
public class SearchField extends JTextField {

    private final String placeholder;

    public SearchField(String placeholder) {
        this.placeholder = placeholder;
        setUI(new BasicTextFieldUI());
        setOpaque(false);
        setFont(Theme.font(Font.PLAIN, 13));
        setForeground(Theme.TEXT);
        setCaretColor(Theme.TEXT);
        setSelectionColor(Theme.PRIMARY_LIGHT);
        setSelectedTextColor(Theme.TEXT);
        setBorder(new EmptyBorder(9, 34, 9, 12));
        setPreferredSize(new Dimension(260, 38));
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                repaint();
            }
        });
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth();
        int h = getHeight();
        ModernTextField.paintFieldBackground(g2, this, isFocusOwner());
        // magnifier
        g2.setColor(Theme.MUTED);
        g2.setStroke(new BasicStroke(1.6f));
        int cy = h / 2 - 1;
        Glyphs.of("search", isFocusOwner() ? Theme.FOCUS : Theme.MUTED, 16).paintIcon(this, g2, 12, cy - 7);
        if (getText().isEmpty() && !isFocusOwner()) {
            g2.setFont(getFont());
            g2.setColor(Theme.PLACEHOLDER);
            int ty = (h - g2.getFontMetrics().getHeight()) / 2 + g2.getFontMetrics().getAscent();
            g2.drawString(placeholder, getInsets().left, ty);
        }
        g2.dispose();
        super.paintComponent(g);
    }
}
