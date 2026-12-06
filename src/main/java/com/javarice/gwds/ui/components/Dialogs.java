package com.javarice.gwds.ui.components;

import com.javarice.gwds.ui.theme.Theme;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

/**
 * Standard themed confirmation and message dialogs matching Light and Dark modes.
 */
public final class Dialogs {

    private Dialogs() {
    }

    /** Confirmation dialog; Cancel is on the left (safe default), confirm action on the right. */
    public static boolean confirm(Component parent, String title, String message, String confirmLabel) {
        AtomicBoolean confirmed = new AtomicBoolean(false);
        Window owner = parent instanceof Window ? (Window) parent
                : (parent == null ? null : SwingUtilities.getWindowAncestor(parent));
        JDialog dialog = new JDialog(owner, title, JDialog.ModalityType.APPLICATION_MODAL);
        boolean danger = confirmLabel != null && (confirmLabel.toLowerCase().contains("delete")
                || confirmLabel.toLowerCase().contains("cancel")
                || confirmLabel.toLowerCase().contains("deny")
                || confirmLabel.toLowerCase().contains("fail")
                || confirmLabel.toLowerCase().contains("clear"));

        AppButton cancel = new AppButton("Cancel", AppButton.Variant.SECONDARY);
        AppButton ok = new AppButton(confirmLabel, danger ? AppButton.Variant.DANGER : AppButton.Variant.PRIMARY);
        cancel.addActionListener(e -> dialog.dispose());
        ok.addActionListener(e -> {
            confirmed.set(true);
            dialog.dispose();
        });

        buildDialog(dialog, title, message, danger ? Theme.dangerText() : Theme.ACCENT, cancel, ok);
        dialog.getRootPane().setDefaultButton(cancel);
        dialog.setVisible(true);
        return confirmed.get();
    }

    public static void error(Component parent, String title, String message) {
        showMessage(parent, title, message, Theme.dangerText());
    }

    public static void info(Component parent, String title, String message) {
        showMessage(parent, title, message, Theme.brand());
    }

    private static void showMessage(Component parent, String title, String message, Color stripeColor) {
        Window owner = parent instanceof Window ? (Window) parent
                : (parent == null ? null : SwingUtilities.getWindowAncestor(parent));
        JDialog dialog = new JDialog(owner, title, JDialog.ModalityType.APPLICATION_MODAL);
        AppButton ok = new AppButton("OK", AppButton.Variant.PRIMARY);
        ok.addActionListener(e -> dialog.dispose());
        buildDialog(dialog, title, message, stripeColor, ok);
        dialog.getRootPane().setDefaultButton(ok);
        dialog.setVisible(true);
    }

    private static void buildDialog(JDialog dialog, String title, String message, Color accent, AppButton... buttons) {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.surface());

        JPanel stripe = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setPaint(new GradientPaint(0f, 0f, accent, getWidth(), 0f, Theme.ACCENT_HOVER));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.dispose();
            }
        };
        stripe.setPreferredSize(new Dimension(10, 4));
        root.add(stripe, BorderLayout.NORTH);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(new EmptyBorder(20, 24, 18, 24));
        JLabel heading = new JLabel(title);
        heading.setFont(Theme.font(Font.BOLD, 17));
        heading.setForeground(Theme.text());
        heading.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel text = new JLabel(Toast.html(message, 360));
        text.setFont(Theme.font(Font.PLAIN, 13));
        text.setForeground(Theme.muted());
        text.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(heading);
        body.add(Box.createVerticalStrut(8));
        body.add(text);
        root.add(body, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        footer.setBackground(Theme.canvas());
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.border()),
                new EmptyBorder(12, 24, 12, 24)));
        for (AppButton b : buttons) {
            footer.add(b);
        }
        root.add(footer, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.pack();
        Dimension d = dialog.getSize();
        dialog.setSize(new Dimension(Math.max(440, d.width + 16), Math.max(175, d.height + 8)));
        dialog.setLocationRelativeTo(dialog.getOwner());
    }
}
