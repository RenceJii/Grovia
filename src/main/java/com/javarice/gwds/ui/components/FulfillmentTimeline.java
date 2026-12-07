package com.javarice.gwds.ui.components;

import com.javarice.gwds.model.DeliveryStatus;
import com.javarice.gwds.model.FulfillmentType;
import com.javarice.gwds.model.Order;
import com.javarice.gwds.model.OrderStatus;
import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.ui.theme.ThemePalette;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.accessibility.Accessible;
import javax.accessibility.AccessibleContext;
import javax.swing.JComponent;

/**
 * Compact 2026 visual order fulfillment stepper rendered at the top of Order and Delivery details.
 */
public final class FulfillmentTimeline extends JComponent implements Accessible {

    private final String[] steps;
    private final int activeIndex;
    private final boolean terminalError;
    private final String errorLabel;

    public FulfillmentTimeline(Order o) {
        boolean pickup = o.getFulfillment() == FulfillmentType.PICKUP;
        this.steps = pickup
                ? new String[]{"Placed", "Preparing", "Pickup Ready", "Completed"}
                : new String[]{"Placed", "Preparing", "Out for Delivery", "Completed"};

        boolean failedDelivery = o.getDelivery() != null && o.getDelivery().getStatus() == DeliveryStatus.FAILED;
        if (o.getStatus() == OrderStatus.CANCELLED) {
            this.activeIndex = 0;
            this.terminalError = true;
            this.errorLabel = "Cancelled";
        } else if (failedDelivery) {
            this.activeIndex = 2;
            this.terminalError = true;
            this.errorLabel = "Failed / Returned";
        } else {
            this.terminalError = false;
            this.errorLabel = null;
            this.activeIndex = switch (o.getStatus()) {
                case PENDING -> 0;
                case PREPARING -> 1;
                case DIRECT_PURCHASE, OUT_FOR_DELIVERY -> 2;
                case DELIVERED, COMPLETED -> 3;
                case CANCELLED -> 0;
            };
        }
        setOpaque(false);
        setPreferredSize(new Dimension(240, 48));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
        getAccessibleContext().setAccessibleName("Order progress: "
                + (terminalError ? errorLabel : steps[activeIndex]));
    }

    @Override
    public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJComponent() {
            };
        }
        return accessibleContext;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth();
        int n = steps.length;
        String step2 = (!terminalError && w < 330 && "Out for Delivery".equals(steps[2])) ? "Dispatched" : steps[2];
        int cy = 14;
        g2.setFont(Theme.font(Font.BOLD, 10));
        FontMetrics fm = g2.getFontMetrics();
        int padX = Math.max(26, Math.max(fm.stringWidth(steps[0]), fm.stringWidth(steps[n - 1])) / 2 + 6);
        int usable = Math.max(40, w - padX * 2);

        int[] xs = new int[n];
        for (int i = 0; i < n; i++) {
            xs[i] = padX + (int) Math.round(usable * (double) i / (n - 1));
        }

        // connecting track lines
        g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < n - 1; i++) {
            boolean done = !terminalError && i < activeIndex;
            g2.setColor(done ? Theme.successText() : Theme.border());
            g2.drawLine(xs[i] + 7, cy, xs[i + 1] - 7, cy);
        }

        for (int i = 0; i < n; i++) {
            int cx = xs[i];
            boolean isDone = !terminalError && (i < activeIndex || activeIndex == n - 1);
            boolean isCurrent = i == activeIndex;
            Color nodeColor;
            if (terminalError && isCurrent) {
                nodeColor = Theme.dangerText();
            } else if (isDone) {
                nodeColor = Theme.successText();
            } else if (isCurrent) {
                nodeColor = Theme.ACCENT;
            } else {
                nodeColor = Theme.border();
            }

            if (isCurrent) {
                g2.setColor(ThemePalette.withAlpha(nodeColor, 55));
                g2.fillOval(cx - 10, cy - 10, 20, 20);
            }
            g2.setColor(nodeColor);
            g2.fillOval(cx - 6, cy - 6, 12, 12);
            if (isDone && !(terminalError && isCurrent)) {
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawPolyline(new int[]{cx - 3, cx - 1, cx + 3}, new int[]{cy, cy + 2, cy - 2}, 3);
            }

            String lbl = (terminalError && isCurrent) ? errorLabel : (i == 2 ? step2 : steps[i]);
            int lw = fm.stringWidth(lbl);
            int lx = Math.max(2, Math.min(w - lw - 2, cx - lw / 2));
            g2.setColor(isCurrent ? Theme.text() : Theme.muted());
            g2.drawString(lbl, lx, cy + 22);
        }
        g2.dispose();
    }
}
