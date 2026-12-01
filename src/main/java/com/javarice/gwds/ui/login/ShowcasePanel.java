package com.javarice.gwds.ui.login;

import com.javarice.gwds.ui.components.Brand;
import com.javarice.gwds.ui.components.FlatProgressBar;
import com.javarice.gwds.ui.components.RoundedPanel;
import com.javarice.gwds.ui.components.Sparkline;
import com.javarice.gwds.ui.components.StatusBadge;
import com.javarice.gwds.ui.components.WrapText;
import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.ui.theme.ThemePalette;
import com.javarice.gwds.ui.theme.ThemeTypography;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;

/**
 * Left side of the sign-in window: Deep Slate Navy surface with the Grovia lockup, the hero copy, an
 * aligned bento grid of live metrics and the attribution line. Layout managers only.
 */
public class ShowcasePanel extends JPanel {

    private static final int PAD = 48;
    private static final int GAP = 12;

    public ShowcasePanel(ShowcaseData data) {
        super(new BorderLayout());
        setBackground(ThemePalette.SLATE_NAVY);
        setBorder(new EmptyBorder(40, PAD, 32, PAD));
        add(lockup(), BorderLayout.NORTH);
        add(body(data), BorderLayout.CENTER);
        add(label("JAVA RICE • CSIT228 Wholesale Console", ThemeTypography.sans(Font.PLAIN, 12),
                ThemePalette.ON_DARK_MUTED), BorderLayout.SOUTH);
    }

