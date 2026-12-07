package com.javarice.gwds.ui.theme;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Window;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JTable;
import javax.swing.JViewport;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.LineBorder;
import javax.swing.border.MatteBorder;
import javax.swing.plaf.FontUIResource;
import javax.swing.text.JTextComponent;

/**
 * Semantic design tokens, dual Light/Dark luxury mode controller, and Look-and-Feel setup.
 * Components should query dynamic getters ({@link #surface()}, {@link #text()}, etc.) at paint
 * time or implement {@link Themed} so toggling between Light and Dark mode updates every open
 * window immediately.
 */
public final class Theme {

    public enum Mode { LIGHT, DARK }

    /** Components that hold cached colors or HTML labels implement this to re-apply on mode switch. */
    public interface Themed {
        void refreshTheme();
    }

    private static final Path MODE_FILE = Path.of(System.getProperty("user.home", "."), ".grovia", "theme.mode");
    private static Mode mode = loadSavedMode();
    private static final List<Runnable> LISTENERS = new ArrayList<>();

    // ---- Static fallback tokens (Light defaults, kept for backward compatibility)
    public static final Color PRIMARY = ThemePalette.INK;
    public static final Color TEXT = ThemePalette.INK;
    public static final Color MUTED = ThemePalette.SLATE_600;
    public static final Color PLACEHOLDER = ThemePalette.SLATE_500;
    public static final Color MUTED_LIGHT = ThemePalette.SLATE_400;
    public static final Color BRAND = ThemePalette.COBALT_SLATE;
    public static final Color MIDNIGHT = ThemePalette.MIDNIGHT_NAVY;
    public static final Color BRAND_DARK = ThemePalette.SLATE_NAVY;
    public static final Color SAPPHIRE = ThemePalette.SAPPHIRE_NAVY;
    public static final Color BRAND_TINT = ThemePalette.BLUE_50;
    public static final Color CHART = ThemePalette.COBALT;
    public static final Color PRIMARY_DARK = ThemePalette.SLATE_NAVY;

    public static final Color ACCENT = ThemePalette.HARVEST_YELLOW;
    public static final Color CHAMPAGNE = ThemePalette.CHAMPAGNE_GOLD;
    public static final Color ACCENT_HOVER = ThemePalette.YELLOW_HOVER;
    public static final Color ACCENT_PRESSED = ThemePalette.YELLOW_PRESSED;
    public static final Color ACCENT_TINT = ThemePalette.YELLOW_TINT;
    public static final Color PRIMARY_LIGHT = ThemePalette.YELLOW_TINT;
    public static final Color FOCUS = ThemePalette.COBALT_SLATE;

    public static final Color BG = ThemePalette.ALABASTER;
    public static final Color SURFACE = ThemePalette.WHITE;
    public static final Color SURFACE_ALT = ThemePalette.WARM_SLATE;
    public static final Color BORDER = ThemePalette.BORDER_LIGHT;
    public static final Color BORDER_HOVER = ThemePalette.BORDER_STRONG;
    public static final Color HAIRLINE = ThemePalette.HAIRLINE_LIGHT;

    public static final Color SIDEBAR = ThemePalette.SLATE_NAVY;
    public static final Color SIDEBAR_HOVER = ThemePalette.NAVY_HOVER;
    public static final Color SIDEBAR_TEXT = ThemePalette.SLATE_400;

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

    public static final int ARC_CARD = 24;
    public static final int ARC_CONTROL = 16;
    public static final int ARC_NAV = 16;

    private static final Map<String, Color> STATUS = new HashMap<>();
    private static final Map<Color, Color> LIGHT_TO_DARK = new IdentityHashMap<>();
    private static final Map<Color, Color> DARK_TO_LIGHT = new IdentityHashMap<>();

