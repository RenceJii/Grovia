package com.javarice.gwds.ui.components;

import com.javarice.gwds.ui.theme.ThemeTypography;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JComponent;

/**
 * Small vertical bar chart on one shared baseline, with optional labels under the bars. The
 * peak bar is drawn in the highlight colour.
 */
public class Sparkline extends JComponent {

    private final Color bar;
    private final Color highlight;
    private final Color labelColor;
    private int[] values = new int[0];
    private String[] labels = new String[0];

    public Sparkline(Color bar, Color highlight, Color labelColor) {
        this.bar = bar;
        this.highlight = highlight;
        this.labelColor = labelColor;
        setPreferredSize(new Dimension(160, 64));
        setFont(ThemeTypography.sans(Font.PLAIN, 10));
    }

    public void setData(int[] values, String[] labels) {
        this.values = values.clone();
        this.labels = labels == null ? new String[0] : labels.clone();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < this.values.length; i++) {
            sb.append(i < this.labels.length ? this.labels[i] : String.valueOf(i + 1)).append(' ').append(this.values[i]).append(", ");
        }
        setToolTipText(sb.length() > 2 ? sb.substring(0, sb.length() - 2) : null);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        if (values.length == 0) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        ThemeTypography.smooth(g2);
        g2.setFont(getFont());
        FontMetrics fm = g2.getFontMetrics();
        int labelH = labels.length > 0 ? fm.getHeight() + 2 : 0;
        int baseline = getHeight() - labelH;
        int max = 1;
        int peak = 0;
        for (int i = 0; i < values.length; i++) {
            max = Math.max(max, values[i]);
            if (values[i] >= values[peak]) {
                peak = i; // ties go to the most recent day
            }
        }
        float slot = getWidth() / (float) values.length;
        float bw = Math.min(14f, slot * 0.55f);
        for (int i = 0; i < values.length; i++) {
            float bh = Math.max(3f, (baseline - 2) * values[i] / (float) max);
            float x = slot * i + (slot - bw) / 2f;
            g2.setColor(i == peak ? highlight : bar);
            g2.fill(new RoundRectangle2D.Float(x, baseline - bh, bw, bh, 4, 4));
            if (i < labels.length) {
                g2.setColor(labelColor);
                String l = labels[i];
                g2.drawString(l, x + (bw - fm.stringWidth(l)) / 2f, getHeight() - fm.getDescent());
            }
        }
        g2.dispose();
    }
}
