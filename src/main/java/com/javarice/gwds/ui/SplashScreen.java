package com.javarice.gwds.ui;

import com.javarice.gwds.ui.components.Brand;
import com.javarice.gwds.ui.theme.Theme;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import javax.swing.JComponent;
import javax.swing.JWindow;
import javax.swing.Timer;

/**
 * Start-up screen showing the official GROVIA logo with an animated progress bar,
 * shown while sample data loads.
 */
public class SplashScreen extends JWindow {

    private static final int W = 640;
    private static final int H = 420;
    private static final String[] STEPS = {
        "Loading Cebu suppliers…", "Stocking the shelves…", "Mapping Cebu City barangays…", "Opening Grovia…"};

    private float progress;
    private String status;
    private final Timer timer;

    public SplashScreen() {
        setSize(W, H);
        setLocationRelativeTo(null);
        setIconImages(Brand.windowIcons());
        try {
            setShape(new RoundRectangle2D.Float(0, 0, W, H, 28, 28));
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
        progress = Math.max(progress, 0.92f);
        Timer close = new Timer(220, e -> {
            timer.stop();
            dispose();
            after.run();
        });
        close.setRepeats(false);
        close.start();
    }

    private void paintSplash(Graphics2D g2) {
        com.javarice.gwds.ui.theme.ThemeTypography.smooth(g2);
        g2.setColor(Theme.BRAND_DARK);
        g2.fillRect(0, 0, W, H);
        // the Grovia emblem (background removed) and wordmark, centred
        int size = 112;
        BufferedImage emblem = Brand.emblem(size);
        int ey = 92;
        if (emblem != null) {
            g2.drawImage(emblem, (W - size) / 2, ey, null);
        }
        g2.setColor(com.javarice.gwds.ui.theme.ThemePalette.ON_DARK);
        g2.setFont(com.javarice.gwds.ui.theme.ThemeTypography.heading(34));
        java.awt.FontMetrics fm = g2.getFontMetrics();
        g2.drawString("Grovia", (W - fm.stringWidth("Grovia")) / 2, ey + size + 50);
        g2.setColor(com.javarice.gwds.ui.theme.ThemePalette.ON_DARK_MUTED);
        g2.setFont(Theme.font(Font.PLAIN, 13));
        fm = g2.getFontMetrics();
        String tag = "Grocery wholesale for Cebu City";
        g2.drawString(tag, (W - fm.stringWidth(tag)) / 2, ey + size + 76);

        // progress
        int bx = 58;
        int by = H - 52;
        int bw = W - 116;
        g2.setColor(com.javarice.gwds.ui.theme.ThemePalette.SLATE_700);
        g2.fillRoundRect(bx, by, bw, 6, 6, 6);
        g2.setColor(Theme.ACCENT);
        g2.fillRoundRect(bx, by, Math.max(6, (int) (bw * progress)), 6, 6, 6);
        g2.setColor(com.javarice.gwds.ui.theme.ThemePalette.ON_DARK_MUTED);
        g2.setFont(Theme.font(Font.PLAIN, 12));
        g2.drawString(status != null ? status : STEPS[Math.min(STEPS.length - 1, (int) (progress * STEPS.length))],
                bx, by + 28);
        String team = "JAVA RICE • CSIT228";
        g2.drawString(team, bx + bw - g2.getFontMetrics().stringWidth(team), by + 28);
    }
}