    static {
        for (String s : List.of("Member", "Delivered", "Completed", "In Stock", "Verified", "Active", "Delivery",
                "Registered", "Gold", "Resolved", "Revenue", "Client")) {
            STATUS.put(s, SUCCESS);
        }
        for (String s : List.of("Pending", "Pending Verification", "Pending Dispatch", "Low Stock", "Unverified",
                "Off-Duty", "Leave", "Silver", "Open", "Restock Expense", "Operational Expense", "Supplier")) {
            STATUS.put(s, WARNING);
        }
        for (String s : List.of("Preparing", "Out for Delivery", "Direct Purchase", "Super Admin",
                "Operations Manager", "Customer Service", "In Progress", "Administrator", "Rider")) {
            STATUS.put(s, INFO);
        }
        for (String s : List.of("Cancelled", "Denied", "Out of Stock", "Failed / Returned", "Inactive", "Outside Limit",
                "Sick Leave", "Deregistered", "Flagged")) {
            STATUS.put(s, DANGER);
        }
        for (String s : List.of("Non-member", "Store Pickup", "Staff", "Standard")) {
            STATUS.put(s, NEUTRAL);
        }

        mapPair(ThemePalette.ALABASTER, ThemePalette.DARK_CANVAS);
        mapPair(ThemePalette.WHITE, ThemePalette.DARK_SURFACE);
        mapPair(ThemePalette.WARM_SLATE, ThemePalette.DARK_SURFACE_ELEVATED);
        mapPair(ThemePalette.COOL_SLATE, ThemePalette.DARK_SURFACE_ELEVATED);
        mapPair(ThemePalette.STONE, ThemePalette.DARK_STRIPE);
        mapPair(ThemePalette.YELLOW_WASH, ThemePalette.DARK_GOLD_WASH);
        mapPair(ThemePalette.YELLOW_TINT, ThemePalette.DARK_ACCENT_TINT);
        mapPair(ThemePalette.BORDER_LIGHT, ThemePalette.DARK_BORDER);
        mapPair(ThemePalette.BORDER_STRONG, ThemePalette.DARK_BORDER_STRONG);
        mapPair(ThemePalette.HAIRLINE_LIGHT, ThemePalette.DARK_HAIRLINE);
        mapPair(ThemePalette.INK, ThemePalette.DARK_TEXT);
        mapPair(ThemePalette.SLATE_NAVY, ThemePalette.DARK_TEXT);
        mapPair(ThemePalette.SLATE_600, ThemePalette.DARK_MUTED);
        mapPair(ThemePalette.SLATE_500, ThemePalette.DARK_MUTED);
        mapPair(ThemePalette.SLATE_400, ThemePalette.DARK_MUTED_LIGHT);
        mapPair(ThemePalette.COBALT_SLATE, ThemePalette.DARK_BRAND);
        mapPair(ThemePalette.BLUE_50, ThemePalette.DARK_BRAND_TINT);
        mapPair(ThemePalette.DANGER_50, ThemePalette.DARK_DANGER_BG);
        mapPair(ThemePalette.DANGER, ThemePalette.DARK_DANGER_TEXT);
        mapPair(ThemePalette.SUCCESS, ThemePalette.DARK_SUCCESS_TEXT);
        mapPair(ThemePalette.WARNING, ThemePalette.DARK_WARNING_TEXT);
        mapPair(ThemePalette.INFO, ThemePalette.DARK_INFO_TEXT);
        mapPair(ThemePalette.AMBER_TEXT, ThemePalette.CHAMPAGNE_GOLD);
        DARK_TO_LIGHT.putIfAbsent(ThemePalette.ON_DARK_MUTED, ThemePalette.SLATE_600);
    }

    private static void mapPair(Color light, Color dark) {
        LIGHT_TO_DARK.put(light, dark);
        DARK_TO_LIGHT.putIfAbsent(dark, light);
    }

    private Theme() {
    }

    // ---------------------------------------------------------------- Mode API

    private static Mode loadSavedMode() {
        try {
            if (Files.isRegularFile(MODE_FILE)) {
                return Mode.valueOf(Files.readString(MODE_FILE, StandardCharsets.UTF_8).trim());
            }
        } catch (Exception ignored) {
            // fallback to default Light mode
        }
        return Mode.LIGHT;
    }

