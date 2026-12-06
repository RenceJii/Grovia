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
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import javax.accessibility.Accessible;
import javax.accessibility.AccessibleContext;
import javax.swing.JComponent;

/**
 * Status badge: "● Delivered" on a light tint of the status colour with a 1px border. The
 * colour comes from {@link Theme#statusColor(String)}; the text is a darker shade so it stays
 * readable (over 4.5:1) on the tint. Also the cell renderer for status columns.
 */
public class StatusBadge extends JComponent implements Accessible {

    private String text = "";
    private Color color = Theme.NEUTRAL;
    private Color background;
    private boolean onDark;

    public StatusBadge() {
        setFont(Theme.font(Font.BOLD, 11));
    }

    public StatusBadge(String text) {
        this();
        setText(text);
    }

    public final void setText(String text) {
        this.text = text == null ? "" : text;
        this.color = Theme.statusColor(this.text);
        getAccessibleContext().setAccessibleName(this.text);
        repaint();
    }

    public String getText() {
        return text;
    }

    /** Row colour behind the badge when used as a table cell renderer. */
    public void setRowBackground(Color background) {
        this.background = background;
    }

    /** Badge drawn on a dark surface (showcase panel): brighter tint and text. */
    public void setOnDark(boolean onDark) {
        this.onDark = onDark;
        repaint();
    }

    @Override
    public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJComponent() {
            };
        }
        return accessibleContext;
    }

    @Override
    public Dimension getPreferredSize() {
        if (text.isEmpty()) {
            return new Dimension(0, 0);
        }
        FontMetrics fm = getFontMetrics(getFont());
        return new Dimension(fm.stringWidth(text) + 30, fm.getHeight() + 8);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        ThemeTypography.smooth(g2);
        if (background != null) {
            g2.setColor(background);
            g2.fillRect(0, 0, getWidth(), getHeight());
        }
        if (!text.isEmpty()) {
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            int bw = fm.stringWidth(text) + 26;
            int bh = fm.getHeight() + 4;
            int x = background != null ? 12 : 0;
            int y = (getHeight() - bh) / 2;
            RoundRectangle2D shape = new RoundRectangle2D.Float(x + 0.5f, y + 0.5f, bw - 1, bh - 1, bh, bh);
            boolean darkSurface = onDark || Theme.isDark();
            Color tint = darkSurface ? ThemePalette.withAlpha(color, 55) : ThemePalette.blend(Color.WHITE, color, 0.10f);
            Color edge = darkSurface ? ThemePalette.withAlpha(color, 130) : ThemePalette.blend(Color.WHITE, color, 0.35f);
            Color ink = darkSurface ? ThemePalette.blend(color, Color.WHITE, 0.72f) : Theme.statusTextColor(color);
            g2.setColor(tint);
            g2.fill(shape);
            g2.setColor(edge);
            g2.setStroke(new BasicStroke(1f));
            g2.draw(shape);
            g2.setColor(darkSurface ? ThemePalette.blend(color, Color.WHITE, 0.4f) : color);
            g2.fill(new Ellipse2D.Float(x + 9, y + bh / 2f - 3, 6, 6));
            g2.setColor(ink);
            g2.drawString(text, x + 19, y + (bh - fm.getHeight()) / 2 + fm.getAscent());
        }
        g2.dispose();
    }
}
