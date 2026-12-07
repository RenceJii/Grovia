package com.javarice.gwds.ui.components;

import com.javarice.gwds.model.OrderItem;
import com.javarice.gwds.ui.theme.Theme;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.net.URL;
import java.util.HashMap;
import java.util.List;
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
    private static final Map<String, BufferedImage> PHOTOS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Set<String> MISSING = java.util.concurrent.ConcurrentHashMap.newKeySet();
    // UI thread only, like the other image caches in this package
    private static final Map<String, BufferedImage> COVERS = new HashMap<>();
    private static final Map<String, Icon> ICONS = new HashMap<>();
    private static final Map<String, Icon> ORDER_THUMBS = new HashMap<>();
    private static volatile boolean warming;

    private ProductImages() {
    }

    /** File name (without extension) the photo for this product must have. */
    public static String fileName(String productName) {
        return productName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    }

    /** Pre-decodes product photos in the background so table views with thumbnails never stall the EDT. */
    public static void warmAsync(List<String> productNames) {
        if (warming || productNames == null || productNames.isEmpty()) {
            return;
        }
        warming = true;
        List<String> names = List.copyOf(productNames);
        Thread t = new Thread(() -> {
            for (String n : names) {
                if (n != null && !n.isBlank()) {
                    photo(n);
                }
            }
        }, "grovia-photo-warm");
        t.setDaemon(true);
        t.start();
    }

    /** The full photo, or null if none is bundled. */
    public static BufferedImage photo(String productName) {
        String key = fileName(productName);
        if (MISSING.contains(key)) {
            return null;
        }
        BufferedImage hit = PHOTOS.get(key);
        if (hit != null) {
            return hit;
        }
        BufferedImage loaded = load(key);
        if (loaded == null) {
            MISSING.add(key);
        } else {
            PHOTOS.putIfAbsent(key, loaded);
        }
        return loaded;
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
            int arc = Math.min(16, Math.max(6, size / 3));
            BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = out.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setClip(new RoundRectangle2D.Float(0, 0, size, size, arc, arc));
            g.drawImage(render(src, size, size), 0, 0, null);
            g.dispose();
            return new ImageIcon(out);
        });
    }

    /**
     * Rounded thumbnail for table rows and order lines; falls back to a clean product glyph tile
     * when a custom runtime product has no bundled image file.
     */
    public static Icon thumb(String productName, int size) {
        Icon real = productName == null ? null : icon(productName, size);
        if (real != null) {
            return real;
        }
        return size <= 0 ? null : new PlaceholderIcon(size);
    }

    /**
     * Compact thumbnail for an order or delivery: single product photo for 1 line, or an
     * overlapping two-photo stack (with a +N badge when 3+ lines) for multi-item orders.
     */
    public static Icon orderThumb(List<OrderItem> items, int size) {
        if (items == null || items.isEmpty() || size <= 0) {
            return null;
        }
        if (items.size() == 1) {
            return thumb(items.get(0).getProduct().getName(), size);
        }
        String first = items.get(0).getProduct().getName();
        String second = items.get(1).getProduct().getName();
        boolean allReal = photo(first) != null && photo(second) != null;
        if (!allReal) {
            return thumb(first, size);
        }
        String key = fileName(first) + "+" + fileName(second) + "#" + items.size() + "@" + size;
        return ORDER_THUMBS.computeIfAbsent(key, k -> buildOrderStack(first, second, items.size(), size));
    }

    private static Icon buildOrderStack(String first, String second, int count, int size) {
        int overlap = Math.max(10, size / 2 - 2);
        int width = size + overlap;
        int arc = Math.min(12, Math.max(6, size / 3));
        BufferedImage out = new BufferedImage(width, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int backSize = Math.max(12, size - 4);
        drawRoundedPhoto(g, photo(second), overlap, 2, backSize, arc - 1);
        g.setComposite(AlphaComposite.SrcOver);
        g.setColor(new Color(0, 0, 0, 50));
        g.fillRoundRect(1, 0, size, size, arc, arc);
        drawRoundedPhoto(g, photo(first), 0, 0, size, arc);
        g.setColor(new Color(255, 255, 255, 190));
        g.setStroke(new BasicStroke(1.2f));
        g.drawRoundRect(0, 0, size - 1, size - 1, arc, arc);

        if (count > 2) {
            String extra = "+" + (count - 2);
            g.setFont(Theme.mono(Font.BOLD, Math.max(9, size / 3)));
            FontMetrics fm = g.getFontMetrics();
            int bw = fm.stringWidth(extra) + 6;
            int bh = fm.getHeight();
            int bx = width - bw;
            int by = size - bh;
            g.setColor(new Color(15, 23, 42, 220));
            g.fillRoundRect(bx, by, bw, bh, 8, 8);
            g.setColor(Color.WHITE);
            g.drawString(extra, bx + 3, by + fm.getAscent());
        }
        g.dispose();
        return new ImageIcon(out);
    }

    private static void drawRoundedPhoto(Graphics2D g, BufferedImage src, int x, int y, int size, int arc) {
        if (src == null) {
            return;
        }
        java.awt.Shape oldClip = g.getClip();
        g.setClip(new RoundRectangle2D.Float(x, y, size, size, arc, arc));
        g.drawImage(render(src, size, size), x, y, null);
        g.setClip(oldClip);
    }

    private static final class PlaceholderIcon implements Icon {
        private final int size;

        PlaceholderIcon(int size) {
            this.size = size;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int arc = Math.min(12, Math.max(6, size / 3));
            g2.setColor(Theme.accentTint());
            g2.fillRoundRect(x, y, size - 1, size - 1, arc, arc);
            g2.setColor(Theme.border());
            g2.drawRoundRect(x, y, size - 1, size - 1, arc, arc);
            int glyphSize = Math.max(12, size / 2);
            Icon glyph = Glyphs.of("products", Theme.brand(), glyphSize);
            glyph.paintIcon(c, g2, x + (size - glyphSize) / 2, y + (size - glyphSize) / 2);
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return size;
        }

        @Override
        public int getIconHeight() {
            return size;
        }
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
