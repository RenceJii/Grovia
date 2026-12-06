package com.javarice.gwds.ui.components;

import com.javarice.gwds.ui.theme.Theme;
import java.awt.Color;
import java.awt.LayoutManager;

/**
 * The standard content surface: a {@link RoundedPanel} that tracks Light/Dark mode automatically
 * unless an explicit fill/border override is set.
 */
public class Card extends RoundedPanel {

    private Color customFill;
    private Color customBorder;

    public Card(LayoutManager layout) {
        this(layout, Theme.SPACE_MD);
    }

    public Card(LayoutManager layout, int padding) {
        super(layout, null, null, Theme.ARC_CARD, padding);
    }

    @Override
    public void setFill(Color fill) {
        this.customFill = fill;
        super.setFill(fill);
    }

    @Override
    public void setBorderColor(Color borderColor) {
        this.customBorder = borderColor;
        super.setBorderColor(borderColor);
    }

    @Override
    protected boolean glassEffect() {
        return true;
    }

    @Override
    protected Color currentFill() {
        return customFill;
    }

    @Override
    protected Color currentBorderColor() {
        return customBorder != null ? customBorder : Theme.border();
    }
}
