package com.javarice.gwds.ui.login;

import com.javarice.gwds.ui.components.Brand;
import com.javarice.gwds.ui.theme.ThemeTypography;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.LineBreakMeasurer;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.text.AttributedString;
import java.util.Arrays;
import java.util.List;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;

/**
 * Left side of the sign-in window: editorial midnight-to-sapphire canvas with subtle
 * architectural grid lines, two slow atmospheric ambient light orbs, and luxury typography
 * for the Grovia brand lockup, mixed-weight headline, and subtitle.
 */
public class ShowcasePanel extends JPanel {

    private static final int PAD = 56;
    private static final Color MIDNIGHT = new Color(0x070D19);
    private static final Color SAPPHIRE = new Color(0x102042);
    private static final Color CHAMPAGNE_GOLD = new Color(0xE5A93B);
    private static final Color HEADLINE_LIGHT = new Color(0xCBD5E1);
    private static final Color SUBTITLE_SLATE = new Color(0x94A3B8);
    private static final Color GRID_LINE = new Color(255, 255, 255, 7);

    private final Timer glowTimer;
    private double phase;

    public ShowcasePanel() {
        super(new BorderLayout());
        setBackground(MIDNIGHT);
        setBorder(new EmptyBorder(48, PAD, 48, PAD));
        add(brandContent(), BorderLayout.CENTER);

        glowTimer = new Timer(30, e -> {
            phase += 0.022;
            if (phase >= Math.PI * 2.0) {
                phase -= Math.PI * 2.0;
            }
            repaint();
        });
        glowTimer.setCoalesce(true);
        glowTimer.start();
    }

    /** Stops the ambient glow timer when the owning window is disposed. */
    public void stopAnimation() {
        glowTimer.stop();
    }

