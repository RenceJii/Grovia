package com.javarice.gwds.ui.components;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.Icon;

/**
 * Small line icons drawn with Java2D on a 16x16 grid (no image files needed).
 */
public final class Glyphs implements Icon {

    private final String key;
    private final Color color;
    private final int size;

    private Glyphs(String key, Color color, int size) {
        this.key = key;
        this.color = color;
        this.size = size;
    }

    public static Icon of(String key, Color color, int size) {
        return new Glyphs(key, color, size);
    }

    @Override
    public int getIconWidth() {
        return size;
    }

    @Override
    public int getIconHeight() {
        return size;
    }

    // ---- Icons8 artwork (fluent-systems-regular, see icons8.json): black-on-white PNGs in
    // /com/javarice/gwds/icons, turned into a mask and tinted to the requested theme colour.
    private static final java.util.Map<String, java.awt.image.BufferedImage> MASKS = new java.util.HashMap<>();
    private static final java.util.Map<String, java.awt.image.BufferedImage> TINTED = new java.util.HashMap<>();

    private static java.awt.image.BufferedImage mask(String key) {
        return MASKS.computeIfAbsent(key, k -> {
            try (java.io.InputStream in = Glyphs.class.getResourceAsStream("/com/javarice/gwds/icons/" + k + ".png")) {
                if (in == null) {
                    return null;
                }
                java.awt.image.BufferedImage src = javax.imageio.ImageIO.read(in);
                java.awt.image.BufferedImage m = new java.awt.image.BufferedImage(src.getWidth(), src.getHeight(),
                        java.awt.image.BufferedImage.TYPE_INT_ARGB);
                for (int yy = 0; yy < src.getHeight(); yy++) {
                    for (int xx = 0; xx < src.getWidth(); xx++) {
                        int rgb = src.getRGB(xx, yy);
                        int a = (rgb >>> 24) & 0xFF;
                        int lum = (((rgb >> 16) & 0xFF) + ((rgb >> 8) & 0xFF) + (rgb & 0xFF)) / 3;
                        // opaque PNGs: darkness is the shape; transparent ones: keep their alpha
                        int alpha = src.getColorModel().hasAlpha() ? a : 255 - lum;
                        m.setRGB(xx, yy, alpha << 24);
                    }
                }
                return m;
            } catch (Exception e) {
                return null;
            }
        });
    }

