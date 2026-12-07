package com.javarice.gwds.ui.components;

import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.ui.theme.ThemePalette;
import com.javarice.gwds.ui.theme.ThemeTypography;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.Shape;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;

/**
 * Frosted glass / rounded surface with specular top rim highlight, luminous perimeter border,
 * and optional glowing accent bar. Subclasses ({@link Card}) render adaptive Light/Dark glassmorphism.
 */
public class RoundedPanel extends JPanel {

    private Color fill;
    private Color borderColor;
    private Color accentBarColor;
    private java.util.function.Supplier<Color> accentBarSupplier;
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

    protected boolean glassEffect() {
        return false;
    }

    public void setFill(Color fill) {
        this.fill = fill;
        repaint();
    }

    public void setBorderColor(Color borderColor) {
        this.borderColor = borderColor;
        repaint();
    }

    /** Optional 3 px glowing top accent strip clipped to this panel's rounded shape. */
    public void setAccentBar(Color accentBarColor) {
        this.accentBarColor = accentBarColor;
        this.accentBarSupplier = null;
        repaint();
    }

    /** Dynamic theme-aware accent bar resolved on every paint (auto-adapts on Dark/Light toggle). */
    public void setAccentBar(java.util.function.Supplier<Color> accentBarSupplier) {
        this.accentBarSupplier = accentBarSupplier;
        this.accentBarColor = null;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        ThemeTypography.smooth(g2);
        int width = getWidth();
        int height = getHeight();
        float w = width - 1f;
        float h = height - 1f;
        RoundRectangle2D shape = new RoundRectangle2D.Float(0.5f, 0.5f, w, h, arc, arc);

        boolean glass = glassEffect();
        Color activeFill = currentFill();
        Color activeBorder = currentBorderColor();

        if (glass) {
            boolean dark = Theme.isDark();
            Color topFill = activeFill != null ? ThemePalette.withAlpha(activeFill, dark ? 212 : 242)
                    : ThemePalette.withAlpha(dark ? ThemePalette.DARK_SURFACE_ELEVATED : ThemePalette.WHITE, dark ? 216 : 246);
            Color botFill = activeFill != null ? ThemePalette.withAlpha(activeFill, dark ? 236 : 248)
                    : ThemePalette.withAlpha(dark ? ThemePalette.DARK_SURFACE : ThemePalette.STONE, dark ? 236 : 246);
            g2.setPaint(new GradientPaint(0f, 0f, topFill, 0f, height, botFill));
            g2.fill(shape);

            // Subtle architectural top specular refraction
            Shape oldClip = g2.getClip();
            g2.clip(shape);
            g2.setPaint(new GradientPaint(0f, 0f,
                    ThemePalette.withAlpha(ThemePalette.WHITE, dark ? 18 : 140),
                    0f, Math.min(28f, height * 0.20f),
                    ThemePalette.withAlpha(ThemePalette.WHITE, 0)));
            g2.fillRect(0, 0, width, Math.min(28, Math.max(10, height / 5)));
            g2.setClip(oldClip);
        } else if (activeFill != null) {
            g2.setColor(activeFill);
            g2.fill(shape);
        }

        Color activeAccent = accentBarSupplier != null ? accentBarSupplier.get()
                : (accentBarColor == null ? null
                : (Theme.isDark() ? Theme.mapColor(accentBarColor, Theme.Mode.LIGHT, Theme.Mode.DARK) : accentBarColor));
        if (activeAccent != null) {
            Shape oldClip = g2.getClip();
            g2.clip(shape);
            // Soft ambient halo beneath the brushed accent inlay
            g2.setPaint(new GradientPaint(0f, 0f,
                    ThemePalette.withAlpha(activeAccent, Theme.isDark() ? 30 : 18),
                    0f, 18f,
                    ThemePalette.withAlpha(activeAccent, 0)));
            g2.fillRect(0, 0, width, 18);
            // Crisp 2px brushed metallic inlay strip
            g2.setPaint(new GradientPaint(0f, 0f, activeAccent,
                    width, 0f, ThemePalette.blend(activeAccent, Theme.CHAMPAGNE, 0.35f)));
            g2.fillRect(0, 0, width, 2);
            g2.setClip(oldClip);
        }

        if (glass) {
            boolean dark = Theme.isDark();
            Color topEdge = dark ? ThemePalette.withAlpha(ThemePalette.WHITE, 34) : ThemePalette.WHITE;
            Color botEdge = activeBorder != null ? activeBorder : Theme.border();
            g2.setPaint(new GradientPaint(0f, 0f, topEdge, 0f, height, botEdge));
            g2.setStroke(new BasicStroke(1f));
            g2.draw(shape);
        } else if (activeBorder != null) {
            g2.setColor(activeBorder);
            g2.setStroke(new BasicStroke(1f));
            g2.draw(shape);
        }

        g2.dispose();
        super.paintComponent(g);
    }
}
