package com.javarice.gwds.ui.components;

import com.javarice.gwds.ui.theme.Theme;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;

/**
 * Non-blocking notification shown in the top-right corner of the window.
 */
public final class Toast extends JPanel {

    public enum Kind { SUCCESS, ERROR, INFO }

    /** Last message shown (read by the automated UI test). */
    private static volatile String lastMessage = "";
    private static volatile Kind lastKind = Kind.INFO;

    private final Kind kind;
    private float alpha = 1f;
    private Timer slideTimer;
    private Timer fadeTimer;
    private Timer lifeTimer;

    private Toast(String message, Kind kind) {
        super(new BorderLayout(12, 0));
        this.kind = kind;
        setOpaque(false);
        setBorder(new EmptyBorder(14, 46, 14, 18));
        JLabel label = new JLabel("<html><body style='width:300px'>" + escape(message) + "</body></html>");
        label.setForeground(Color.WHITE);
        label.setFont(Theme.font(Font.PLAIN, 13));
        add(label, BorderLayout.CENTER);
        getAccessibleContext().setAccessibleName((kind == Kind.ERROR ? "Error: " : "") + message);
    }

    private void dismissTimers() {
        if (slideTimer != null) {
            slideTimer.stop();
        }
        if (lifeTimer != null) {
            lifeTimer.stop();
        }
        if (fadeTimer != null) {
            fadeTimer.stop();
        }
    }

    @Override
    public void removeNotify() {
        dismissTimers();
        super.removeNotify();
    }

    public static String lastMessage() {
        return lastMessage;
    }

    public static Kind lastKind() {
        return lastKind;
    }

    public static void success(Component anchor, String message) {
        show(anchor, message, Kind.SUCCESS);
    }

    public static void error(Component anchor, String message) {
        show(anchor, message, Kind.ERROR);
    }

    public static void info(Component anchor, String message) {
        show(anchor, message, Kind.INFO);
    }

    /** Dismisses any visible toast in the anchor's window (e.g., on page navigation). */
    public static void dismissAll(Component anchor) {
        if (anchor == null) {
            return;
        }
        JRootPane root = anchor instanceof JRootPane ? (JRootPane) anchor : SwingUtilities.getRootPane(anchor);
        if (root == null) {
            return;
        }
        JLayeredPane layers = root.getLayeredPane();
        boolean removed = false;
        for (Component c : layers.getComponentsInLayer(JLayeredPane.POPUP_LAYER)) {
            if (c instanceof Toast oldToast) {
                oldToast.dismissTimers();
                layers.remove(oldToast);
                removed = true;
            }
        }
        if (removed) {
            layers.repaint();
        }
    }

    private static void show(Component anchor, String message, Kind kind) {
        lastMessage = message;
        lastKind = kind;
        JRootPane root = anchor instanceof JRootPane ? (JRootPane) anchor : SwingUtilities.getRootPane(anchor);
        if (root == null) {
            return;
        }
        JLayeredPane layers = root.getLayeredPane();
        for (Component c : layers.getComponentsInLayer(JLayeredPane.POPUP_LAYER)) {
            if (c instanceof Toast oldToast) {
                oldToast.dismissTimers();
                layers.remove(oldToast);
            }
        }
        Toast toast = new Toast(message, kind);
        Dimension d = toast.getPreferredSize();
        int targetX = Math.max(10, layers.getWidth() - d.width - 28);
        toast.setBounds(layers.getWidth(), 72, d.width, d.height); // starts off-screen, slides in
        layers.add(toast, JLayeredPane.POPUP_LAYER);
        Timer slide = new Timer(15, null);
        toast.slideTimer = slide;
        slide.addActionListener(e -> {
            if (!toast.isDisplayable()) {
                slide.stop();
                return;
            }
            int x = toast.getX();
            int nx = x + (int) Math.floor((targetX - x) * 0.3);
            if (Math.abs(targetX - nx) < 2) {
                nx = targetX;
                slide.stop();
            }
            toast.setLocation(nx, 72);
        });
        slide.start();
        layers.revalidate();
        layers.repaint();

        Timer fade = new Timer(30, null);
        toast.fadeTimer = fade;
        fade.addActionListener(e -> {
            if (!toast.isDisplayable()) {
                fade.stop();
                return;
            }
            toast.alpha -= 0.07f;
            if (toast.alpha <= 0) {
                fade.stop();
                layers.remove(toast);
                layers.repaint();
            } else {
                toast.repaint();
            }
        });
        Timer life = new Timer(kind == Kind.ERROR ? 5000 : 3200, e -> {
            if (toast.isDisplayable()) {
                fade.start();
            }
        });
        toast.lifeTimer = life;
        life.setRepeats(false);
        life.start();
        toast.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                life.stop();
                fade.start();
            }
        });
    }

    @Override
    public void paint(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setComposite(AlphaComposite.SrcOver.derive(Math.max(0f, alpha)));
        super.paint(g2);
        g2.dispose();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        // light versions of the status colours read well on Deep Midnight / Sapphire
        Color accent = kind == Kind.SUCCESS ? Theme.CHAMPAGNE
                : com.javarice.gwds.ui.theme.ThemePalette.blend(kind == Kind.ERROR ? Theme.DANGER : Theme.INFO, Color.WHITE, 0.45f);
        g2.setPaint(new java.awt.GradientPaint(0f, 0f, Theme.MIDNIGHT, getWidth(), getHeight(), Theme.SAPPHIRE));
        g2.fillRoundRect(0, 0, getWidth() - 3, getHeight() - 5, Theme.ARC_CARD, Theme.ARC_CARD);
        g2.setColor(com.javarice.gwds.ui.theme.ThemePalette.withAlpha(accent, 95));
        g2.drawRoundRect(0, 0, getWidth() - 4, getHeight() - 6, Theme.ARC_CARD, Theme.ARC_CARD);
        // icon
        int cy = (getHeight() - 5) / 2;
        g2.setColor(accent);
        g2.fillOval(14, cy - 10, 20, 20);
        g2.setColor(Theme.MIDNIGHT);
        g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        if (kind == Kind.SUCCESS) {
            g2.drawPolyline(new int[]{19, 23, 29}, new int[]{cy, cy + 4, cy - 4}, 3);
        } else if (kind == Kind.ERROR) {
            g2.drawLine(24, cy - 5, 24, cy + 1);
            g2.fillOval(23, cy + 4, 3, 3);
        } else {
            g2.fillOval(23, cy - 6, 3, 3);
            g2.drawLine(24, cy - 1, 24, cy + 5);
        }
        g2.dispose();
    }

    static String escape(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Utility so other components can reuse the HTML escaping rule. */
    public static String html(String s, int width) {
        return "<html><body style='width:" + width + "px'>" + escape(s).replace("\n", "<br>") + "</body></html>";
    }
}