    // ---------------------------------------------------------------- lockup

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
        JLabel name = label("Grovia", ThemeTypography.heading(22), ThemePalette.ON_DARK);
        name.setBorder(new EmptyBorder(0, 12, 0, 12));
        row.add(emblem);
        row.add(name);
        row.add(new Badge("WHOLESALE OS • CEBU"));
        return row;
    }

    /** Cream pill with amber text next to the wordmark. */
    private static final class Badge extends JComponent {
        private final String text;

        Badge(String text) {
            this.text = text;
            setFont(ThemeTypography.sans(Font.BOLD, 10));
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(getFontMetrics(getFont()).stringWidth(text) + 20, 40);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            ThemeTypography.smooth(g2);
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            float h = 22;
            float y = (getHeight() - h) / 2f;
            RoundRectangle2D pill = new RoundRectangle2D.Float(0.5f, y, getWidth() - 1, h, h, h);
            g2.setColor(ThemePalette.YELLOW_TINT);
            g2.fill(pill);
            g2.setColor(ThemePalette.AMBER_TEXT);
            g2.drawString(text, 10, y + (h - fm.getHeight()) / 2f + fm.getAscent());
            g2.dispose();
        }
    }

    // ---------------------------------------------------------------- hero + bento

    private JComponent body(ShowcaseData d) {
        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        WrapText hero = new WrapText("Grocery wholesale for Cebu City.", ThemeTypography.heading(40), ThemePalette.ON_DARK, 460);
        WrapText sub = new WrapText("Track stock, take orders and dispatch deliveries from one console.",
                ThemeTypography.sans(Font.PLAIN, 15), ThemePalette.ON_DARK_MUTED, 420);
        JComponent grid = bento(d);
        JComponent accent = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                ThemeTypography.smooth(g2);
                g2.setColor(ThemePalette.HARVEST_YELLOW);
                g2.fill(new RoundRectangle2D.Float(0, 0, 44, 4, 4, 4));
                g2.dispose();
            }
        };
        Dimension ad = new Dimension(44, 4);
        accent.setPreferredSize(ad);
        accent.setMaximumSize(ad);
        for (JComponent c : new JComponent[]{accent, hero, sub, grid}) {
            c.setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        col.add(Box.createVerticalGlue());
        col.add(accent);
        col.add(Box.createVerticalStrut(20));
        col.add(hero);
        col.add(Box.createVerticalStrut(12));
        col.add(sub);
        col.add(Box.createVerticalStrut(32));
        col.add(grid);
        col.add(Box.createVerticalGlue());
        return col;
    }

    private JComponent bento(ShowcaseData d) {
        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.BOTH;
        c.weightx = 1;
        c.gridx = 0;
        c.gridy = 0;
        c.gridwidth = 2;
        c.insets = new Insets(0, 0, GAP, 0);
        grid.add(dispatchCard(d), c);
        c.gridy = 1;
        c.gridwidth = 1;
        c.insets = new Insets(0, 0, 0, GAP / 2);
        grid.add(skuCard(d), c);
        c.gridx = 1;
        c.insets = new Insets(0, GAP / 2, 0, 0);
        grid.add(volumeCard(d), c);
        grid.setMaximumSize(new Dimension(520, grid.getPreferredSize().height + 40));
        return grid;
    }

    private JComponent dispatchCard(ShowcaseData d) {
        RoundedPanel card = RoundedPanel.glass(new BorderLayout(12, 0), 16);
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        text.add(caption("Live dispatch"));
        text.add(Box.createVerticalStrut(6));
        JPanel line = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        line.setOpaque(false);
        line.setAlignmentX(Component.LEFT_ALIGNMENT);
        line.add(label(d.dispatchCode(), ThemeTypography.mono(Font.BOLD, 15), ThemePalette.ON_DARK));
        line.add(label("  •  " + d.dispatchPlace(), ThemeTypography.sans(Font.PLAIN, 13), ThemePalette.ON_DARK_MUTED));
        text.add(line);
        StatusBadge badge = new StatusBadge(d.dispatchStatus());
        badge.setOnDark(true);
        JPanel badgeWrap = new JPanel(new java.awt.GridBagLayout());
        badgeWrap.setOpaque(false);
        badgeWrap.add(badge);
        card.add(text, BorderLayout.CENTER);
        card.add(badgeWrap, BorderLayout.EAST);
        return card;
    }

    private JComponent skuCard(ShowcaseData d) {
        RoundedPanel card = RoundedPanel.glass(null, 16);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        FlatProgressBar bar = new FlatProgressBar(ThemePalette.SLATE_700, ThemePalette.HARVEST_YELLOW);
        float share = d.totalSkus() == 0 ? 0f : d.activeSkus() / (float) d.totalSkus();
        bar.setValue(share);
        bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 6));
        JLabel value = label(String.format("%,d", d.activeSkus()), ThemeTypography.mono(Font.BOLD, 28), ThemePalette.ON_DARK);
        JLabel note = caption(Math.round(share * 100) + "% of " + String.format("%,d", d.totalSkus()) + " in stock");
        for (JComponent c : new JComponent[]{bar, value, note}) {
            c.setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        card.add(caption("Active SKUs"));
        card.add(Box.createVerticalStrut(4));
        card.add(value);
        card.add(Box.createVerticalStrut(10));
        card.add(bar);
        card.add(Box.createVerticalStrut(8));
        card.add(note);
        return card;
    }

    private JComponent volumeCard(ShowcaseData d) {
        RoundedPanel card = RoundedPanel.glass(new BorderLayout(0, 10), 16);
        int total = 0;
        for (int v : d.weeklyUnits()) {
            total += v;
        }
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(caption("Weekly Volume"), BorderLayout.WEST);
        head.add(label(String.format("%,d units", total), ThemeTypography.mono(Font.BOLD, 12), ThemePalette.ON_DARK), BorderLayout.EAST);
        Sparkline spark = new Sparkline(ThemePalette.COBALT_LIGHT, ThemePalette.HARVEST_YELLOW,
                ThemePalette.ON_DARK_MUTED);
        spark.setData(d.weeklyUnits(), d.dayLabels());
        spark.setPreferredSize(new Dimension(150, 70));
        card.add(head, BorderLayout.NORTH);
        card.add(spark, BorderLayout.CENTER);
        return card;
    }

    private static JLabel caption(String text) {
        JLabel l = label(text, ThemeTypography.sans(Font.PLAIN, 12), ThemePalette.ON_DARK_MUTED);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private static JLabel label(String text, Font font, java.awt.Color color) {
        JLabel l = new JLabel(text);
        l.setFont(font);
        l.setForeground(color);
        return l;
    }

    @Override
    protected void paintComponent(Graphics g) {
        g.setColor(Theme.BRAND_DARK);
        g.fillRect(0, 0, getWidth(), getHeight());
    }
}
