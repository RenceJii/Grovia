package com.javarice.gwds.ui.components;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Insets;
import javax.swing.JTextArea;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicTextAreaUI;
import javax.swing.text.View;

/**
 * Read-only text that wraps at word boundaries (a plain JLabel only wraps through HTML). It is
 * transparent, not focusable, and sizes its height for the width it is given, or for
 * {@code wrapWidth} before it has been laid out.
 */
public class WrapText extends JTextArea {

    private final int wrapWidth;

    public WrapText(String text, Font font, Color color) {
        this(text, font, color, 380);
    }

    public WrapText(String text, Font font, Color color, int wrapWidth) {
        super(text);
        this.wrapWidth = wrapWidth;
        setUI(new BasicTextAreaUI()); // Nimbus would paint an opaque white box behind the text
        setFont(font);
        setForeground(color);
        setLineWrap(true);
        setWrapStyleWord(true);
        setEditable(false);
        setFocusable(false);
        setOpaque(false);
        setBackground(new Color(0, 0, 0, 0));
        setBorder(new EmptyBorder(0, 0, 0, 0));
        setHighlighter(null);
    }

    @Override
    public Dimension getPreferredSize() {
        int w = getWidth() > 0 ? getWidth() : wrapWidth;
        Insets in = getInsets();
        View root = getUI().getRootView(this);
        root.setSize(Math.max(1, w - in.left - in.right), Integer.MAX_VALUE);
        int h = (int) Math.ceil(root.getPreferredSpan(View.Y_AXIS)) + in.top + in.bottom;
        return new Dimension(w, h);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(wrapWidth, getPreferredSize().height);
    }
}
