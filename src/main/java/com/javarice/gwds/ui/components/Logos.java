package com.javarice.gwds.ui.components;

import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.ui.theme.Theme;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.swing.Icon;
import javax.swing.ImageIcon;

/**
 * Supplier logos bundled in /com/javarice/gwds/logos, scaled into rounded square tiles.
 * Suppliers without a logo get an initials avatar.
 */
public final class Logos {

    private static final Map<String, Icon> CACHE = new HashMap<>();

    private Logos() {
    }

    public static Icon of(Supplier s, int size) {
        String key = s.getLogo() + "|" + s.getCompanyName() + "|" + size + "|" + Theme.mode();
        return CACHE.computeIfAbsent(key, k -> new ImageIcon(render(s, size)));
    }

    private static BufferedImage render(Supplier s, int size) {
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        RoundRectangle2D tile = new RoundRectangle2D.Float(0, 0, size, size, size * 0.28f, size * 0.28f);
        BufferedImage logo = load(s.getLogo());
        g.setClip(tile);
        if (logo != null) {
            g.setColor(Color.WHITE);
            g.fill(tile);
            double scale = Math.min((double) size / logo.getWidth(), (double) size / logo.getHeight());
            int w = (int) Math.round(logo.getWidth() * scale);
            int h = (int) Math.round(logo.getHeight() * scale);
            g.drawImage(smooth(logo, w, h), (size - w) / 2, (size - h) / 2, null);
        } else {
            g.setColor(com.javarice.gwds.ui.theme.ThemePalette.INK);
            g.fill(tile);
            g.setColor(Theme.ACCENT);
            g.setFont(Theme.font(Font.BOLD, Math.max(10, size * 2 / 5)));
            String initials = initials(s.getCompanyName());
            FontMetrics fm = g.getFontMetrics();
            g.drawString(initials, (size - fm.stringWidth(initials)) / 2, (size - fm.getHeight()) / 2 + fm.getAscent());
        }
        g.setClip(null);
        g.setColor(Theme.border());
        g.draw(new RoundRectangle2D.Float(0, 0, size - 1, size - 1, size * 0.28f, size * 0.28f));
        g.dispose();
        return out;
    }

    /** Step-down scaling keeps small logos crisp (a single big downscale looks jagged). */
    static Image smooth(BufferedImage src, int w, int h) {
        BufferedImage img = src;
        int cw = src.getWidth();
        int ch = src.getHeight();
        while (cw / 2 >= w && ch / 2 >= h) {
            cw /= 2;
            ch /= 2;
            img = resize(img, cw, ch);
        }
        return resize(img, w, h);
    }

    private static BufferedImage resize(BufferedImage src, int w, int h) {
        BufferedImage out = new BufferedImage(Math.max(1, w), Math.max(1, h), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    private static BufferedImage load(String file) {
        if (file == null || file.isBlank()) {
            return null;
        }
        try {
            URL url = Logos.class.getResource("/com/javarice/gwds/logos/" + file);
            return url == null ? null : ImageIO.read(url);
        } catch (Exception e) {
            return null; // a broken image falls back to the initials avatar
        }
    }

    /** Up to two initials from a name (used for logo placeholders and avatars). */
    public static String initials(String name) {
        StringBuilder sb = new StringBuilder();
        for (String w : name.trim().split("\\s+")) {
            if (!w.isEmpty() && Character.isLetter(w.charAt(0)) && sb.length() < 2) {
                sb.append(Character.toUpperCase(w.charAt(0)));
            }
        }
        return sb.length() == 0 ? "?" : sb.toString();
    }
}
