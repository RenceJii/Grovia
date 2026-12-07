package com.javarice.gwds.ui.components;

import com.javarice.gwds.ui.theme.Theme;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleFunction;
import javax.swing.JComponent;
import javax.swing.ToolTipManager;

/**
 * Single-series bar chart (vertical or horizontal) drawn with Java2D: one colour, rounded
 * data ends anchored to the baseline, recessive gridlines, labels only on the latest and
 * largest bars, and a tooltip with the exact value on hover.
 */
public class BarChart extends JComponent {

    private final boolean horizontal;
    private final DoubleFunction<String> format;
    private Map<String, Double> data = new LinkedHashMap<>();
    private final List<Rectangle> hit = new ArrayList<>();
    private int hover = -1;
    private double grow = 1.0;
    private long growStartMs;
    private javax.swing.Timer growTimer;

    public BarChart(boolean horizontal, DoubleFunction<String> format) {
        this.horizontal = horizontal;
        this.format = format;
        setOpaque(false);
        setPreferredSize(new Dimension(300, 220));
        ToolTipManager.sharedInstance().registerComponent(this);
        addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int h = indexAt(e.getX(), e.getY());
                if (h != hover) {
                    hover = h;
                    repaint();
                }
            }
        });
        addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseExited(MouseEvent e) {
                hover = -1;
                repaint();
            }
        });
    }

    public void setData(Map<String, Double> data) {
        Map<String, Double> next = new LinkedHashMap<>(data);
        boolean changed = !this.data.equals(next);
        this.data = next;
        if (changed && isShowing()) {
            startGrowAnimation();
        } else {
            stopGrowTimer();
            grow = 1.0;
            repaint();
        }
    }

    private void startGrowAnimation() {
        stopGrowTimer();
        grow = 0.08;
        growStartMs = System.currentTimeMillis();
        growTimer = new javax.swing.Timer(16, e -> {
            double t = Math.min(1.0, (System.currentTimeMillis() - growStartMs) / 200.0);
            grow = 1.0 - Math.pow(1.0 - t, 3.0);
            repaint();
            if (t >= 1.0) {
                stopGrowTimer();
                grow = 1.0;
            }
        });
        growTimer.setCoalesce(true);
        growTimer.start();
    }

    private void stopGrowTimer() {
        if (growTimer != null) {
            growTimer.stop();
            growTimer = null;
        }
    }

    @Override
    public void removeNotify() {
        stopGrowTimer();
        super.removeNotify();
    }

    private int indexAt(int x, int y) {
        for (int i = 0; i < hit.size(); i++) {
            if (hit.get(i).contains(x, y)) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        int i = indexAt(e.getX(), e.getY());
        if (i < 0) {
            return null;
        }
        String key = new ArrayList<>(data.keySet()).get(i);
        return "<html><b>" + key + "</b><br>" + format.apply(data.get(key)) + "</html>";
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        hit.clear();
        List<String> keys = new ArrayList<>(data.keySet());
        double max = 0;
        int maxIndex = -1;
        for (int i = 0; i < keys.size(); i++) {
            if (data.get(keys.get(i)) > max) {
                max = data.get(keys.get(i));
                maxIndex = i;
            }
        }
        g2.setFont(Theme.font(Font.PLAIN, 11));
        FontMetrics fm = g2.getFontMetrics();
        if (keys.isEmpty() || max <= 0) {
            g2.setColor(Theme.muted());
            String msg = "No data yet";
            g2.drawString(msg, (getWidth() - fm.stringWidth(msg)) / 2, getHeight() / 2);
            g2.dispose();
            return;
        }
        double niceMax = niceCeiling(max);
        if (horizontal) {
            paintHorizontal(g2, keys, niceMax, maxIndex, fm);
        } else {
            paintVertical(g2, keys, niceMax, maxIndex, fm);
        }
        g2.dispose();
    }

    private void paintVertical(Graphics2D g2, List<String> keys, double niceMax, int maxIndex, FontMetrics fm) {
        int left = 54;
        int top = 22;
        int bottom = getHeight() - 26;
        int right = getWidth() - 8;
        int plotH = bottom - top;
        for (int i = 0; i <= 3; i++) {
            int y = bottom - plotH * i / 3;
            g2.setColor(i == 0 ? Theme.border() : Theme.chartGrid());
            g2.drawLine(left, y, right, y);
            g2.setColor(Theme.muted());
            String label = shortMoney(niceMax * i / 3);
            g2.drawString(label, left - 8 - fm.stringWidth(label), y + fm.getAscent() / 2 - 1);
        }
        int n = keys.size();
        double slot = (double) (right - left) / n;
        int barW = (int) Math.max(6, Math.min(44, slot * 0.56));
        int maxLblW = 0;
        for (String key : keys) {
            maxLblW = Math.max(maxLblW, fm.stringWidth(key));
        }
        int labelStep = Math.max(1, (int) Math.ceil((maxLblW + 8.0) / Math.max(1.0, slot)));
        for (int i = 0; i < n; i++) {
            double v = data.get(keys.get(i));
            int h = (int) Math.round(plotH * v * grow / niceMax);
            int x = (int) Math.round(left + slot * i + (slot - barW) / 2);
            boolean isHover = i == hover;
            boolean isPeak = i == maxIndex;
            Color barTop = isHover ? com.javarice.gwds.ui.theme.ThemePalette.GOLD_TOP_HOVER
                    : isPeak ? com.javarice.gwds.ui.theme.ThemePalette.GOLD_TOP_HOVER
                    : (Theme.isDark() ? com.javarice.gwds.ui.theme.ThemePalette.COBALT_LIGHT : com.javarice.gwds.ui.theme.ThemePalette.COBALT);
            Color barBot = isHover ? Theme.CHAMPAGNE
                    : isPeak ? Theme.ACCENT_HOVER
                    : (Theme.isDark() ? com.javarice.gwds.ui.theme.ThemePalette.COBALT : com.javarice.gwds.ui.theme.ThemePalette.COBALT_SLATE);
            java.awt.Composite oldComp = g2.getComposite();
            if (hover >= 0 && !isHover) {
                g2.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, 0.42f));
            }
            if (h > 0) {
                g2.setPaint(new java.awt.GradientPaint(x, bottom - h, barTop, x, bottom, barBot));
                java.awt.Shape shape = roundedEnd(x, bottom - h, barW, h, true);
                g2.fill(shape);
                if (isHover) {
                    g2.setColor(Theme.ACCENT);
                    g2.draw(shape);
                }
            }
            g2.setComposite(oldComp);
            hit.add(new Rectangle((int) (left + slot * i), top, (int) slot, plotH + 4));
            if (i % labelStep == 0 || i == n - 1) {
                g2.setColor(isHover ? Theme.text() : Theme.muted());
                g2.setFont(Theme.font(isHover ? Font.BOLD : Font.PLAIN, 11));
                String k = keys.get(i);
                g2.drawString(k, (int) (left + slot * i + (slot - fm.stringWidth(k)) / 2), bottom + fm.getAscent() + 6);
                g2.setFont(Theme.font(Font.PLAIN, 11));
            }
            boolean showVal = isHover || (hover < 0 && (isPeak || i == n - 1));
            if (showVal && v > 0) {
                g2.setColor(Theme.text());
                g2.setFont(Theme.font(Font.BOLD, 11));
                String lbl = shortMoney(v);
                g2.drawString(lbl, x + (barW - g2.getFontMetrics().stringWidth(lbl)) / 2, bottom - h - 6);
                g2.setFont(Theme.font(Font.PLAIN, 11));
            }
        }
    }

    private void paintHorizontal(Graphics2D g2, List<String> keys, double niceMax, int maxIndex, FontMetrics fm) {
        int labelW = 0;
        for (String k : keys) {
            labelW = Math.max(labelW, fm.stringWidth(k));
        }
        int left = Math.min(labelW + 14, getWidth() / 3);
        int right = getWidth() - 64;
        int top = 6;
        int n = keys.size();
        double slot = (double) (getHeight() - top - 4) / n;
        int barH = (int) Math.max(8, Math.min(22, slot * 0.6));
        g2.setColor(Theme.border());
        g2.drawLine(left, top, left, getHeight() - 4);
        for (int i = 0; i < n; i++) {
            double v = data.get(keys.get(i));
            int w = (int) Math.round((right - left) * v * grow / niceMax);
            int y = (int) Math.round(top + slot * i + (slot - barH) / 2);
            boolean isHover = i == hover;
            boolean isPeak = i == maxIndex;
            g2.setColor(isHover ? Theme.text() : Theme.muted());
            g2.setFont(Theme.font(isHover ? Font.BOLD : Font.PLAIN, 11));
            String k = fitLabel(keys.get(i), fm, Math.max(30, left - 14));
            g2.drawString(k, Math.max(4, left - 10 - g2.getFontMetrics().stringWidth(k)), y + barH / 2 + fm.getAscent() / 2 - 1);
            g2.setFont(Theme.font(Font.PLAIN, 11));
            Color barTop = isHover ? com.javarice.gwds.ui.theme.ThemePalette.GOLD_TOP_HOVER
                    : isPeak ? com.javarice.gwds.ui.theme.ThemePalette.GOLD_TOP_HOVER
                    : (Theme.isDark() ? com.javarice.gwds.ui.theme.ThemePalette.COBALT_LIGHT : com.javarice.gwds.ui.theme.ThemePalette.COBALT);
            Color barBot = isHover ? Theme.CHAMPAGNE
                    : isPeak ? Theme.ACCENT_HOVER
                    : (Theme.isDark() ? com.javarice.gwds.ui.theme.ThemePalette.COBALT : com.javarice.gwds.ui.theme.ThemePalette.COBALT_SLATE);
            java.awt.Composite oldComp = g2.getComposite();
            if (hover >= 0 && !isHover) {
                g2.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, 0.42f));
            }
            if (w > 0) {
                g2.setPaint(new java.awt.GradientPaint(left + 1, y, barBot, left + 1 + w, y, barTop));
                java.awt.Shape shape = roundedEnd(left + 1, y, w, barH, false);
                g2.fill(shape);
                if (isHover) {
                    g2.setColor(Theme.ACCENT);
                    g2.draw(shape);
                }
            }
            hit.add(new Rectangle(0, (int) (top + slot * i), getWidth(), (int) slot));
            g2.setColor(Theme.text());
            g2.setFont(Theme.font(isHover || isPeak ? Font.BOLD : Font.PLAIN, 11));
            g2.drawString(shortMoney(v), left + w + 8, y + barH / 2 + fm.getAscent() / 2 - 1);
            g2.setComposite(oldComp);
            g2.setFont(Theme.font(Font.PLAIN, 11));
        }
    }

    private static String fitLabel(String text, FontMetrics fm, int maxWidth) {
        if (text == null || fm.stringWidth(text) <= maxWidth) {
            return text == null ? "" : text;
        }
        String ellipsis = "…";
        int end = text.length();
        while (end > 1 && fm.stringWidth(text.substring(0, end) + ellipsis) > maxWidth) {
            end--;
        }
        return text.substring(0, end) + ellipsis;
    }

    /** Bar with a 4px rounded data end and a square end on the baseline. */
    private static Area roundedEnd(int x, int y, int w, int h, boolean vertical) {
        Area a = new Area(new RoundRectangle2D.Float(x, y, w, h, 8, 8));
        if (vertical) {
            a.add(new Area(new Rectangle2D.Float(x, y + Math.min(h, 4), w, h - Math.min(h, 4))));
        } else {
            a.add(new Area(new Rectangle2D.Float(x, y, w - Math.min(w, 4), h)));
        }
        return a;
    }

    private static double niceCeiling(double v) {
        double mag = Math.pow(10, Math.floor(Math.log10(v)));
        for (double m : new double[]{1, 1.5, 2, 3, 4, 5, 6, 8, 10}) {
            if (m * mag >= v) {
                return m * mag;
            }
        }
        return 10 * mag;
    }

    private static String shortMoney(double v) {
        if (v >= 1_000_000) {
            return String.format("₱%.1fM", v / 1_000_000);
        }
        if (v >= 1000) {
            return String.format("₱%.1fk", v / 1000).replace(".0k", "k");
        }
        return String.format("₱%.0f", v);
    }
}
