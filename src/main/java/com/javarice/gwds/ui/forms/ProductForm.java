package com.javarice.gwds.ui.forms;

import com.javarice.gwds.model.Product;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.FormPanel;
import com.javarice.gwds.util.Format;
import java.util.Arrays;
import javax.swing.JComboBox;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/**
 * Create / edit form for product listings, stock availability and pricing.
 */
public class ProductForm extends FormPanel {

    private final JTextField name;
    private final JComboBox<String> category;
    private final JComboBox<String> unit;
    private final JComboBox<Supplier> supplier;
    private final JTextField retail;
    private final JTextField wholesale;
    private final JTextField minQty;
    private final JTextField discount;
    private final JTextField stock;
    private final JTextField reorder;
    private final JTextArea description;

    public ProductForm(Services services, Product existing) {
        super(2);
        boolean edit = existing != null;
        addSection("Product listing");
        name = addField("Product Name", Fields.text(edit ? existing.getName() : ""), true, 2, null);
        category = addField("Category", Fields.combo(services.products.categories()), true, 1, "Pick one or type a new category");
        category.setEditable(true);
        category.setSelectedItem(edit ? existing.getCategory() : "");
        unit = addField("Unit", Fields.combo(Arrays.asList("kg", "sack (25 kg)", "sack (50 kg)", "bag (5 kg)",
                "case (12 bottles)", "case (48 cans)", "case (100 cans)", "tray (30 pcs)", "tin (18 L)", "pack", "piece")),
                true, 1, "Pick one or type a new unit");
        unit.setEditable(true);
        unit.setSelectedItem(edit ? existing.getUnit() : "");
        supplier = addField("Supplier", Fields.combo(services.suppliers.findAll()), true, 2, null);
        if (edit) {
            supplier.setSelectedItem(existing.getSupplier());
        } else {
            supplier.setSelectedIndex(-1);
        }

        addSection("Pricing tier");
        retail = addField("Retail Price (₱)", Fields.text(edit ? Format.number(existing.getRetailPrice()) : ""), true);
        wholesale = addField("Wholesale Price (₱)", Fields.text(edit ? Format.number(existing.getWholesalePrice()) : ""), true, 1,
                "Must be lower than the retail price");
        minQty = addField("Wholesale Minimum Qty", Fields.text(edit ? String.valueOf(existing.getWholesaleMinQty()) : ""), true, 1,
                "Wholesale price applies from this quantity");
        discount = addField("Member Discount (%)", Fields.text(edit ? Format.number(existing.getMemberDiscountPercent()) : "0"), true, 1,
                "0 to 50; approved members only");

        addSection("Inventory");
        stock = addField("Stock Quantity", Fields.text(edit ? String.valueOf(existing.getStockQuantity()) : "0"), true, 1,
                edit ? "Adjusts availability directly (use Restocks to record purchases)" : "Opening stock on hand");
        reorder = addField("Reorder Level", Fields.text(edit ? String.valueOf(existing.getReorderLevel()) : "10"), true, 1,
                "Shown as Low Stock at or below this level");
        description = Fields.area(edit ? existing.getDescription() : "", 2);
        addField("Description", Fields.scroll(description), false, 2, null);
    }

    public Product toDraft() throws ValidationException {
        Product p = new Product();
        p.setName(com.javarice.gwds.service.Validators.requireText(Fields.value(name), "Product name", 80));
        Object cat = category.getEditor().getItem();
        p.setCategory(cat == null ? "" : cat.toString().trim());
        Object u = unit.getEditor().getItem();
        p.setUnit(u == null ? "" : u.toString().trim());
        p.setSupplier((Supplier) supplier.getSelectedItem());
        p.setRetailPrice(Fields.parseDouble(retail, "Retail price"));
        p.setWholesalePrice(Fields.parseDouble(wholesale, "Wholesale price"));
        p.setWholesaleMinQty(Fields.parseInt(minQty, "Wholesale minimum quantity"));
        p.setMemberDiscountPercent(Fields.parseDouble(discount, "Member discount"));
        p.setStockQuantity(Fields.parseInt(stock, "Stock quantity"));
        p.setReorderLevel(Fields.parseInt(reorder, "Reorder level"));
        p.setDescription(description.getText().trim());
        return p;
    }
}
