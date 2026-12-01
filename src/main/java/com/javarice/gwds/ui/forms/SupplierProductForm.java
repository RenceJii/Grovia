package com.javarice.gwds.ui.forms;

import com.javarice.gwds.model.Product;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.FormPanel;
import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.util.Format;
import java.awt.Font;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/**
 * Supplier: edit the parts of a listing a supplier owns (stock, retail and wholesale price,
 * description). The wholesale minimum and member discount stay with the administrator and are
 * shown for reference.
 */
public class SupplierProductForm extends FormPanel {

    private final JTextField stock;
    private final JTextField retail;
    private final JTextField wholesale;
    private final JTextArea description;

    public SupplierProductForm(Product p) {
        super(2);
        JLabel head = new JLabel(p.getName() + "  •  " + p.getCategory() + "  •  " + p.getUnit());
        head.setFont(Theme.font(Font.BOLD, 13));
        addFull(head);
        addSection("Stock and prices");
        stock = addField("Stock Quantity", Fields.text(String.valueOf(p.getStockQuantity())), true, 2,
                "Units on hand that clients can order now");
        retail = addField("Retail Price (₱)", Fields.text(Format.number(p.getRetailPrice())), true);
        wholesale = addField("Wholesale Price (₱)", Fields.text(Format.number(p.getWholesalePrice())), true, 1,
                "Must be lower than the retail price");
        JLabel set = new JLabel("Set by Grovia: wholesale from " + p.getWholesaleMinQty() + " units, member discount "
                + Format.percent(p.getMemberDiscountPercent()) + ".");
        set.setFont(Theme.font(Font.PLAIN, 12));
        set.setForeground(Theme.MUTED);
        addFull(set);
        description = Fields.area(p.getDescription(), 2);
        addField("Description", Fields.scroll(description), false, 2, null);
    }

    public int stock() throws ValidationException {
        return Fields.parseInt(stock, "Stock quantity");
    }

    public double retail() throws ValidationException {
        return Fields.parseDouble(retail, "Retail price");
    }

    public double wholesale() throws ValidationException {
        return Fields.parseDouble(wholesale, "Wholesale price");
    }

    public String description() {
        return description.getText().trim();
    }
}
