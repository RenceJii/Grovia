package com.javarice.gwds.ui.theme;

import java.awt.Color;
import java.awt.Font;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.UIManager;
import javax.swing.plaf.FontUIResource;

/**
 * Semantic design tokens and Look-and-Feel setup. Colours come from {@link ThemePalette} and
 * fonts from {@link ThemeTypography}; this class names them by what they are for (TEXT, BORDER,
 * ACCENT…) so components never depend on a raw palette value.
 */
public final class Theme {

    // ---- text and brand
    /** Ink: headings, body text, text on amber. */
    public static final Color PRIMARY = ThemePalette.INK;
    public static final Color TEXT = ThemePalette.INK;
    public static final Color MUTED = ThemePalette.SLATE_600;
    public static final Color PLACEHOLDER = ThemePalette.SLATE_500;
    public static final Color MUTED_LIGHT = ThemePalette.SLATE_400;
    /** Cobalt Slate: deep blue for feature cards, avatars, table headers and secondary text actions. */
    public static final Color BRAND = ThemePalette.COBALT_SLATE;
    /** Deep Midnight & Sapphire Navy: rail, splash and showcase panels. */
    public static final Color MIDNIGHT = ThemePalette.MIDNIGHT_NAVY;
    public static final Color BRAND_DARK = ThemePalette.SLATE_NAVY;
    public static final Color SAPPHIRE = ThemePalette.SAPPHIRE_NAVY;
    public static final Color BRAND_TINT = ThemePalette.BLUE_50;
    /** Data marks (bars) on light surfaces. */
    public static final Color CHART = ThemePalette.COBALT;
    public static final Color PRIMARY_DARK = ThemePalette.SLATE_NAVY;

    // ---- action
    /** Harvest Yellow & Champagne Gold: primary action and active highlight, always with ink text. */
    public static final Color ACCENT = ThemePalette.HARVEST_YELLOW;
    public static final Color CHAMPAGNE = ThemePalette.CHAMPAGNE_GOLD;
    public static final Color ACCENT_HOVER = ThemePalette.YELLOW_HOVER;
    public static final Color ACCENT_PRESSED = ThemePalette.YELLOW_PRESSED;
    public static final Color ACCENT_TINT = ThemePalette.YELLOW_TINT;
    public static final Color PRIMARY_LIGHT = ThemePalette.YELLOW_TINT;
    /** Keyboard focus: Royal Navy border. */
    public static final Color FOCUS = ThemePalette.COBALT_SLATE;

    // ---- surfaces and borders
    public static final Color BG = ThemePalette.ALABASTER;
    public static final Color SURFACE = ThemePalette.WHITE;
    public static final Color SURFACE_ALT = ThemePalette.WARM_SLATE;
    public static final Color BORDER = ThemePalette.BORDER_LIGHT;
    public static final Color BORDER_HOVER = ThemePalette.BORDER_STRONG;
    public static final Color HAIRLINE = ThemePalette.HAIRLINE_LIGHT;

    // ---- navigation rail
    public static final Color SIDEBAR = ThemePalette.SLATE_NAVY;
    public static final Color SIDEBAR_HOVER = ThemePalette.NAVY_HOVER;
    public static final Color SIDEBAR_TEXT = ThemePalette.SLATE_400;

    // ---- status
    public static final Color SUCCESS = ThemePalette.SUCCESS;
    public static final Color WARNING = ThemePalette.WARNING;
    public static final Color INFO = ThemePalette.INFO;
    public static final Color DANGER = ThemePalette.DANGER;
    public static final Color DANGER_LIGHT = ThemePalette.DANGER_50;
    public static final Color NEUTRAL = ThemePalette.NEUTRAL;

    // ---- spacing scale (px)
    public static final int SPACE_XS = 4;
    public static final int SPACE_SM = 8;
    public static final int SPACE_MD = 16;
    public static final int SPACE_LG = 24;
    public static final int SPACE_XL = 28;

    // Corner arcs, as passed to Graphics.fillRoundRect: the ARC DIAMETER, so the visible
    // corner radius is half of each value (ARC_CARD 24 = 12 px corners).
    public static final int ARC_CARD = 24;
    public static final int ARC_CONTROL = 16;
    public static final int ARC_NAV = 16;

