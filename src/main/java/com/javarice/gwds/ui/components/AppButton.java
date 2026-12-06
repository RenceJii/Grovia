package com.javarice.gwds.ui.components;

import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.ui.theme.ThemePalette;
import com.javarice.gwds.ui.theme.ThemeTypography;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.geom.RoundRectangle2D;
import javax.swing.ButtonModel;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicButtonUI;

/**
 * Unified Grovia button used across every console, dialog, toolbar, and auth screen.
 * <ul>
 *   <li>{@code PRIMARY} / {@code ACCENT}: warm gold gradient (#F59E0B to #D97706) with hover interpolation.</li>
 *   <li>{@code DARK}: deep midnight-to-sapphire gradient with subtle champagne-gold border.</li>
 *   <li>{@code SECONDARY}: crisp porcelain white-to-ivory surface with hairline border.</li>
 *   <li>{@code DANGER}: clean rose-tinted outline button for destructive actions.</li>
 *   <li>{@code GHOST}: borderless royal-navy action with soft warm pill hover.</li>
 * </ul>
 */
public class AppButton extends JButton {

    public enum Variant { PRIMARY, SECONDARY, DANGER, GHOST, ACCENT, DARK }

    private static final int ARC = Theme.ARC_CONTROL;
    private static final int DEFAULT_HEIGHT = 38;
    private static final int COMPACT_HEIGHT = 32;

    private final Variant variant;
    private int minHeight = DEFAULT_HEIGHT;
    private float hover;          // 0 = resting, 1 = fully hovered (animated)
    private final Timer animator;

    public AppButton(String text, Variant variant) {
        super(text);
        this.variant = variant;
        setUI(new BasicButtonUI());
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setFont(Theme.font(Font.BOLD, 13));
        setBorder(new EmptyBorder(8, 16, 8, 16));
        setIconTextGap(Theme.SPACE_SM);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        animator = new Timer(15, e -> stepAnimation());
        getModel().addChangeListener(e -> {
            if (isDisplayable() && !animator.isRunning()) {
                animator.start();
            }
            repaint();
        });
    }

    /** Switches this button to a compact inline footprint (32 px tall, tighter padding) for cards & table toolbars. */
    public AppButton compact() {
        this.minHeight = COMPACT_HEIGHT;
        setFont(Theme.font(Font.BOLD, 12));
        setBorder(new EmptyBorder(6, 12, 6, 12));
        revalidate();
        return this;
    }

    private void stepAnimation() {
        float target = isEnabled() && getModel().isRollover() ? 1f : 0f;
        hover += (target - hover) * 0.32f;
        if (Math.abs(target - hover) < 0.02f) {
            hover = target;
            animator.stop();
        }
        repaint();
    }

    protected float hoverProgress() {
        return hover;
    }

