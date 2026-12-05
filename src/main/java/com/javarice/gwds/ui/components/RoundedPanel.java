package com.javarice.gwds.ui.components;

import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.ui.theme.ThemePalette;
import com.javarice.gwds.ui.theme.ThemeTypography;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;

/**
 * Rounded surface with a crisp 1px border and no shadow. Fill, border colour and corner arc are
 * configurable, so the same class draws white cards on the canvas and translucent cards on the
 * dark showcase panel.
 */
public class RoundedPanel extends JPanel {

    private Color fill;
    private Color borderColor;
    private Color accentBarColor;
    private final int arc;

    public RoundedPanel(LayoutManager layout, Color fill, Color borderColor, int arc, int padding) {
        super(layout);
        this.fill = fill;
        this.borderColor = borderColor;
        this.arc = arc;
        setOpaque(false);
        setBorder(new EmptyBorder(padding, padding, padding, padding));
    }

    /** Translucent card for the dark Deep Slate Navy showcase. */
    public static RoundedPanel glass(LayoutManager layout, int padding) {
        return new RoundedPanel(layout, ThemePalette.GLASS_FILL, ThemePalette.GLASS_BORDER, Theme.ARC_CARD, padding);
    }

    protected Color currentFill() {
        return fill;
    }

    protected Color currentBorderColor() {
        return borderColor;
    }

    public void setFill(Color fill) {
        this.fill = fill;
        repaint();
    }

    public void setBorderColor(Color borderColor) {
        this.borderColor = borderColor;
        repaint();
    }

    /** Optional 3 px top accent strip clipped to this panel's rounded shape. */
    public void setAccentBar(Color accentBarColor) {
        this.accentBarColor = accentBarColor;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        ThemeTypography.smooth(g2);
        float w = getWidth() - 1f;
        float h = getHeight() - 1f;
        RoundRectangle2D shape = new RoundRectangle2D.Float(0.5f, 0.5f, w, h, arc, arc);
        Color activeFill = currentFill();
        Color activeBorder = currentBorderColor();
        if (activeFill != null) {
            g2.setColor(activeFill);
            g2.fill(shape);
        }
        if (accentBarColor != null) {
            java.awt.Shape oldClip = g2.getClip();
            g2.clip(shape);
            g2.setColor(accentBarColor);
            g2.fillRect(0, 0, getWidth(), 3);
            g2.setClip(oldClip);
        }
        if (activeBorder != null) {
            g2.setColor(activeBorder);
            g2.setStroke(new BasicStroke(1f));
            g2.draw(shape);
        }
        g2.dispose();
        super.paintComponent(g);
    }
}
