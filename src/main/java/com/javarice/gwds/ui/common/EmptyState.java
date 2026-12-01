package com.javarice.gwds.ui.common;

import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.theme.Theme;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.RenderingHints;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/**
 * Friendly placeholder shown instead of an empty table.
 */
public class EmptyState extends JPanel {

    private final JLabel title = new JLabel("", SwingConstants.CENTER);
    private final JLabel hint = new JLabel("", SwingConstants.CENTER);
    private final AppButton action;

    public EmptyState(String actionLabel, AppButton.Variant variant, Runnable onAction) {
        super(new GridBagLayout());
        setBackground(Color.WHITE);
        JPanel box = new JPanel();
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        JComponent icon = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.PRIMARY_LIGHT);
                g2.fillOval(0, 0, 64, 64);
                g2.setColor(Theme.PRIMARY);
                g2.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawRoundRect(18, 20, 28, 26, 6, 6);
                g2.drawLine(18, 29, 46, 29);
                g2.drawLine(26, 20, 26, 16);
                g2.drawLine(38, 20, 38, 16);
                g2.dispose();
            }
        };
        Dimension d = new Dimension(64, 64);
        icon.setPreferredSize(d);
        icon.setMaximumSize(d);
        icon.setAlignmentX(Component.CENTER_ALIGNMENT);
        title.setFont(Theme.font(Font.BOLD, 16));
        title.setForeground(Theme.TEXT);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);
        hint.setFont(Theme.font(Font.PLAIN, 13));
        hint.setForeground(Theme.MUTED);
        hint.setAlignmentX(Component.CENTER_ALIGNMENT);
        action = new AppButton(actionLabel, variant);
        action.setAlignmentX(Component.CENTER_ALIGNMENT);
        action.addActionListener(e -> onAction.run());
        box.add(icon);
        box.add(Box.createVerticalStrut(14));
        box.add(title);
        box.add(Box.createVerticalStrut(4));
        box.add(hint);
        box.add(Box.createVerticalStrut(16));
        box.add(action);
        add(box);
    }

    /** Hides the action button (for roles that may not add records here). */
    public void setActionVisible(boolean visible) {
        action.setVisible(visible);
    }

    public void setTexts(String titleText, String hintText) {
        title.setText(titleText);
        hint.setText(hintText);
    }

    public String getTitleText() {
        return title.getText();
    }
}
