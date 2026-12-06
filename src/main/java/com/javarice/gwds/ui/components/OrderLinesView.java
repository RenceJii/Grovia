package com.javarice.gwds.ui.components;

import com.javarice.gwds.model.OrderItem;
import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.util.Format;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;

/**
 * The lines of an order, one block per product, readable even in the narrow details panel:
 * the product name, then quantity with its pack unit and the unit price, then how the price was
 * set; the line total on the right. A pick list (for the supplier preparing the order) shows
 * quantities and units only, without prices.
 */
public class OrderLinesView extends JPanel {

    private static final long serialVersionUID = 1L;

    public OrderLinesView(List<OrderItem> lines, boolean withPrices) {
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        if (lines.isEmpty()) {
            JLabel none = new JLabel("No lines.");
            none.setFont(Theme.font(Font.PLAIN, 12));
            none.setForeground(Theme.muted());
            add(none);
            return;
        }
        for (int i = 0; i < lines.size(); i++) {
            add(line(lines.get(i), withPrices, i == lines.size() - 1));
        }
    }

    private static JPanel line(OrderItem item, boolean withPrices, boolean last) {
        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(false);
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setBorder(BorderFactory.createCompoundBorder(
                last ? BorderFactory.createEmptyBorder() : BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.border()),
                new EmptyBorder(6, 0, 6, 0)));
        javax.swing.Icon thumb = ProductImages.thumb(item.getProduct().getName(), 40);
        if (thumb != null) {
            JLabel pic = new JLabel(thumb);
            pic.setVerticalAlignment(JLabel.CENTER);
            row.add(pic, BorderLayout.WEST);
        }
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        JLabel name = new JLabel(item.getProduct().getName());
        name.setFont(Theme.font(Font.BOLD, 13));
        name.setForeground(Theme.text());
        String qty = item.getQuantity() + " " + item.getProduct().getUnit();
        JLabel amount = new JLabel(withPrices ? qty + "  ×  " + Format.peso(item.getAppliedUnitPrice()) : qty);
        amount.setFont(Theme.font(withPrices ? Font.PLAIN : Font.BOLD, 12));
        amount.setForeground(withPrices ? Theme.muted() : Theme.text());
        text.add(name);
        text.add(amount);
        if (withPrices) {
            JLabel how = new JLabel(item.getPricingLabel());
            how.setFont(Theme.font(Font.PLAIN, 11));
            how.setForeground(Theme.muted());
            text.add(how);
        }
        row.add(text, BorderLayout.CENTER);
        if (withPrices) {
            JLabel total = new JLabel(Format.peso(item.getLineTotal()));
            total.setFont(Theme.mono(Font.BOLD, 12));
            total.setForeground(Theme.text());
            total.setVerticalAlignment(JLabel.TOP);
            row.add(total, BorderLayout.EAST);
        }
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        row.getAccessibleContext().setAccessibleName(item.getProduct().getName() + ", " + qty
                + (withPrices ? ", " + Format.peso(item.getLineTotal()) : ""));
        return row;
    }
}