    private static final Map<String, Color> STATUS = new HashMap<>();

    static {
        for (String s : List.of("Member", "Delivered", "Completed", "In Stock", "Verified", "Active", "Delivery",
                "Registered", "Gold")) {
            STATUS.put(s, SUCCESS);
        }
        for (String s : List.of("Pending", "Pending Verification", "Pending Dispatch", "Low Stock", "Unverified",
                "Off-Duty", "Leave", "Silver")) {
            STATUS.put(s, WARNING);
        }
        for (String s : List.of("Preparing", "Out for Delivery", "Direct Purchase", "Super Admin",
                "Operations Manager", "Customer Service")) {
            STATUS.put(s, INFO);
        }
        for (String s : List.of("Cancelled", "Denied", "Out of Stock", "Failed / Returned", "Inactive", "Outside Limit",
                "Sick Leave", "Deregistered", "Flagged")) {
            STATUS.put(s, DANGER);
        }
        for (String s : List.of("Non-member", "Store Pickup", "Staff", "Standard")) {
            STATUS.put(s, NEUTRAL);
        }
    }

    private Theme() {
    }

    public static Color statusColor(String status) {
        return status == null ? NEUTRAL : STATUS.getOrDefault(status, NEUTRAL);
    }

    /** Status text colour: the status colour darkened so small bold text passes 4.5:1 on tints. */
    public static Color statusTextColor(Color status) {
        return new Color(Math.round(status.getRed() * 0.8f), Math.round(status.getGreen() * 0.8f),
                Math.round(status.getBlue() * 0.8f));
    }

    /** "#RRGGBB" for a theme colour, for use inside Swing HTML labels. */
    public static String hex(Color c) {
        return String.format("#%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue());
    }

    public static Font font(int style, int size) {
        return ThemeTypography.sans(style, size);
    }

    /** Headings and large figures. */
    public static Font display(int size) {
        return ThemeTypography.heading(size);
    }

    /** Order IDs, stock counts and peso amounts. */
    public static Font mono(int style, int size) {
        return ThemeTypography.mono(style, size);
    }

    /** Paints the app canvas: flat Alabaster. */
    public static void paintCanvas(java.awt.Graphics2D g2, int w, int h) {
        g2.setColor(BG);
        g2.fillRect(0, 0, w, h);
    }

    /** Installs Nimbus tuned to the application palette. */
    public static void install() {
        UIManager.put("control", BG);
        UIManager.put("nimbusBase", BRAND);
        UIManager.put("nimbusBlueGrey", BORDER);
        UIManager.put("nimbusFocus", FOCUS);
        UIManager.put("nimbusSelectionBackground", BRAND);
        UIManager.put("nimbusSelectedText", Color.WHITE);
        UIManager.put("nimbusLightBackground", Color.WHITE);
        UIManager.put("text", TEXT);
        UIManager.put("info", Color.WHITE);
        UIManager.put("nimbusOrange", ACCENT);
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (Exception ignored) {
            // fall back to the default Look and Feel
        }
        FontUIResource base = new FontUIResource(font(Font.PLAIN, 13));
        UIManager.getLookAndFeelDefaults().put("defaultFont", base);
        UIManager.put("defaultFont", base);
        UIManager.put("OptionPane.messageFont", base);
        UIManager.put("OptionPane.buttonFont", base);
        UIManager.put("ToolTip.font", new FontUIResource(font(Font.PLAIN, 12)));
        UIManager.put("ScrollBar.width", 12);
        // flat combo boxes and scroll bars on top of Nimbus
        UIManager.put("ComboBoxUI", FlatComboBoxUI.class.getName());
        UIManager.put("ScrollBarUI", FlatScrollBarUI.class.getName());
        UIManager.put("ComboBox.selectionBackground", ACCENT_TINT);
        UIManager.put("ComboBox.selectionForeground", TEXT);
        UIManager.put("ComboBox.background", Color.WHITE);
        UIManager.put("ComboBox.foreground", TEXT);
        UIManager.put("ComboBox.disabledBackground", SURFACE_ALT);
        UIManager.put("ComboBox.disabledForeground", MUTED);
        UIManager.put("ComboBox.buttonBackground", Color.WHITE);
    }
}
