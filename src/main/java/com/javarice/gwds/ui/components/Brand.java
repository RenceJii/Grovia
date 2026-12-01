package com.javarice.gwds.ui.components;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * The official GROVIA logo, bundled in /com/javarice/gwds/brand:
 * grovia-logo.png (full logo with wordmark) and grovia-icon.png (square icon).
 */
public final class Brand {

    /** Background colour of the logo artwork, used behind it so edges blend in. */
    public static final Color LOGO_BG = new Color(0x1A1A1A);

    private static final Map<String, BufferedImage> CACHE = new HashMap<>();

    private Brand() {
    }

    /**
     * The Grovia emblem on a transparent background, fitted into a size × size square (null if
     * the image is missing). The artwork ships on near-black; that background, and the shadow
     * that touches it, is removed by flooding inward from the image edges, so the emblem sits
     * cleanly on any surface without a black box around it.
     */
    public static BufferedImage emblem(int size) {
        BufferedImage cut = cutOut(); // resolved first: HashMap forbids nested computeIfAbsent
        return CACHE.computeIfAbsent("emblem" + size, k -> {
            if (cut == null) {
                return null;
            }
            double scale = Math.min((double) size / cut.getWidth(), (double) size / cut.getHeight());
            int w = Math.max(1, (int) Math.round(cut.getWidth() * scale));
            int h = Math.max(1, (int) Math.round(cut.getHeight() * scale));
            BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = out.createGraphics();
            g.drawImage(Logos.smooth(cut, w, h), (size - w) / 2, (size - h) / 2, null);
            g.dispose();
            return out;
        });
    }

    /** Full-resolution emblem with the dark background made transparent and the edges cropped. */
    private static BufferedImage cutOut() {
        return CACHE.computeIfAbsent("emblem-cut", k -> {
            BufferedImage src = load("grovia-icon.png");
            if (src == null) {
                return null;
            }
            int w = src.getWidth();
            int h = src.getHeight();
            boolean[] bg = new boolean[w * h];
            java.util.ArrayDeque<Integer> queue = new java.util.ArrayDeque<>();
            for (int x = 0; x < w; x++) {
                seed(src, bg, queue, x, 0);
                seed(src, bg, queue, x, h - 1);
            }
            for (int y = 0; y < h; y++) {
                seed(src, bg, queue, 0, y);
                seed(src, bg, queue, w - 1, y);
            }
            while (!queue.isEmpty()) {
                int p = queue.poll();
                int x = p % w;
                int y = p / w;
                if (x > 0) {
                    seed(src, bg, queue, x - 1, y);
                }
                if (x < w - 1) {
                    seed(src, bg, queue, x + 1, y);
                }
                if (y > 0) {
                    seed(src, bg, queue, x, y - 1);
                }
                if (y < h - 1) {
                    seed(src, bg, queue, x, y + 1);
                }
            }
            BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            int minX = w;
            int minY = h;
            int maxX = 0;
            int maxY = 0;
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    if (bg[y * w + x]) {
                        continue;
                    }
                    int rgb = src.getRGB(x, y) & 0xFFFFFF;
                    int alpha = 255;
                    if (touchesBackground(bg, w, h, x, y)) {
                        // soften the cut edge: darker edge pixels become more transparent
                        alpha = Math.max(0, Math.min(255, (brightness(rgb) - DARK) * 255 / 90));
                    }
                    out.setRGB(x, y, (alpha << 24) | rgb);
                    if (alpha > 0) {
                        minX = Math.min(minX, x);
                        minY = Math.min(minY, y);
                        maxX = Math.max(maxX, x);
                        maxY = Math.max(maxY, y);
                    }
                }
            }
            return maxX < minX ? out : out.getSubimage(minX, minY, maxX - minX + 1, maxY - minY + 1);
        });
    }

    /** Pixels at or below this brightness that connect to the image edge count as background. */
    private static final int DARK = 72;

    private static void seed(BufferedImage src, boolean[] bg, java.util.ArrayDeque<Integer> queue, int x, int y) {
        int i = y * src.getWidth() + x;
        if (!bg[i] && brightness(src.getRGB(x, y)) <= DARK) {
            bg[i] = true;
            queue.add(i);
        }
    }

    private static boolean touchesBackground(boolean[] bg, int w, int h, int x, int y) {
        return (x > 0 && bg[y * w + x - 1]) || (x < w - 1 && bg[y * w + x + 1])
                || (y > 0 && bg[(y - 1) * w + x]) || (y < h - 1 && bg[(y + 1) * w + x]);
    }

    private static int brightness(int rgb) {
        return Math.max((rgb >> 16) & 0xFF, Math.max((rgb >> 8) & 0xFF, rgb & 0xFF));
    }

    /** Square icon as a rounded tile of the given size (null if the image is missing). */
    public static BufferedImage icon(int size) {
        return CACHE.computeIfAbsent("icon" + size, k -> {
            BufferedImage src = load("grovia-icon.png");
            if (src == null) {
                return null;
            }
            BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = out.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setClip(new RoundRectangle2D.Float(0, 0, size, size, size * 0.3f, size * 0.3f));
            g.setColor(LOGO_BG);
            g.fillRect(0, 0, size, size);
            double scale = Math.min((double) size / src.getWidth(), (double) size / src.getHeight());
            int w = (int) Math.round(src.getWidth() * scale);
            int h = (int) Math.round(src.getHeight() * scale);
            g.drawImage(Logos.smooth(src, w, h), (size - w) / 2, (size - h) / 2, null);
            g.dispose();
            return out;
        });
    }

    /** Full logo scaled to the given width (null if the image is missing). */
    public static BufferedImage full(int width) {
        return CACHE.computeIfAbsent("full" + width, k -> {
            BufferedImage src = load("grovia-logo.png");
            if (src == null) {
                return null;
            }
            int h = (int) Math.round(src.getHeight() * (double) width / src.getWidth());
            BufferedImage out = new BufferedImage(width, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = out.createGraphics();
            g.drawImage(Logos.smooth(src, width, h), 0, 0, null);
            g.dispose();
            return out;
        });
    }

    /** Window / taskbar icons in several sizes. */
    public static List<Image> windowIcons() {
        List<Image> list = new ArrayList<>();
        for (int s : new int[]{16, 24, 32, 48, 64, 128}) {
            BufferedImage i = emblem(s);
            if (i != null) {
                list.add(i);
            }
        }
        return list;
    }

    private static BufferedImage load(String file) {
        try {
            URL url = Brand.class.getResource("/com/javarice/gwds/brand/" + file);
            return url == null ? null : ImageIO.read(url);
        } catch (Exception e) {
            return null; // missing artwork falls back to the drawn placeholder
        }
    }
}
