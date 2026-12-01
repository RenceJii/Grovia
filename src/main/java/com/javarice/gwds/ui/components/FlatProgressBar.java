package com.javarice.gwds.ui.components;

import com.javarice.gwds.ui.theme.ThemeTypography;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JComponent;

/**
 * Flat, pill-ended progress bar: a track and a fill, no gradient or shadow.
 */
public class FlatProgressBar extends JComponent {

    private final Color track;
    private final Color fill;
    private float value;

    public FlatProgressBar(Color track, Color fill) {
        this.track = track;
        this.fill = fill;
        setPreferredSize(new Dimension(120, 6));
    }

    /** 0..1 */
    public void setValue(float value) {
        this.value = Math.max(0f, Math.min(1f, value));
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        ThemeTypography.smooth(g2);
        float h = Math.min(getHeight(), 6);
        float y = (getHeight() - h) / 2f;
        g2.setColor(track);
        g2.fill(new RoundRectangle2D.Float(0, y, getWidth(), h, h, h));
        if (value > 0) {
            g2.setColor(fill);
            g2.fill(new RoundRectangle2D.Float(0, y, Math.max(h, getWidth() * value), h, h, h));
        }
        g2.dispose();
    }
}
