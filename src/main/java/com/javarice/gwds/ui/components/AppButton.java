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
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.ButtonModel;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicButtonUI;

/**
 * Flat GROVIA button, painted by the application (independent of the Look and Feel).
 * <ul>
 *   <li>Normal: solid fill, or white with a 1px border for secondary actions.</li>
 *   <li>Hover: fill or border shifts over 150 ms.</li>
 *   <li>Pressed: one step darker.</li>
 *   <li>Keyboard focus: a 2px cobalt ring inside the edge.</li>
 *   <li>Disabled: slate fill and text, no hover.</li>
 * </ul>
 * Listeners, doClick() and setEnabled() behave like any JButton. An optional icon (setIcon)
 * is drawn left of the label. {@link PrimaryButton} is the amber variant.
 */
public class AppButton extends JButton {

    public enum Variant { PRIMARY, SECONDARY, DANGER, GHOST, ACCENT, DARK }

    private static final int ARC = Theme.ARC_CONTROL;
    private static final int HEIGHT = 38;

    private Variant variant;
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
            if (!animator.isRunning()) {
                animator.start();
            }
            repaint();
        });
    }

    public void setVariant(Variant variant) {
        this.variant = variant;
        repaint();
    }

    private void stepAnimation() {
        float target = isEnabled() && getModel().isRollover() ? 1f : 0f;
        hover += (target - hover) * 0.3f;
        if (Math.abs(target - hover) < 0.02f) {
            hover = target;
            animator.stop();
        }
        repaint();
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled) {
            hover = 0;
        }
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        Icon icon = getIcon();
        int content = fm.stringWidth(getText()) + (icon == null ? 0 : icon.getIconWidth() + getIconTextGap());
        int w = content + getInsets().left + getInsets().right;
        int h = Math.max(HEIGHT, fm.getHeight() + getInsets().top + getInsets().bottom);
        return new Dimension(w, h);
    }

    /** Fill, text and border (nullable) for the current variant and state. */
    private Color[] palette(boolean pressed) {
        switch (variant) {
            case PRIMARY:
            case ACCENT:
                return new Color[]{pressed ? Theme.ACCENT_PRESSED : ThemePalette.blend(Theme.ACCENT, Theme.ACCENT_HOVER, hover),
                    ThemePalette.INK, null};
            case DARK:
                return new Color[]{pressed ? Theme.BRAND_DARK : ThemePalette.blend(Theme.BRAND, ThemePalette.NAVY_HOVER, hover),
                    Color.WHITE, null};
            case DANGER:
                return new Color[]{pressed ? new Color(0xFEE2E2) : ThemePalette.blend(Color.WHITE, Theme.DANGER_LIGHT, hover),
                    new Color(0xB91C1C), new Color(0xFECACA)};
            case GHOST:
                return new Color[]{pressed ? Theme.BORDER
                        : ThemePalette.blend(ThemePalette.withAlpha(Theme.SURFACE_ALT, 0), Theme.SURFACE_ALT, hover),
                    Theme.BRAND, null};
            default: // SECONDARY
                return new Color[]{pressed ? Theme.SURFACE_ALT : Color.WHITE, Theme.BRAND,
                    ThemePalette.blend(Theme.BORDER, Theme.BORDER_HOVER, hover)};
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

        Color[] c = enabled ? palette(pressed) : new Color[]{Theme.SURFACE_ALT, Theme.MUTED_LIGHT, Theme.BORDER};
        g2.setColor(c[0]);
        g2.fill(body);
        if (c[2] != null) {
            g2.setColor(c[2]);
            g2.setStroke(new BasicStroke(1f));
            g2.draw(body);
        }
        if (isFocusOwner() && enabled) {
            g2.setColor(Theme.FOCUS);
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
        g2.setColor(c[1]);
        g2.drawString(getText(), x, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
        g2.dispose();
    }
}
