package com.javarice.gwds.ui.forms;

import com.javarice.gwds.model.Product;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.FormPanel;
import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.util.Format;
import java.awt.Font;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Edits the wholesale pricing tier and member discount of one product.
 */
public class PricingTierForm extends FormPanel {

    private final JTextField retail;
    private final JTextField wholesale;
    private final JTextField minQty;
    private final JTextField discount;
    private final JLabel preview = new JLabel();

    public PricingTierForm(Product p) {
        super(2);
        JLabel heading = new JLabel(p.getName() + "  •  " + p.getUnit() + "  •  " + p.getSupplier().getCompanyName());
        heading.setFont(Theme.font(Font.BOLD, 13));
        heading.setForeground(Theme.TEXT);
        addFull(heading);
        retail = addField("Retail Price (₱)", Fields.text(Format.number(p.getRetailPrice())), true);
        wholesale = addField("Wholesale Price (₱)", Fields.text(Format.number(p.getWholesalePrice())), true);
        minQty = addField("Wholesale Minimum Qty", Fields.text(String.valueOf(p.getWholesaleMinQty())), true);
        discount = addField("Member Discount (%)", Fields.text(Format.number(p.getMemberDiscountPercent())), true, 1, "0 to 50");
        preview.setFont(Theme.font(Font.PLAIN, 12));
        preview.setForeground(Theme.MUTED);
        addFull(preview);
        DocumentListener l = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                updatePreview();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                updatePreview();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                updatePreview();
            }
        };
        for (JTextField f : new JTextField[]{retail, wholesale, minQty, discount}) {
            f.getDocument().addDocumentListener(l);
        }
        updatePreview();
    }

    private void updatePreview() {
        try {
            double r = Double.parseDouble(retail.getText().trim());
            double w = Double.parseDouble(wholesale.getText().trim());
            int q = Integer.parseInt(minQty.getText().trim());
            double d = Double.parseDouble(discount.getText().trim());
            double save = r > 0 ? (r - w) / r * 100 : 0;
            preview.setText("<html>Buying " + q + "+ units saves " + Format.percent(Math.round(save * 10) / 10.0)
                    + " per unit (" + Format.peso(w) + " vs " + Format.peso(r) + "). Members pay "
                    + Format.peso(w * (1 - d / 100)) + " at wholesale volume.</html>");
        } catch (NumberFormatException e) {
            preview.setText("Enter valid numbers to preview the pricing tier.");
        }
    }

    public double retail() throws ValidationException {
        return Fields.parseDouble(retail, "Retail price");
    }

    public double wholesale() throws ValidationException {
        return Fields.parseDouble(wholesale, "Wholesale price");
    }

    public int minQty() throws ValidationException {
        return Fields.parseInt(minQty, "Wholesale minimum quantity");
    }

    public double discount() throws ValidationException {
        return Fields.parseDouble(discount, "Member discount");
    }
}
