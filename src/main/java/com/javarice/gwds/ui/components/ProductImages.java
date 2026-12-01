package com.javarice.gwds.ui.components;

import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.net.URL;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.swing.Icon;
import javax.swing.ImageIcon;

/**
 * Product photos bundled in /com/javarice/gwds/products, one file per product, named after it:
 * "Pork Liempo" is pork-liempo.png, "Fresh Eggs (Large)" is fresh-eggs-large.png (.jpg also
 * works). Products without a photo get null, and callers fall back to an icon.
 */
public final class ProductImages {

    private static final String[] EXTENSIONS = {".png", ".jpg", ".jpeg"};
    private static final Map<String, BufferedImage> PHOTOS = new HashMap<>();
    // UI thread only, like the other image caches in this package
    private static final Map<String, BufferedImage> COVERS = new HashMap<>();
    private static final Map<String, Icon> ICONS = new HashMap<>();

    private ProductImages() {
    }

    /** File name (without extension) the photo for this product must have. */
    public static String fileName(String productName) {
        return productName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    }

    /** The full photo, or null if none is bundled. */
    public static BufferedImage photo(String productName) {
        String key = fileName(productName);
        if (!PHOTOS.containsKey(key)) {
            PHOTOS.put(key, load(key)); // null is cached too, so a missing photo is looked up once
        }
        return PHOTOS.get(key);
    }

    /**
     * The photo scaled to fill w x h, centre-cropped (like CSS "cover"); null if none. One copy
     * per product is kept and replaced when the size changes, so resizing the window does not
     * pile up copies (it rescales once per new size).
     */
    public static BufferedImage cover(String productName, int w, int h) {
        BufferedImage src = photo(productName);
        if (src == null || w <= 0 || h <= 0) {
            return null;
        }
        String key = fileName(productName);
        BufferedImage hit = COVERS.get(key);
        if (hit == null || hit.getWidth() != w || hit.getHeight() != h) {
            hit = render(src, w, h);
            COVERS.put(key, hit);
        }
        return hit;
    }

    /** Square thumbnail with rounded corners for the details view; null if none. */
    public static Icon icon(String productName, int size) {
        BufferedImage src = photo(productName);
        if (src == null || size <= 0) {
            return null;
        }
        // fixed sizes only (the details view uses one), so this cache stays small
        return ICONS.computeIfAbsent(fileName(productName) + "@" + size, k -> {
            BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = out.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setClip(new RoundRectangle2D.Float(0, 0, size, size, 16, 16));
            g.drawImage(render(src, size, size), 0, 0, null);
            g.dispose();
            return new ImageIcon(out);
        });
    }

    private static BufferedImage render(BufferedImage src, int w, int h) {
        double scale = Math.max((double) w / src.getWidth(), (double) h / src.getHeight());
        int dw = (int) Math.ceil(src.getWidth() * scale);
        int dh = (int) Math.ceil(src.getHeight() * scale);
        Image scaled = Logos.smooth(src, dw, dh);
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.drawImage(scaled, (w - dw) / 2, (h - dh) / 2, null);
        g.dispose();
        return out;
    }

    private static BufferedImage load(String name) {
        for (String ext : EXTENSIONS) {
            try {
                URL url = ProductImages.class.getResource("/com/javarice/gwds/products/" + name + ext);
                if (url != null) {
                    return ImageIO.read(url);
                }
            } catch (Exception e) {
                return null; // a broken file falls back to the icon tile
            }
        }
        return null;
    }
}
