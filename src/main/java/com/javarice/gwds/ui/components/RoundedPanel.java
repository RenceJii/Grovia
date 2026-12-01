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
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;

/**
 * Rounded surface with a crisp 1px border and no shadow. Fill, border colour and corner arc are
 * configurable, so the same class draws white cards on the canvas and translucent cards on the
 * dark showcase panel. Optional hover feedback darkens the border; use it only on surfaces that
 * respond to a click.
 */
public class RoundedPanel extends JPanel {

    private Color fill;
    private Color borderColor;
    private Color hoverBorderColor = Theme.BORDER_HOVER;
    private int arc;
    private float hover;
    private Timer hoverTimer;

    public RoundedPanel(LayoutManager layout, Color fill, Color borderColor, int arc, int padding) {
        super(layout);
        this.fill = fill;
        this.borderColor = borderColor;
        this.arc = arc;
        setOpaque(false);
        setBorder(new EmptyBorder(padding, padding, padding, padding));
    }

    /** White card with a light border: the default surface on the canvas. */
    public static RoundedPanel card(LayoutManager layout, int padding) {
        return new RoundedPanel(layout, Theme.SURFACE, Theme.BORDER, Theme.ARC_CARD, padding);
    }

    /** Translucent card for the dark Deep Slate Navy showcase. */
    public static RoundedPanel glass(LayoutManager layout, int padding) {
        return new RoundedPanel(layout, ThemePalette.GLASS_FILL, ThemePalette.GLASS_BORDER, Theme.ARC_CARD, padding);
    }

    public void setFill(Color fill) {
        this.fill = fill;
        repaint();
    }

    /** Border colour; null draws no border. */
    public void setBorderColor(Color borderColor) {
        this.borderColor = borderColor;
        repaint();
    }

    public void setArc(int arc) {
        this.arc = arc;
        repaint();
    }

    /** Border darkens while the pointer is over the panel (150 ms ease). */
    public void setHoverBorder(Color hoverBorderColor) {
        this.hoverBorderColor = hoverBorderColor;
        if (hoverTimer != null) {
            return;
        }
        boolean[] inside = new boolean[1];
        hoverTimer = new Timer(15, e -> {
            float target = inside[0] ? 1f : 0f;
            hover += (target - hover) * 0.3f;
            if (Math.abs(target - hover) < 0.02f) {
                hover = target;
                ((Timer) e.getSource()).stop();
            }
            repaint();
        });
        addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseEntered(java.awt.event.MouseEvent e) {
                inside[0] = true;
                hoverTimer.start();
            }

            @Override
            public void mouseExited(java.awt.event.MouseEvent e) {
                inside[0] = getMousePosition(true) != null;
                hoverTimer.start();
            }
        });
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        ThemeTypography.smooth(g2);
        float w = getWidth() - 1f;
        float h = getHeight() - 1f;
        RoundRectangle2D shape = new RoundRectangle2D.Float(0.5f, 0.5f, w, h, arc, arc);
        if (fill != null) {
            g2.setColor(fill);
            g2.fill(shape);
        }
        if (borderColor != null) {
            g2.setColor(hover > 0 ? ThemePalette.blend(borderColor, hoverBorderColor, hover) : borderColor);
            g2.setStroke(new BasicStroke(1f));
            g2.draw(shape);
        }
        g2.dispose();
        super.paintComponent(g);
    }
}