    private JComponent brandContent() {
        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));

        JComponent lockup = lockup();

        // Sleek 40px x 2px champagne-gold accent rule
        JComponent accent = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                ThemeTypography.smooth(g2);
                g2.setColor(CHAMPAGNE_GOLD);
                g2.fill(new RoundRectangle2D.Float(0, 0, 40, 2, 2, 2));
                g2.dispose();
            }
        };
        Dimension ruleSize = new Dimension(40, 2);
        accent.setPreferredSize(ruleSize);
        accent.setMaximumSize(ruleSize);

        JLabel heroTop = new JLabel("Grocery wholesale for");
        heroTop.setFont(lightSans(36));
        heroTop.setForeground(HEADLINE_LIGHT);

        JLabel heroBottom = new JLabel("Cebu City.");
        heroBottom.setFont(ThemeTypography.sans(Font.BOLD, 38));
        heroBottom.setForeground(Color.WHITE);

        SubtitleBlock subtitle = new SubtitleBlock(
                "Track stock, take orders and dispatch deliveries from one console.",
                ThemeTypography.sans(Font.PLAIN, 14),
                SUBTITLE_SLATE,
                360);

        for (JComponent c : new JComponent[]{lockup, accent, heroTop, heroBottom, subtitle}) {
            c.setAlignmentX(Component.LEFT_ALIGNMENT);
        }

        col.add(Box.createVerticalGlue());
        col.add(lockup);
        col.add(Box.createVerticalStrut(28));
        col.add(accent);
        col.add(Box.createVerticalStrut(22));
        col.add(heroTop);
        col.add(Box.createVerticalStrut(2));
        col.add(heroBottom);
        col.add(Box.createVerticalStrut(16));
        col.add(subtitle);
        col.add(Box.createVerticalGlue());
        return col;
    }

    private JComponent lockup() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        row.setOpaque(false);
        JComponent emblem = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                BufferedImage img = Brand.emblem(40);
                if (img != null) {
                    g.drawImage(img, 0, 0, null);
                }
            }
        };
        emblem.setPreferredSize(new Dimension(40, 40));
        JLabel name = new JLabel("Grovia");
        name.setFont(semiBoldSans(24));
        name.setForeground(Color.WHITE);
        name.setBorder(new EmptyBorder(0, 14, 0, 0));
        row.add(emblem);
        row.add(name);
        row.setMaximumSize(new Dimension(420, 44));
        return row;
    }

    private static Font semiBoldSans(int size) {
        List<String> fonts = Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        if (fonts.contains("Segoe UI Semibold")) {
            return new Font("Segoe UI Semibold", Font.PLAIN, size);
        }
        return ThemeTypography.heading(size);
    }

    private static Font lightSans(int size) {
        List<String> fonts = Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        if (fonts.contains("Segoe UI Light")) {
            return new Font("Segoe UI Light", Font.PLAIN, size);
        }
        return ThemeTypography.sans(Font.PLAIN, size);
    }

    /** Multi-line subtitle with crisp 360px wrap width and generous editorial line spacing. */
    private static final class SubtitleBlock extends JComponent {
        private final String text;
        private final Font font;
        private final Color color;
        private final int maxWidth;

        SubtitleBlock(String text, Font font, Color color, int maxWidth) {
            this.text = text;
            this.font = font;
            this.color = color;
            this.maxWidth = maxWidth;
        }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(font);
            int lineHeight = Math.round(fm.getHeight() * 1.45f);
            int lines = measureLines(fm.getFontRenderContext());
            return new Dimension(maxWidth, Math.max(lineHeight, lines * lineHeight));
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(maxWidth, getPreferredSize().height);
        }

        private int measureLines(FontRenderContext frc) {
            AttributedString as = new AttributedString(text);
            as.addAttribute(TextAttribute.FONT, font);
            LineBreakMeasurer measurer = new LineBreakMeasurer(as.getIterator(), frc);
            int count = 0;
            while (measurer.getPosition() < text.length()) {
                measurer.nextLayout(maxWidth);
                count++;
            }
            return count;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            ThemeTypography.smooth(g2);
            g2.setColor(color);
            g2.setFont(font);
            FontMetrics fm = g2.getFontMetrics();
            float lineHeight = fm.getHeight() * 1.45f;
            AttributedString as = new AttributedString(text);
            as.addAttribute(TextAttribute.FONT, font);
            LineBreakMeasurer measurer = new LineBreakMeasurer(as.getIterator(), g2.getFontRenderContext());
            float y = fm.getAscent();
            while (measurer.getPosition() < text.length()) {
                TextLayout layout = measurer.nextLayout(maxWidth);
                layout.draw(g2, 0f, y);
                y += lineHeight;
            }
            g2.dispose();
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            g2.dispose();
            return;
        }

        // Diagonal LinearGradientPaint: deep midnight (#070D19) to rich sapphire navy (#102042)
        g2.setPaint(new LinearGradientPaint(0f, 0f, w, h, new float[]{0f, 1f}, new Color[]{MIDNIGHT, SAPPHIRE}));
        g2.fillRect(0, 0, w, h);

        // Subtle architectural hairline grid + fine diagonal accent
        g2.setColor(GRID_LINE);
        g2.setStroke(new BasicStroke(1f));
        int step = 48;
        for (int x = step; x < w; x += step) {
            g2.drawLine(x, 0, x, h);
        }
        for (int y = step; y < h; y += step) {
            g2.drawLine(0, y, w, y);
        }
        g2.drawLine(0, h, w, 0);

        float breath = (float) (0.5 + 0.5 * Math.sin(phase));
        float driftX = (float) Math.cos(phase * 0.7) * 24f;
        float driftY = (float) Math.sin(phase * 0.9) * 18f;

        // Orb 1: Warm champagne-gold glow gently pulsing behind the Grovia logo/headline area
        int goldAlpha = Math.round(18 + 14 * breath); // centered around 26
        float goldRadius = Math.max(w, h) * (0.48f + 0.05f * breath);
        g2.setPaint(new RadialGradientPaint(
                new Point2D.Float(w * 0.28f, h * 0.44f),
                goldRadius,
                new float[]{0f, 0.55f, 1f},
                new Color[]{
                    new Color(229, 169, 59, goldAlpha),
                    new Color(229, 169, 59, goldAlpha / 3),
                    new Color(229, 169, 59, 0)
                }));
        g2.fillRect(0, 0, w, h);

        // Orb 2: Deep royal-indigo glow slowly drifting in the lower-right quadrant
        int indigoAlpha = Math.round(28 + 12 * (1f - breath)); // centered around 34
        float indigoRadius = Math.max(w, h) * 0.62f;
        g2.setPaint(new RadialGradientPaint(
                new Point2D.Float(w * 0.78f + driftX, h * 0.76f + driftY),
                indigoRadius,
                new float[]{0f, 0.6f, 1f},
                new Color[]{
                    new Color(30, 64, 175, indigoAlpha),
                    new Color(30, 64, 175, indigoAlpha / 3),
                    new Color(30, 64, 175, 0)
                }));
        g2.fillRect(0, 0, w, h);

        g2.dispose();
    }
}