    private java.awt.image.BufferedImage tinted() {
        String k = key + "/" + color.getRGB() + "/" + size;
        if (TINTED.containsKey(k)) {
            return TINTED.get(k);
        }
        java.awt.image.BufferedImage m = mask(key);
        java.awt.image.BufferedImage out = null;
        if (m != null) {
            java.awt.Image scaled = Logos.smooth(m, size * 2, size * 2);
            out = new java.awt.image.BufferedImage(size * 2, size * 2, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = out.createGraphics();
            g.drawImage(scaled, 0, 0, null);
            g.setComposite(java.awt.AlphaComposite.SrcIn);
            g.setColor(color);
            g.fillRect(0, 0, size * 2, size * 2);
            g.dispose();
        }
        TINTED.put(k, out);
        return out;
    }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        java.awt.image.BufferedImage art = tinted();
        if (art != null) {
            Graphics2D gi = (Graphics2D) g.create();
            gi.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            gi.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            gi.drawImage(art, x, y, size, size, null); // 2x artwork drawn at size: crisp on HiDPI
            gi.dispose();
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.translate(x, y);
        g2.scale(size / 16.0, size / 16.0);
        g2.setColor(color);
        g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (key) {
            case "logout":
                g2.draw(path(9.5, 2, 3, 2, 3, 14, 9.5, 14));
                g2.draw(path(7, 8, 14.5, 8));
                g2.draw(path(11.5, 5, 14.5, 8, 11.5, 11));
                break;
            case "pin":
                g2.draw(path(8, 14.5, 3.6, 8.6));
                g2.draw(path(8, 14.5, 12.4, 8.6));
                g2.draw(new java.awt.geom.Arc2D.Float(2.5f, 1.5f, 11, 11, -36, 252, java.awt.geom.Arc2D.OPEN));
                g2.draw(new Ellipse2D.Float(6, 4.5f, 4, 4));
                break;
            case "plus":
                g2.draw(path(8, 2.5, 8, 13.5));
                g2.draw(path(2.5, 8, 13.5, 8));
                break;
            case "user":
                g2.draw(new Ellipse2D.Float(5, 1.5f, 6, 6));
                g2.draw(path(2, 14.5, 2.8, 11.5, 5.5, 9.8, 10.5, 9.8, 13.2, 11.5, 14, 14.5));
                break;
            case "lock":
                g2.draw(new RoundRectangle2D.Float(2.5f, 7, 11, 7.5f, 2, 2));
                g2.draw(new java.awt.geom.Arc2D.Float(4.5f, 2, 7, 9, 0, 180, java.awt.geom.Arc2D.OPEN));
                g2.draw(path(4.5, 6.5, 4.5, 7));
                g2.draw(path(11.5, 6.5, 11.5, 7));
                break;
            case "dashboard":
                for (int i = 0; i < 4; i++) {
                    g2.draw(new RoundRectangle2D.Float(1.5f + (i % 2) * 7, 1.5f + (i / 2) * 7, 5.5f, 5.5f, 2, 2));
                }
                break;
            case "products":
                g2.draw(path(8, 1.5, 14.5, 4.5, 14.5, 11.5, 8, 14.5, 1.5, 11.5, 1.5, 4.5, 8, 1.5));
                g2.draw(path(1.5, 4.5, 8, 7.5, 14.5, 4.5));
                g2.draw(path(8, 7.5, 8, 14.5));
                break;
            case "orders":
                g2.draw(path(3, 1.5, 13, 1.5, 13, 14.5, 11, 13, 9, 14.5, 7, 13, 5, 14.5, 3, 13, 3, 1.5));
                g2.draw(path(5.5, 5, 10.5, 5));
                g2.draw(path(5.5, 8, 10.5, 8));
                break;
            case "deliveries":
                g2.draw(new RoundRectangle2D.Float(1, 4, 9, 7, 1.5f, 1.5f));
                g2.draw(path(10, 6.5, 13, 6.5, 15, 9, 15, 11, 10, 11));
                g2.fill(new Ellipse2D.Float(3, 11, 3.2f, 3.2f));
                g2.fill(new Ellipse2D.Float(10.8f, 11, 3.2f, 3.2f));
                break;
            case "restocks":
                g2.draw(path(2, 8, 2, 14.5, 14, 14.5, 14, 8));
                g2.draw(path(8, 1.5, 8, 10.5));
                g2.draw(path(4.5, 7, 8, 10.5, 11.5, 7));
                break;
            case "customers":
                g2.draw(new Ellipse2D.Float(5, 1.5f, 6, 6));
                g2.draw(path(2, 14.5, 2.5, 11.5, 5, 9.5, 11, 9.5, 13.5, 11.5, 14, 14.5));
                break;
            case "suppliers":
                g2.draw(path(1.5, 6, 3, 2, 13, 2, 14.5, 6));
                g2.draw(path(1.5, 6, 14.5, 6));
                g2.draw(path(2.5, 6, 2.5, 14.5, 13.5, 14.5, 13.5, 6));
                g2.draw(new RoundRectangle2D.Float(6, 9.5f, 4, 5, 1, 1));
                break;
            case "administrators":
                g2.draw(path(8, 1.5, 14, 3.5, 14, 8, 8, 14.5, 2, 8, 2, 3.5, 8, 1.5));
                g2.draw(path(5.5, 8, 7.3, 9.8, 10.8, 6.2));
                break;
            case "areas":
                g2.draw(path(8, 14.5, 3.5, 8.5, 3, 6, 4.5, 3, 8, 1.5, 11.5, 3, 13, 6, 12.5, 8.5, 8, 14.5));
                g2.draw(new Ellipse2D.Float(6, 4.2f, 4, 4));
                break;
            case "pricing":
                g2.draw(path(1.5, 8.5, 8.5, 1.5, 14.5, 1.5, 14.5, 7.5, 7.5, 14.5, 1.5, 8.5));
                g2.fill(new Ellipse2D.Float(10.2f, 4, 2.4f, 2.4f));
                break;
            case "sales":
                g2.draw(path(1.5, 12, 6, 7.5, 9, 10, 14.5, 3.5));
                g2.draw(path(10.5, 3.5, 14.5, 3.5, 14.5, 7.5));
                break;
            case "money":
                g2.draw(new RoundRectangle2D.Float(1.5f, 4, 13, 8.5f, 2, 2));
                g2.draw(new Ellipse2D.Float(6, 5.7f, 4, 4));
                break;
            case "alert":
                g2.draw(path(8, 1.5, 15, 14, 1, 14, 8, 1.5));
                g2.draw(path(8, 6, 8, 9.5));
                g2.fill(new Ellipse2D.Float(7.2f, 11, 1.6f, 1.6f));
                break;
            case "chat":
                g2.draw(path(2.5, 2.5, 13.5, 2.5, 13.5, 11, 6.5, 11, 3.2, 13.8, 3.8, 11, 2.5, 11, 2.5, 2.5));
                g2.draw(path(5.2, 5.8, 10.8, 5.8));
                g2.draw(path(5.2, 8.2, 9.0, 8.2));
                break;
            case "history":
                g2.draw(new java.awt.geom.Arc2D.Float(2.2f, 2.2f, 11.6f, 11.6f, 40, 290, java.awt.geom.Arc2D.OPEN));
                g2.draw(path(11.8, 2.0, 12.6, 5.0, 9.6, 4.6));
                g2.draw(path(8.0, 5.2, 8.0, 8.2, 10.6, 9.6));
                break;
            case "refresh":
                g2.draw(new java.awt.geom.Arc2D.Float(2.4f, 2.4f, 11.2f, 11.2f, 30, 295, java.awt.geom.Arc2D.OPEN));
                g2.draw(path(11.5, 2.5, 13.8, 5.2, 10.6, 5.6));
                break;
            case "moon":
                g2.draw(new java.awt.geom.Arc2D.Float(3f, 2.5f, 10.5f, 10.5f, 65, 235, java.awt.geom.Arc2D.OPEN));
                g2.draw(new java.awt.geom.Arc2D.Float(6f, 2f, 8.5f, 8.5f, 115, 165, java.awt.geom.Arc2D.OPEN));
                break;
            case "sun":
                g2.draw(new Ellipse2D.Float(5f, 5f, 6f, 6f));
                g2.draw(path(8, 1.5, 8, 3.2));
                g2.draw(path(8, 12.8, 8, 14.5));
                g2.draw(path(1.5, 8, 3.2, 8));
                g2.draw(path(12.8, 8, 14.5, 8));
                g2.draw(path(3.4, 3.4, 4.6, 4.6));
                g2.draw(path(11.4, 11.4, 12.6, 12.6));
                g2.draw(path(3.4, 12.6, 4.6, 11.4));
                g2.draw(path(11.4, 4.6, 12.6, 3.4));
                break;
            default:
                g2.draw(new Ellipse2D.Float(2, 2, 12, 12));
        }
        g2.dispose();
    }

    private static Path2D path(double... xy) {
        Path2D p = new Path2D.Double();
        p.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) {
            p.lineTo(xy[i], xy[i + 1]);
        }
        return p;
    }
}
