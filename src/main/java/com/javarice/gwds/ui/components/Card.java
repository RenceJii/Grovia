package com.javarice.gwds.ui.components;

import com.javarice.gwds.ui.theme.Theme;
import java.awt.LayoutManager;

/**
 * The standard content surface: a white {@link RoundedPanel} with a 1px light border.
 */
public class Card extends RoundedPanel {

    public Card(LayoutManager layout) {
        this(layout, Theme.SPACE_MD);
    }

    public Card(LayoutManager layout, int padding) {
        super(layout, Theme.SURFACE, Theme.BORDER, Theme.ARC_CARD, padding);
    }

    /** Clickable cards: the border darkens on hover. */
    public void setHoverLift(boolean enabled) {
        if (enabled) {
            setHoverBorder(Theme.BRAND);
        }
    }
}
