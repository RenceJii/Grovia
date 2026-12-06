package com.javarice.gwds.ui.components;

import com.javarice.gwds.ui.theme.Theme;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import javax.swing.JButton;
import javax.swing.JPasswordField;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicPasswordFieldUI;

/**
 * Password input in the {@link ModernTextField} style, with an eye button that shows or hides
 * the characters. The button fills the field's right edge, which the field's padding keeps clear.
 */
public class ModernPasswordField extends JPasswordField implements Theme.Themed {

    private static final char MASK = '•';
    private static final int EYE_WIDTH = 36;
    private final JButton eye = new JButton();
    private boolean shown;
    private String placeholder;

    public ModernPasswordField(String placeholder) {
        this();
        setPlaceholder(placeholder);
    }

    public ModernPasswordField() {
        setUI(new BasicPasswordFieldUI());
        ModernTextField.style(this);
        setEchoChar(MASK);
        setBorder(new EmptyBorder(9, 12, 9, EYE_WIDTH + 4));
        setPreferredSize(new Dimension(200, 38));

        eye.setUI(new BasicButtonUI());
        eye.setContentAreaFilled(false);
        eye.setBorderPainted(false);
        eye.setFocusPainted(false);
        eye.setOpaque(false);
        eye.setBorder(new EmptyBorder(0, 8, 0, 8));
        eye.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        eye.setName("password.toggle");
        eye.addActionListener(e -> {
            setShown(!shown);
            requestFocusInWindow();
        });
        add(eye);
        setShown(false);
    }

    /** Grey hint shown while the field is empty. */
    public void setPlaceholder(String placeholder) {
        this.placeholder = placeholder;
        repaint();
    }

    public void setShown(boolean shown) {
        this.shown = shown;
        setEchoChar(shown ? (char) 0 : MASK);
        String what = shown ? "Hide password" : "Show password";
        eye.setIcon(Glyphs.of(shown ? "eye-off" : "eye", Theme.muted(), 18));
        eye.setToolTipText(what);
        eye.getAccessibleContext().setAccessibleName(what);
    }

    @Override
    public void refreshTheme() {
        eye.setIcon(Glyphs.of(shown ? "eye-off" : "eye", Theme.muted(), 18));
    }

    /** The eye button fills the right edge of the field. */
    @Override
    public void doLayout() {
        eye.setBounds(getWidth() - EYE_WIDTH - 2, 1, EYE_WIDTH, getHeight() - 2);
    }

    @Override
    protected void paintComponent(Graphics g) {
        ModernTextField.paintFieldBackground(g, this, isFocusOwner());
        super.paintComponent(g);
        ModernTextField.paintPlaceholder(g, this, placeholder);
    }
}
