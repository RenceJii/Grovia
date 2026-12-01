package com.javarice.gwds.ui.theme;

import java.awt.Color;

/**
 * Every colour Grovia paints with. Components never use colour literals; they use these
 * constants (directly, or through the semantic names in {@link Theme}).
 * <p>
 * Harvest Yellow for primary actions and active highlights (always with Deep Slate Navy text,
 * never white), Deep Slate Navy and Cobalt for dark panels, navigation, secondary actions and
 * data, slate neutrals for surfaces, and 1px borders instead of shadows.
 */
public final class ThemePalette {

    // ---- Harvest Yellow (primary actions, active highlights, key accents)
    public static final Color HARVEST_YELLOW = new Color(0xF59E0B);
    public static final Color YELLOW_HOVER = new Color(0xD97706);
    public static final Color YELLOW_PRESSED = new Color(0xB45309);
    /** Soft tint: badges, active table rows and tabs. */
    public static final Color YELLOW_TINT = new Color(0xFEF3C7);
    /** Lightest wash: helper bars such as the demo-account strip. */
    public static final Color YELLOW_WASH = new Color(0xFFFBEB);
    public static final Color YELLOW_BORDER = new Color(0xFDE68A);
    /** Dark amber text on yellow tints: 7:1 on #FEF3C7. */
    public static final Color AMBER_TEXT = new Color(0x92400E);

    // ---- Anchor blue (dark panels, navigation, secondary actions, data)
    /** Deep Slate Navy: dark showcase panel, navigation rail, and all text on yellow. */
    public static final Color SLATE_NAVY = new Color(0x0F172A);
    /** Rail hover on navy. */
    public static final Color NAVY_HOVER = new Color(0x1E293B);
    /** Cobalt Slate: deep blue for feature cards, avatars and table headers. */
    public static final Color COBALT_SLATE = new Color(0x1E3A8A);
    /** Cobalt: focus borders, secondary emphasis and data bars on light surfaces (5.2:1 on white). */
    public static final Color COBALT = new Color(0x2563EB);
    /** Lighter cobalt for data marks on navy. */
    public static final Color COBALT_LIGHT = new Color(0x3B82F6);
    /** Blue wash for icon badges. */
    public static final Color BLUE_50 = new Color(0xEFF6FF);

    // ---- surfaces
    /** Workspace canvas. */
    public static final Color ALABASTER = new Color(0xF8FAFC);
    /** Warm workspace alternative (table stripes). */
    public static final Color STONE = new Color(0xFAFAF9);
    public static final Color WHITE = Color.WHITE;
    /** Secondary containers, table headers, chips. */
    public static final Color COOL_SLATE = new Color(0xF1F5F9);
    /** Dark slate track for progress bars on navy. */
    public static final Color SLATE_700 = new Color(0x334155);

    // ---- borders (1px strokes, no drop shadows)
    public static final Color BORDER_LIGHT = new Color(0xE2E8F0);
    public static final Color BORDER_DARK = new Color(0x1E293B);
    /** Hover border on light surfaces. */
    public static final Color BORDER_STRONG = new Color(0xCBD5E1);

    // ---- text
    /** Ink: body text and text on yellow. 17:1 on white. */
    public static final Color INK = SLATE_NAVY;
    /** Secondary text: slate-600, 7.5:1 on white. */
    public static final Color SLATE_600 = new Color(0x475569);
    /** Placeholder and hint text: slate-500, 4.6:1 on Alabaster. */
    public static final Color SLATE_500 = new Color(0x64748B);
    /** Disabled text only (exempt from contrast rules). */
    public static final Color SLATE_400 = new Color(0x94A3B8);
    /** Text on navy. */
    public static final Color ON_DARK = new Color(0xF8FAFC);
    /** Secondary text on navy and cobalt (11:1 on navy, 7:1 on Cobalt Slate). */
    public static final Color ON_DARK_MUTED = new Color(0xCBD5E1);

    // ---- translucent cards on navy (bento)
    public static final Color GLASS_FILL = new Color(30, 41, 59, 180);
    public static final Color GLASS_BORDER = new Color(245, 158, 11, 60);
    /** Neutral hairline on navy (rail dividers). */
    public static final Color HAIRLINE_DARK = new Color(255, 255, 255, 24);

    // ---- status
    public static final Color SUCCESS = new Color(0x15803D);
    public static final Color WARNING = new Color(0xB45309);
    public static final Color INFO = new Color(0x1D4ED8);
    public static final Color DANGER = new Color(0xDC2626);
    public static final Color DANGER_50 = new Color(0xFEF2F2);
    public static final Color NEUTRAL = new Color(0x475569);

    private ThemePalette() {
    }

    /** Same colour with a new alpha (0-255). */
    public static Color withAlpha(Color c, int alpha) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha);
    }

    /** Linear blend from a to b (t = 0..1), including alpha. */
    public static Color blend(Color a, Color b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        return new Color(
                Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t),
                Math.round(a.getAlpha() + (b.getAlpha() - a.getAlpha()) * t));
    }
}
