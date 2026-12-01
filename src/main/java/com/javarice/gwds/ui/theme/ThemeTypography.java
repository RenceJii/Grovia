package com.javarice.gwds.ui.theme;

import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.util.Arrays;
import java.util.List;

/**
 * Font roles. Sans for interface text (Segoe UI on Windows), Semibold for headings, and a
 * monospaced face (Consolas) for order IDs, stock counts and peso amounts so digits line up.
 */
public final class ThemeTypography {

    private static String sans;
    private static String heading;
    private static String mono;

    private ThemeTypography() {
    }

    /** Interface text. */
    public static Font sans(int style, int size) {
        return new Font(sansFamily(), style, size);
    }

    /** Headings and large numbers: Segoe UI Semibold where installed, else bold sans. */
    public static Font heading(int size) {
        if (heading == null) {
            heading = installed().contains("Segoe UI Semibold") && "Segoe UI".equals(sansFamily())
                    ? "Segoe UI Semibold" : sansFamily();
        }
        return new Font(heading, heading.equals(sansFamily()) ? Font.BOLD : Font.PLAIN, size);
    }

    /** IDs, SKU counts and currency (₱): Consolas, else the JVM's Monospaced. */
    public static Font mono(int style, int size) {
        if (mono == null) {
            mono = installed().contains("Consolas") ? "Consolas" : Font.MONOSPACED;
        }
        return new Font(mono, style, size);
    }

    public static String sansFamily() {
        if (sans == null) {
            registerBundledFonts();
            List<String> fonts = installed();
            sans = "SansSerif";
            for (String candidate : List.of("Poppins", "Segoe UI", "Arial")) {
                if (fonts.contains(candidate)) {
                    sans = candidate;
                    break;
                }
            }
        }
        return sans;
    }

    /** Anti-aliased shapes and text: call at the top of every custom paintComponent. */
    public static void smooth(Graphics2D g2) {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    private static List<String> installed() {
        return Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
    }

    /** Loads Poppins TTF files bundled in /com/javarice/gwds/fonts, if present (none are required). */
    private static void registerBundledFonts() {
        for (String file : new String[]{"Poppins-Regular.ttf", "Poppins-Bold.ttf"}) {
            try (java.io.InputStream in = ThemeTypography.class.getResourceAsStream("/com/javarice/gwds/fonts/" + file)) {
                if (in != null) {
                    GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(Font.createFont(Font.TRUETYPE_FONT, in));
                }
            } catch (Exception ignored) {
                // a missing or broken font file falls back to Segoe UI / Arial
            }
        }
    }
}