    @Override
    public void removeNotify() {
        animator.stop();
        super.removeNotify();
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled) {
            hover = 0;
            animator.stop();
        }
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        Icon icon = getIcon();
        int content = fm.stringWidth(getText()) + (icon == null ? 0 : icon.getIconWidth() + getIconTextGap());
        int w = content + getInsets().left + getInsets().right;
        int h = Math.max(minHeight, fm.getHeight() + getInsets().top + getInsets().bottom);
        return new Dimension(w, h);
    }

    private StyleSpec resolveStyle(boolean enabled, boolean pressed, float h) {
        boolean dark = Theme.isDark();
        if (!enabled) {
            Color fill = Theme.surfaceAlt();
            return new StyleSpec(fill, fill, Theme.mutedLight(), Theme.border(), null);
        }
        switch (variant) {
            case PRIMARY:
            case ACCENT: {
                if (pressed) {
                    return new StyleSpec(Theme.ACCENT_PRESSED, Theme.ACCENT_PRESSED, ThemePalette.INK, ThemePalette.GOLD_BORDER, null);
                }
                Color top = ThemePalette.blend(ThemePalette.HARVEST_YELLOW, ThemePalette.GOLD_TOP_HOVER, hover);
                Color bottom = ThemePalette.blend(ThemePalette.YELLOW_HOVER, ThemePalette.GOLD_BOTTOM_HOVER, hover);
                Color border = ThemePalette.blend(ThemePalette.GOLD_BORDER, ThemePalette.YELLOW_HOVER, hover);
                return new StyleSpec(top, bottom, ThemePalette.INK, border, new Color(255, 255, 255, 64));
            }
            case DARK: {
                if (pressed) {
                    return new StyleSpec(Theme.MIDNIGHT, Theme.BRAND_DARK, Color.WHITE, Theme.CHAMPAGNE, null);
                }
                Color top = ThemePalette.blend(dark ? ThemePalette.SAPPHIRE_NAVY : Theme.MIDNIGHT, Theme.BRAND_DARK, hover);
                Color bottom = ThemePalette.blend(dark ? ThemePalette.COBALT_SLATE : Theme.SAPPHIRE, ThemePalette.COBALT_SLATE, hover);
                Color border = ThemePalette.withAlpha(Theme.CHAMPAGNE, Math.round((dark ? 130 : 90) + 70 * hover));
                return new StyleSpec(top, bottom, Color.WHITE, border, new Color(255, 255, 255, 26));
            }
            case DANGER: {
                if (dark) {
                    if (pressed) {
                        return new StyleSpec(new Color(0x45121B), new Color(0x3B1018), ThemePalette.DARK_DANGER_TEXT, new Color(0xB91C1C), null);
                    }
                    Color top = ThemePalette.blend(ThemePalette.DARK_DANGER_BG, new Color(0x3D1820), hover);
                    Color bottom = ThemePalette.blend(new Color(0x221015), new Color(0x33141B), hover);
                    Color border = ThemePalette.blend(ThemePalette.DARK_DANGER_BORDER, new Color(0xDC2626), hover);
                    return new StyleSpec(top, bottom, ThemePalette.DARK_DANGER_TEXT, border, new Color(255, 255, 255, 14));
                }
                if (pressed) {
                    return new StyleSpec(new Color(0xFEE2E2), new Color(0xFECACA), new Color(0x991B1B), new Color(0xF87171), null);
                }
                Color top = ThemePalette.blend(Color.WHITE, new Color(0xFEF2F2), hover);
                Color bottom = ThemePalette.blend(new Color(0xFFF9F9), new Color(0xFEE2E2), hover);
                Color border = ThemePalette.blend(new Color(0xFECACA), new Color(0xF87171), hover);
                return new StyleSpec(top, bottom, new Color(0xB91C1C), border, null);
            }
            case GHOST: {
                if (dark) {
                    if (pressed) {
                        Color fill = new Color(229, 169, 59, 32);
                        return new StyleSpec(fill, fill, Theme.CHAMPAGNE, null, null);
                    }
                    Color fill = ThemePalette.withAlpha(Theme.CHAMPAGNE, Math.round(hover * 22));
                    Color txt = ThemePalette.blend(ThemePalette.DARK_BRAND, Theme.CHAMPAGNE, hover);
                    return new StyleSpec(fill, fill, txt, null, null);
                }
                if (pressed) {
                    Color fill = new Color(30, 58, 138, 22);
                    return new StyleSpec(fill, fill, ThemePalette.COBALT_SLATE, null, null);
                }
                Color fill = ThemePalette.withAlpha(ThemePalette.COBALT_SLATE, Math.round(hover * 16));
                return new StyleSpec(fill, fill, ThemePalette.COBALT_SLATE, null, null);
            }
            default: { // SECONDARY
                if (dark) {
                    if (pressed) {
                        return new StyleSpec(ThemePalette.DARK_SURFACE_ELEVATED, ThemePalette.DARK_SURFACE,
                                ThemePalette.DARK_TEXT, ThemePalette.CHAMPAGNE_GOLD, null);
                    }
                    Color top = ThemePalette.blend(new Color(22, 36, 62, 220), new Color(30, 48, 82, 240), hover);
                    Color bottom = ThemePalette.blend(new Color(14, 24, 43, 235), ThemePalette.DARK_SURFACE_ELEVATED, hover);
                    Color border = ThemePalette.blend(new Color(255, 255, 255, 36), ThemePalette.CHAMPAGNE_GOLD, hover * 0.45f);
                    Color text = ThemePalette.blend(ThemePalette.DARK_TEXT, Theme.CHAMPAGNE, hover * 0.55f);
                    return new StyleSpec(top, bottom, text, border, new Color(255, 255, 255, 26));
                }
                if (pressed) {
                    return new StyleSpec(ThemePalette.WARM_SLATE, ThemePalette.STONE, ThemePalette.INK, ThemePalette.BORDER_STRONG, null);
                }
                Color top = Color.WHITE;
                Color bottom = ThemePalette.blend(ThemePalette.ALABASTER, ThemePalette.WARM_SLATE, hover);
                Color border = ThemePalette.blend(ThemePalette.BORDER_LIGHT, ThemePalette.BORDER_STRONG, hover);
                Color text = ThemePalette.blend(ThemePalette.INK, ThemePalette.COBALT_SLATE, hover);
                return new StyleSpec(top, bottom, text, border, new Color(255, 255, 255, 180));
            }
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        ThemeTypography.smooth(g2);
        ButtonModel m = getModel();
        boolean enabled = isEnabled();
        boolean pressed = enabled && m.isArmed() && m.isPressed();
        float w = getWidth() - 1f;
        float h = getHeight() - 1f;
        RoundRectangle2D body = new RoundRectangle2D.Float(0.5f, 0.5f, w, h, ARC, ARC);

        StyleSpec s = resolveStyle(enabled, pressed, h);
        Paint fillPaint = s.top.equals(s.bottom) ? s.top : new GradientPaint(0f, 0f, s.top, 0f, h, s.bottom);
        g2.setPaint(fillPaint);
        g2.fill(body);

        if (s.highlight != null) {
            g2.setColor(s.highlight);
            g2.setStroke(new BasicStroke(1f));
            g2.drawLine(ARC / 2, 1, getWidth() - ARC / 2, 1);
        }
        if (s.border != null) {
            g2.setColor(s.border);
            g2.setStroke(new BasicStroke(1f));
            g2.draw(body);
        }
        if (isFocusOwner() && enabled) {
            g2.setColor(Theme.focus());
            g2.setStroke(new BasicStroke(2f));
            g2.draw(new RoundRectangle2D.Float(2f, 2f, w - 3f, h - 3f, ARC - 4, ARC - 4));
        }

        // icon + label, centred
        g2.setFont(getFont());
        FontMetrics fm = g2.getFontMetrics();
        Icon icon = getIcon();
        int textW = fm.stringWidth(getText());
        int contentW = textW + (icon == null ? 0 : icon.getIconWidth() + getIconTextGap());
        int x = (getWidth() - contentW) / 2;
        if (icon != null) {
            icon.paintIcon(this, g2, x, (getHeight() - icon.getIconHeight()) / 2);
            x += icon.getIconWidth() + getIconTextGap();
        }
        g2.setColor(s.text);
        g2.drawString(getText(), x, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
        g2.dispose();
    }

    private record StyleSpec(Color top, Color bottom, Color text, Color border, Color highlight) {
    }
}