    private static void saveMode(Mode m) {
        try {
            Files.createDirectories(MODE_FILE.getParent());
            Files.writeString(MODE_FILE, m.name(), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
            // running in a restricted sandbox without home write access
        }
    }

    public static Mode mode() {
        return mode;
    }

    public static boolean isDark() {
        return mode == Mode.DARK;
    }

    public static void toggleMode() {
        setMode(isDark() ? Mode.LIGHT : Mode.DARK);
    }

    /** Switches theme mode globally, updates UIManager tokens, and refreshes all open windows live. */
    public static void setMode(Mode next) {
        if (next == null || mode == next) {
            return;
        }
        Mode prev = mode;
        mode = next;
        saveMode(next);
        syncUiManager();
        for (Window w : Window.getWindows()) {
            applyToTree(w, prev, next);
            w.revalidate();
            w.repaint();
        }
        for (Runnable r : List.copyOf(LISTENERS)) {
            r.run();
        }
    }

    public static void addModeListener(Runnable listener) {
        if (listener != null && !LISTENERS.contains(listener)) {
            LISTENERS.add(listener);
        }
    }

    public static void removeModeListener(Runnable listener) {
        LISTENERS.remove(listener);
    }

    // ---------------------------------------------------------------- Dynamic Tokens

    public static Color canvas() {
        return isDark() ? ThemePalette.DARK_CANVAS : ThemePalette.ALABASTER;
    }

    public static Color topBar() {
        return isDark() ? ThemePalette.DARK_TOPBAR : ThemePalette.WHITE;
    }

    public static Color surface() {
        return isDark() ? ThemePalette.DARK_SURFACE : ThemePalette.WHITE;
    }

    public static Color surfaceAlt() {
        return isDark() ? ThemePalette.DARK_SURFACE_ELEVATED : ThemePalette.WARM_SLATE;
    }

    public static Color stripe() {
        return isDark() ? ThemePalette.DARK_STRIPE : ThemePalette.STONE;
    }

    public static Color rowHover() {
        return isDark() ? ThemePalette.DARK_HOVER : ThemePalette.WARM_SLATE;
    }

    public static Color selectedRow() {
        return isDark() ? ThemePalette.DARK_SELECTED : ThemePalette.YELLOW_TINT;
    }

    public static Color goldWash() {
        return isDark() ? ThemePalette.DARK_GOLD_WASH : ThemePalette.YELLOW_WASH;
    }

    public static Color border() {
        return isDark() ? ThemePalette.DARK_BORDER : ThemePalette.BORDER_LIGHT;
    }

    public static Color borderHover() {
        return isDark() ? ThemePalette.DARK_BORDER_STRONG : ThemePalette.BORDER_STRONG;
    }

    public static Color hairline() {
        return isDark() ? ThemePalette.DARK_HAIRLINE : ThemePalette.HAIRLINE_LIGHT;
    }

    public static Color chartGrid() {
        return isDark() ? ThemePalette.DARK_CHART_GRID : new Color(0xEAE6DD);
    }

    public static Color text() {
        return isDark() ? ThemePalette.DARK_TEXT : ThemePalette.INK;
    }

    public static Color muted() {
        return isDark() ? ThemePalette.DARK_MUTED : ThemePalette.SLATE_600;
    }

    public static Color mutedLight() {
        return isDark() ? ThemePalette.DARK_MUTED_LIGHT : ThemePalette.SLATE_400;
    }

    public static Color placeholder() {
        return isDark() ? ThemePalette.SLATE_400 : ThemePalette.SLATE_500;
    }

    public static Color brand() {
        return isDark() ? ThemePalette.DARK_BRAND : ThemePalette.COBALT_SLATE;
    }

    public static Color brandTint() {
        return isDark() ? ThemePalette.DARK_BRAND_TINT : ThemePalette.BLUE_50;
    }

    public static Color focus() {
        return isDark() ? ThemePalette.CHAMPAGNE_GOLD : ThemePalette.COBALT_SLATE;
    }

    public static Color accentTint() {
        return isDark() ? ThemePalette.DARK_ACCENT_TINT : ThemePalette.YELLOW_TINT;
    }

    public static Color dangerText() {
        return isDark() ? ThemePalette.DARK_DANGER_TEXT : ThemePalette.DANGER;
    }

    public static Color dangerBg() {
        return isDark() ? ThemePalette.DARK_DANGER_BG : ThemePalette.DANGER_50;
    }

    public static Color dangerBorder() {
        return isDark() ? ThemePalette.DARK_DANGER_BORDER : new Color(0xFECACA);
    }

    public static Color successText() {
        return isDark() ? ThemePalette.DARK_SUCCESS_TEXT : ThemePalette.SUCCESS;
    }

    public static Color warningText() {
        return isDark() ? ThemePalette.DARK_WARNING_TEXT : ThemePalette.WARNING;
    }

    public static Color infoText() {
        return isDark() ? ThemePalette.DARK_INFO_TEXT : ThemePalette.INFO;
    }

    // ---------------------------------------------------------------- Tree Updater

    public static Color mapColor(Color c, Mode from, Mode to) {
        if (c == null || from == to) {
            return c;
        }
        Map<Color, Color> map = to == Mode.DARK ? LIGHT_TO_DARK : DARK_TO_LIGHT;
        Color direct = map.get(c);
        if (direct != null) {
            return direct;
        }
        // Fallback match by RGB when a new Color instance with equal RGB was created
        int rgb = c.getRGB();
        for (Map.Entry<Color, Color> e : map.entrySet()) {
            if (e.getKey().getRGB() == rgb) {
                return e.getValue();
            }
        }
        return c;
    }

    private static Border mapBorder(Border b, Mode from, Mode to) {
        if (b == null) {
            return null;
        }
        if (b instanceof CompoundBorder cb) {
            Border out = mapBorder(cb.getOutsideBorder(), from, to);
            Border in = mapBorder(cb.getInsideBorder(), from, to);
            if (out != cb.getOutsideBorder() || in != cb.getInsideBorder()) {
                return BorderFactory.createCompoundBorder(out, in);
            }
            return b;
        }
        if (b instanceof LineBorder lb) {
            Color mapped = mapColor(lb.getLineColor(), from, to);
            if (mapped != lb.getLineColor()) {
                return BorderFactory.createLineBorder(mapped, lb.getThickness(), lb.getRoundedCorners());
            }
            return b;
        }
        if (b instanceof MatteBorder mb) {
            Color mc = mb.getMatteColor();
            Color mapped = mapColor(mc, from, to);
            if (mapped != mc) {
                java.awt.Insets ins = mb.getBorderInsets();
                return BorderFactory.createMatteBorder(ins.top, ins.left, ins.bottom, ins.right, mapped);
            }
        }
        return b;
    }

    private static void applyToTree(Component c, Mode from, Mode to) {
        if (c == null || c instanceof com.javarice.gwds.ui.login.ShowcasePanel
                || c instanceof com.javarice.gwds.ui.components.Toast) {
            return;
        }
        if (c instanceof JComponent jc) {
            if (jc.isBackgroundSet()) {
                Color mappedBg = mapColor(jc.getBackground(), from, to);
                if (mappedBg != jc.getBackground()) {
                    jc.setBackground(mappedBg);
                }
            }
            if (jc.isForegroundSet()) {
                Color mappedFg = mapColor(jc.getForeground(), from, to);
                if (mappedFg != jc.getForeground()) {
                    jc.setForeground(mappedFg);
                }
            }
            if (jc instanceof JTextComponent tc) {
                tc.setCaretColor(text());
                tc.setSelectionColor(accentTint());
                tc.setSelectedTextColor(text());
                tc.setDisabledTextColor(mutedLight());
            } else if (jc instanceof JComboBox<?> cb) {
                cb.setBackground(surface());
                cb.setForeground(text());
            } else if (jc instanceof JTable tb) {
                tb.setBackground(surface());
                tb.setForeground(text());
            } else if (jc instanceof JViewport vp && vp.isOpaque()) {
                Color mapped = mapColor(vp.getBackground(), from, to);
                vp.setBackground(mapped);
            } else if (jc instanceof JScrollPane sp && sp.getBorder() != null) {
                sp.setBorder(mapBorder(sp.getBorder(), from, to));
            }
            Border b = jc.getBorder();
            if (b != null) {
                Border nb = mapBorder(b, from, to);
                if (nb != b) {
                    jc.setBorder(nb);
                }
            }
        }
        if (c instanceof JPanel || c instanceof JViewport || c instanceof JSeparator) {
            // children handled below
        }
        if (c instanceof Container container) {
            for (Component child : container.getComponents()) {
                applyToTree(child, from, to);
            }
        }
        if (c instanceof Themed themed) {
            themed.refreshTheme();
        }
    }

    // ---------------------------------------------------------------- Status & Typography

    public static Color statusColor(String status) {
        if (status == null || status.isEmpty()) {
            return NEUTRAL;
        }
        Color exact = STATUS.get(status);
        if (exact != null) {
            return exact;
        }
        int paren = status.indexOf(" (");
        if (paren > 0) {
            return STATUS.getOrDefault(status.substring(0, paren), NEUTRAL);
        }
        return NEUTRAL;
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

    /** Paints the luxury atmospheric canvas behind frosted glass surfaces. */
    public static void paintCanvas(Graphics2D g2, int w, int h) {
        if (w <= 0 || h <= 0) {
            return;
        }
        Graphics2D ga = (Graphics2D) g2.create();
        ga.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        if (isDark()) {
            ga.setPaint(new java.awt.GradientPaint(0f, 0f, ThemePalette.DARK_CANVAS, w, h, ThemePalette.DARK_TOPBAR));
            ga.fillRect(0, 0, w, h);

            // Whisper-quiet architectural hairline grid behind glass cards
            ga.setColor(ThemePalette.withAlpha(ThemePalette.ON_DARK, 3));
            for (int x = 56; x < w; x += 56) {
                ga.drawLine(x, 0, x, h);
            }
            for (int y = 56; y < h; y += 56) {
                ga.drawLine(0, y, w, y);
            }

            // Atmospheric champagne & royal-sapphire ambient light orbs behind glass cards
            ga.setPaint(new RadialGradientPaint(w * 0.22f, h * 0.16f, Math.max(w, h) * 0.52f,
                    new float[]{0f, 0.5f, 1f},
                    new Color[]{
                        ThemePalette.withAlpha(ThemePalette.CHAMPAGNE_GOLD, 28),
                        ThemePalette.withAlpha(ThemePalette.CHAMPAGNE_GOLD, 9),
                        ThemePalette.withAlpha(ThemePalette.CHAMPAGNE_GOLD, 0)
                    }));
            ga.fillRect(0, 0, w, h);

            ga.setPaint(new RadialGradientPaint(w * 0.86f, h * 0.78f, Math.max(w, h) * 0.58f,
                    new float[]{0f, 0.5f, 1f},
                    new Color[]{
                        ThemePalette.withAlpha(ThemePalette.COBALT, 38),
                        ThemePalette.withAlpha(ThemePalette.COBALT_SLATE, 14),
                        ThemePalette.withAlpha(ThemePalette.DARK_CANVAS, 0)
                    }));
            ga.fillRect(0, 0, w, h);
        } else {
            ga.setPaint(new java.awt.GradientPaint(0f, 0f, ThemePalette.ALABASTER, w, h, ThemePalette.WARM_SLATE));
            ga.fillRect(0, 0, w, h);
            ga.setPaint(new RadialGradientPaint(w * 0.20f, h * 0.14f, Math.max(w, h) * 0.5f,
                    new float[]{0f, 1f},
                    new Color[]{
                        ThemePalette.withAlpha(ThemePalette.HARVEST_YELLOW, 18),
                        ThemePalette.withAlpha(ThemePalette.HARVEST_YELLOW, 0)
                    }));
            ga.fillRect(0, 0, w, h);
            ga.setPaint(new RadialGradientPaint(w * 0.85f, h * 0.82f, Math.max(w, h) * 0.55f,
                    new float[]{0f, 1f},
                    new Color[]{
                        ThemePalette.withAlpha(ThemePalette.COBALT, 11),
                        ThemePalette.withAlpha(ThemePalette.COBALT, 0)
                    }));
            ga.fillRect(0, 0, w, h);
        }
        ga.dispose();
    }

    /** Removes the 1px viewport outline Nimbus paints around transparent JScrollPanes. */
    public static void stripScrollPaneChrome(JScrollPane sp) {
        if (sp == null) {
            return;
        }
        sp.setUI(new javax.swing.plaf.basic.BasicScrollPaneUI());
        sp.setBorder(null);
        sp.setViewportBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
    }

    /** Installs Nimbus tuned to the application palette. */
    public static void install() {
        syncUiManager();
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
        UIManager.put("ComboBoxUI", FlatComboBoxUI.class.getName());
        UIManager.put("ScrollBarUI", FlatScrollBarUI.class.getName());
        syncUiManager();
    }

    private static void syncUiManager() {
        UIManager.put("control", canvas());
        UIManager.put("nimbusBase", isDark() ? ThemePalette.SAPPHIRE_NAVY : ThemePalette.COBALT_SLATE);
        UIManager.put("nimbusBlueGrey", border());
        UIManager.put("nimbusFocus", focus());
        UIManager.put("nimbusSelectionBackground", ThemePalette.COBALT_SLATE);
        UIManager.put("nimbusSelectedText", Color.WHITE);
        UIManager.put("nimbusLightBackground", surface());
        UIManager.put("text", text());
        UIManager.put("info", surface());
        UIManager.put("infoText", text());
        UIManager.put("ToolTip.background", surface());
        UIManager.put("ToolTip.foreground", text());
        UIManager.put("nimbusOrange", ACCENT);
        UIManager.put("ComboBox.selectionBackground", accentTint());
        UIManager.put("ComboBox.selectionForeground", text());
        UIManager.put("ComboBox.background", surface());
        UIManager.put("ComboBox.foreground", text());
        UIManager.put("ComboBox.disabledBackground", surfaceAlt());
        UIManager.put("ComboBox.disabledForeground", muted());
        UIManager.put("ComboBox.buttonBackground", surface());
        UIManager.put("OptionPane.background", surface());
        UIManager.put("OptionPane.messageForeground", text());
        UIManager.put("Panel.background", canvas());
    }
}
