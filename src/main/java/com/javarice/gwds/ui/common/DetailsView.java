package com.javarice.gwds.ui.common;

import com.javarice.gwds.controller.RecordDetails;
import com.javarice.gwds.ui.components.StatusBadge;
import com.javarice.gwds.ui.components.Toast;
import com.javarice.gwds.ui.theme.Theme;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Rectangle;
import javax.swing.BorderFactory;
import javax.swing.Scrollable;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;

/**
 * Vertical list of a record's details (title, status pill, label/value rows).
 */
public class DetailsView extends JPanel implements Scrollable {

    private final int textWidth;

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
        return 16;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
        return visibleRect.height - 32;
    }

    /** Always as wide as the viewport, so nothing is clipped horizontally. */
    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return false;
    }

    public DetailsView(int textWidth) {
        this.textWidth = textWidth;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);
        showPlaceholder("Select a record from the table to see its full details here.");
    }

    public final void showPlaceholder(String message) {
        removeAll();
        add(Box.createVerticalStrut(40));
        JComponent icon = new JComponent() {
            @Override
            protected void paintComponent(java.awt.Graphics g) {
                java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
                g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.accentTint());
                g2.fillRoundRect(0, 0, 40, 40, 12, 12);
                g2.setColor(Theme.isDark() ? Theme.CHAMPAGNE : Theme.ACCENT_PRESSED);
                for (int i = 0; i < 3; i++) {
                    g2.fillRoundRect(10, 12 + i * 7, 20 - (i == 2 ? 8 : 0), 3, 3, 3);
                }
                g2.dispose();
            }
        };
        icon.setPreferredSize(new Dimension(40, 40));
        add(left(icon));
        add(Box.createVerticalStrut(8));
        JLabel l = new JLabel(Toast.html(message, textWidth - 20));
        l.setForeground(Theme.muted());
        l.setFont(Theme.font(Font.PLAIN, 13));
        add(left(l));
        revalidate();
        repaint();
    }

    public void show(RecordDetails d) {
        removeAll();
        if (d.getImage() != null) {
            add(left(new JLabel(d.getImage())));
            add(Box.createVerticalStrut(12));
        }
        JLabel title = new JLabel(Toast.html(d.getTitle(), textWidth));
        title.setFont(Theme.font(Font.BOLD, 18));
        title.setForeground(Theme.text());
        title.setName("details.title");
        add(left(title));
        if (d.getSubtitle() != null && !d.getSubtitle().isEmpty()) {
            add(Box.createVerticalStrut(2));
            JLabel sub = new JLabel(Toast.html(d.getSubtitle(), textWidth));
            sub.setFont(Theme.font(Font.PLAIN, 12));
            sub.setForeground(Theme.muted());
            add(left(sub));
        }
        if (d.getStatus() != null && !d.getStatus().isEmpty()) {
            add(Box.createVerticalStrut(8));
            add(left(new StatusBadge(d.getStatus())));
        }
        if (d.getHeaderWidget() != null) {
            add(Box.createVerticalStrut(10));
            JComponent hw = d.getHeaderWidget().get();
            JPanel hWrap = new JPanel(new BorderLayout());
            hWrap.setOpaque(false);
            hWrap.add(hw, BorderLayout.CENTER);
            hWrap.setAlignmentX(Component.LEFT_ALIGNMENT);
            hWrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, hw.getPreferredSize().height + 4));
            add(hWrap);
        }
        add(Box.createVerticalStrut(10));
        if (d.isExtraFirst() && d.getExtra() != null) {
            appendExtra(d);
            add(Box.createVerticalStrut(8));
        }
        for (RecordDetails.Row r : d.getRows()) {
            if (r.section) {
                add(Box.createVerticalStrut(10));
                JLabel s = new JLabel(r.label);
                s.setFont(Theme.font(Font.BOLD, 12));
                s.setForeground(Theme.brand());
                JPanel wrap = left(s);
                wrap.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.border()), new EmptyBorder(0, 0, 4, 0)));
                add(wrap);
                add(Box.createVerticalStrut(6));
                continue;
            }
            JLabel k = new JLabel(r.label);
            k.setFont(Theme.font(Font.PLAIN, 11));
            k.setForeground(Theme.muted());
            JLabel v = new JLabel(Toast.html(r.value, textWidth));
            v.setFont(Theme.font(Font.PLAIN, 13));
            v.setForeground(Theme.text());
            add(left(k));
            add(Box.createVerticalStrut(1));
            add(left(v));
            add(Box.createVerticalStrut(8));
        }
        if (!d.isExtraFirst() && d.getExtra() != null) {
            appendExtra(d);
        }
        add(Box.createVerticalGlue());
        revalidate();
        repaint();
    }

    private void appendExtra(RecordDetails d) {
        add(Box.createVerticalStrut(4));
        JLabel s = new JLabel(d.getExtraTitle());
        s.setFont(Theme.font(Font.BOLD, 13));
        s.setForeground(Theme.brand());
        add(left(s));
        add(Box.createVerticalStrut(6));
        JComponent extra = d.getExtra().get();
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(extra);
        wrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        wrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, extra.getPreferredSize().height));
        add(wrap);
    }

    private static JPanel left(JComponent c) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        p.setOpaque(false);
        p.add(c);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
        return p;
    }
}
