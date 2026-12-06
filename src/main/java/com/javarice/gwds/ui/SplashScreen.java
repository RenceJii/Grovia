package com.javarice.gwds.ui;

import com.javarice.gwds.ui.components.Brand;
import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.ui.theme.ThemePalette;
import com.javarice.gwds.ui.theme.ThemeTypography;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import javax.swing.JComponent;
import javax.swing.JWindow;
import javax.swing.Timer;

/**
 * Start-up screen showing the official GROVIA emblem with an editorial midnight-sapphire canvas,
 * champagne-gold accent rule, and smooth gradient progress bar while MySQL loads.
 */
public class SplashScreen extends JWindow {

    private static final int W = 640;
    private static final int H = 420;
    private static final int ARC = 28;
    private static final Color GRID_LINE = new Color(255, 255, 255, 7);

    private float progress;
    private String status;
    private final Timer timer;
    private Timer closeTimer;
    private boolean disposed;

    public SplashScreen() {
        setSize(W, H);
        setLocationRelativeTo(null);
        setIconImages(Brand.windowIcons());
        try {
            setShape(new RoundRectangle2D.Float(0, 0, W, H, ARC, ARC));
        } catch (UnsupportedOperationException ignored) {
            // square corners on systems without shaped windows
        }
        setContentPane(new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                paintSplash((Graphics2D) g);
            }
        });
        timer = new Timer(16, e -> {
            progress = Math.min(0.9f, progress + 0.012f); // the last 10% waits for loading to finish
            repaint();
        });
    }

    public void start() {
        setVisible(true);
        timer.start();
    }

    /** Shows what start-up is doing (for example "Starting MySQL from XAMPP…") under the bar. */
    public void setStatus(String text) {
        status = text;
        repaint();
    }

    /** Completes the bar, then closes the window. */
    public void finish(Runnable after) {
        if (disposed) {
            return;
        }
        progress = 1f;
        timer.stop();
        repaint();
        closeTimer = new Timer(220, e -> {
            if (disposed) {
                return;
            }
            dispose();
            after.run();
        });
        closeTimer.setRepeats(false);
        closeTimer.start();
    }

    @Override
    public void dispose() {
        disposed = true;
        timer.stop();
        if (closeTimer != null) {
            closeTimer.stop();
        }
        super.dispose();
    }

    private void paintSplash(Graphics2D g2) {
        ThemeTypography.smooth(g2);
        // Deep midnight to sapphire diagonal backdrop
        g2.setPaint(new GradientPaint(0f, 0f, Theme.MIDNIGHT, W, H, Theme.SAPPHIRE));
        g2.fillRect(0, 0, W, H);

        // Subtle architectural hairline grid
        g2.setColor(GRID_LINE);
        g2.setStroke(new BasicStroke(1f));
        for (int x = 0; x < W; x += 48) {
            g2.drawLine(x, 0, x, H);
        }
        for (int y = 0; y < H; y += 48) {
            g2.drawLine(0, y, W, y);
        }

        // Warm champagne-gold ambient glow behind the emblem
        int cx = W / 2;
        int cy = 148;
        g2.setPaint(new RadialGradientPaint(cx, cy, 180f, new float[]{0f, 0.55f, 1f}, new Color[]{
                new Color(229, 169, 59, 34),
                new Color(229, 169, 59, 12),
                new Color(229, 169, 59, 0)}));
        g2.fillOval(cx - 180, cy - 180, 360, 360);

        // Emblem + wordmark + champagne-gold rule
        int size = 104;
        BufferedImage emblem = Brand.emblem(size);
        int ey = 78;
        if (emblem != null) {
            g2.drawImage(emblem, (W - size) / 2, ey, null);
        }
        g2.setColor(ThemePalette.ON_DARK);
        g2.setFont(ThemeTypography.heading(32));
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString("Grovia", (W - fm.stringWidth("Grovia")) / 2, ey + size + 44);

        g2.setColor(Theme.CHAMPAGNE);
        g2.fillRoundRect((W - 40) / 2, ey + size + 56, 40, 2, 2, 2);

        g2.setColor(ThemePalette.ON_DARK_MUTED);
        g2.setFont(Theme.font(Font.PLAIN, 13));
        fm = g2.getFontMetrics();
        String tag = "Grocery wholesale for Cebu City";
        g2.drawString(tag, (W - fm.stringWidth(tag)) / 2, ey + size + 82);

        // Progress bar
        int bx = 58;
        int by = H - 56;
        int bw = W - 116;
        g2.setColor(new Color(255, 255, 255, 18));
        g2.fillRoundRect(bx, by, bw, 6, 6, 6);
        int fillW = Math.max(8, (int) (bw * progress));
        g2.setPaint(new GradientPaint(bx, by, Theme.ACCENT, bx + fillW, by, ThemePalette.GOLD_TOP_HOVER));
        g2.fillRoundRect(bx, by, fillW, 6, 6, 6);

        g2.setColor(ThemePalette.ON_DARK_MUTED);
        g2.setFont(Theme.font(Font.PLAIN, 12));
        g2.drawString(status != null ? status : "Starting Grovia…", bx, by + 26);
        String team = "CEBU WHOLESALE OS";
        g2.setColor(ThemePalette.SLATE_400);
        g2.setFont(Theme.font(Font.BOLD, 11));
        g2.drawString(team, bx + bw - g2.getFontMetrics().stringWidth(team), by + 26);

        // Subtle outer border hairline matching rounded window shape
        g2.setColor(new Color(229, 169, 59, 60));
        g2.setStroke(new BasicStroke(1.2f));
        g2.draw(new RoundRectangle2D.Float(0.6f, 0.6f, W - 1.2f, H - 1.2f, ARC, ARC));
    }
}
