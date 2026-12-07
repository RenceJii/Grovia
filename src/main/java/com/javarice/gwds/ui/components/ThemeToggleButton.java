package com.javarice.gwds.ui.components;

import com.javarice.gwds.ui.theme.Theme;

/**
 * Compact luxury Light/Dark theme switch button synchronized with {@link Theme}.
 */
public class ThemeToggleButton extends AppButton implements Theme.Themed {

    private final Runnable modeListener = this::syncLabelAndIcon;

    public ThemeToggleButton() {
        super("", Variant.SECONDARY);
        compact();
        setRequestFocusEnabled(false);
        setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        addActionListener(e -> Theme.toggleMode());
        syncLabelAndIcon();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        Theme.addModeListener(modeListener);
        syncLabelAndIcon();
    }

    @Override
    public void removeNotify() {
        Theme.removeModeListener(modeListener);
        super.removeNotify();
    }

    @Override
    public void refreshTheme() {
        syncLabelAndIcon();
    }

    private void syncLabelAndIcon() {
        boolean dark = Theme.isDark();
        setText(dark ? "Light Mode" : "Dark Mode");
        setIcon(Glyphs.of(dark ? "sun" : "moon", dark ? Theme.CHAMPAGNE : Theme.brand(), 14));
        setToolTipText(dark ? "Switch to Warm Alabaster Light Mode" : "Switch to Obsidian Midnight Dark Mode");
        repaint();
    }
}
