package com.javarice.gwds.ui.components;

import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.ui.theme.ThemePalette;
import com.javarice.gwds.ui.theme.ThemeTypography;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JComponent;
import javax.swing.JTextField;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicTextFieldUI;
import javax.swing.text.JTextComponent;

/**
 * GROVIA input field: white, 1px slate border that eases to cobalt on focus (150 ms),
 * red when FormPanel marks it invalid, and an optional placeholder shown while empty.
 * {@link #paintFieldBackground} is shared by the search box, text areas, dropdowns and
 * {@link ModernPasswordField}.
 */
public class ModernTextField extends JTextField {

    public static final int ARC = Theme.ARC_CONTROL;
    /** Client property holding the animated focus amount (Float 0..1) on the painted component. */
    static final String FOCUS_AMOUNT = "grovia.focusAmount";
    /** Optional client property overriding the focus border color on a specific field. */
    public static final String FOCUS_COLOR = "grovia.focusColor";

    private String placeholder;

    public ModernTextField(String text) {
        super(text == null ? "" : text, 18);
        setUI(new BasicTextFieldUI());
        style(this);
        setBorder(new EmptyBorder(9, 12, 9, 12));
        setPreferredSize(new Dimension(200, 38));
    }

    /** Grey hint shown while the field is empty. */
    public void setPlaceholder(String placeholder) {
        this.placeholder = placeholder;
        repaint();
    }

    /** Shared look for text components: font, colours and the animated focus border. */
    static void style(JTextComponent c) {
        c.setOpaque(false);
        c.setFont(Theme.font(Font.PLAIN, 13));
        c.setForeground(Theme.text());
        c.setCaretColor(Theme.text());
        c.setSelectionColor(Theme.accentTint());
        c.setSelectedTextColor(Theme.text());
        c.setDisabledTextColor(Theme.mutedLight());
        c.putClientProperty(FOCUS_AMOUNT, 0f);
        animateFocus(c);
    }

    /** Eases the host's border between rest and focus colours when c gains or loses focus. */
    static void animateFocus(JComponent c) {
        Timer t = new Timer(15, null);
        t.addActionListener(e -> {
            if (!c.isDisplayable()) {
                t.stop();
                return;
            }
            JComponent host = host(c);
            float target = c.isFocusOwner() ? 1f : 0f;
            float now = amount(host, 1f - target);
            now += (target - now) * 0.25f;
            if (Math.abs(target - now) < 0.02f) {
                now = target;
                t.stop();
            }
            host.putClientProperty(FOCUS_AMOUNT, now);
            host.repaint();
        });
        c.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                if (c.isDisplayable()) {
                    t.restart();
                }
            }

            @Override
            public void focusLost(FocusEvent e) {
                if (c.isDisplayable()) {
                    t.restart();
                } else {
                    t.stop();
                }
            }
        });
        c.addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.DISPLAYABILITY_CHANGED) != 0 && !c.isDisplayable()) {
                t.stop();
            }
        });
    }

    /** A text area's visible frame is drawn by its scroll pane. */
    private static JComponent host(JComponent c) {
        java.awt.Container sp = javax.swing.SwingUtilities.getAncestorOfClass(javax.swing.JScrollPane.class, c);
        return sp instanceof JComponent ? (JComponent) sp : c;
    }

    private static float amount(JComponent host, float fallback) {
        Object v = host.getClientProperty(FOCUS_AMOUNT);
        return v instanceof Float ? (Float) v : fallback;
    }

    @Override
    protected void paintComponent(Graphics g) {
        paintFieldBackground(g, this, isFocusOwner());
        super.paintComponent(g);
        paintPlaceholder(g, this, placeholder);
    }

    static void paintPlaceholder(Graphics g, JTextComponent c, String placeholder) {
        if (placeholder == null || c.getDocument().getLength() > 0) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        ThemeTypography.smooth(g2);
        g2.setFont(c.getFont());
        g2.setColor(Theme.placeholder());
        FontMetrics fm = g2.getFontMetrics();
        Insets in = c.getInsets();
        g2.drawString(placeholder, in.left + 2, (c.getHeight() - fm.getHeight()) / 2 + fm.getAscent());
        g2.dispose();
    }

    /** White rounded field with a 1px border: slate at rest, cobalt on focus, red when invalid. */
    public static void paintFieldBackground(Graphics g, JComponent c, boolean focused) {
        Graphics2D g2 = (Graphics2D) g.create();
        ThemeTypography.smooth(g2);
        float w = c.getWidth() - 1f;
        float h = c.getHeight() - 1f;
        boolean enabled = c.isEnabled();
        boolean invalid = enabled && Boolean.TRUE.equals(c.getClientProperty(FormPanel.INVALID));
        float f = enabled ? amount(c, focused ? 1f : 0f) : 0f;
        Object customFocus = c.getClientProperty(FOCUS_COLOR);
        Color focusColor = customFocus instanceof Color ? (Color) customFocus : Theme.focus();
        RoundRectangle2D shape = new RoundRectangle2D.Float(0.5f, 0.5f, w, h, ARC, ARC);
        g2.setColor(enabled
                ? (Theme.isDark() ? new Color(10, 17, 32, 220) : new Color(255, 255, 255, 240))
                : Theme.surfaceAlt());
        g2.fill(shape);
        g2.setColor(invalid ? Theme.DANGER : ThemePalette.blend(Theme.border(), focusColor, f));
        g2.setStroke(new BasicStroke(invalid ? 1.5f : 1f + 0.5f * f));
        g2.draw(shape);
        g2.dispose();
    }
}
