package com.javarice.gwds.ui.forms;

import com.javarice.gwds.model.Product;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.service.Validators;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.FormPanel;
import com.javarice.gwds.util.Format;
import java.util.Arrays;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/**
 * Supplier: create or edit a product listing owned by the signed-in supplier.
 */
public class SupplierProductForm extends FormPanel {

    private final Supplier supplier;
    private final JTextField name;
    private final JComboBox<String> category;
    private final JComboBox<String> unit;
    private final JTextField retail;
    private final JTextField wholesale;
    private final JTextField minQty;
    private final JTextField discount;
    private final JTextField stock;
    private final JTextField reorder;
    private final JCheckBox registered;
    private final JTextArea description;

    public SupplierProductForm(Services services, Supplier supplier, Product existing) {
        super(2);
        this.supplier = supplier;
        boolean edit = existing != null;
        addSection("Product listing");
        name = addField("Product Name", Fields.text(edit ? existing.getName() : ""), true, 2, null);
        category = addField("Category", Fields.combo(services.products.categories()), true, 1, "Pick one or type a new category");
        category.setEditable(true);
        category.setSelectedItem(edit ? existing.getCategory() : (supplier != null ? supplier.getCategory() : ""));
        unit = addField("Unit", Fields.combo(Arrays.asList("kg", "sack (25 kg)", "sack (50 kg)", "bag (5 kg)",
                "case (12 bottles)", "case (48 cans)", "case (100 cans)", "tray (30 pcs)", "tin (18 L)", "pack", "piece")),
                true, 1, "Pick one or type a new unit");
        unit.setEditable(true);
        unit.setSelectedItem(edit ? existing.getUnit() : "");

        addSection("Pricing tier");
        retail = addField("Retail Price (₱)", Fields.text(edit ? Format.number(existing.getRetailPrice()) : ""), true);
        wholesale = addField("Wholesale Price (₱)", Fields.text(edit ? Format.number(existing.getWholesalePrice()) : ""), true, 1,
                "Must be lower than the retail price");
        minQty = addField("Wholesale Minimum Qty", Fields.text(edit ? String.valueOf(existing.getWholesaleMinQty()) : "10"), true, 1,
                "Wholesale price applies from this quantity");
        discount = addField("Member Discount (%)", Fields.text(edit ? Format.number(existing.getMemberDiscountPercent()) : "0"), true, 1,
                "0 to 50; approved members only");

        addSection("Inventory & Catalog Status");
        stock = addField("Stock Quantity", Fields.text(edit ? String.valueOf(existing.getStockQuantity()) : "0"), true, 1,
                edit ? "Direct edit (use Restocks tab to log purchase cost)" : "Opening stock on hand");
        reorder = addField("Reorder Level", Fields.text(edit ? String.valueOf(existing.getReorderLevel()) : "10"), true, 1,
                "Shown as Low Stock at or below this level");
        registered = Fields.checkBox("Item is registered and visible in the Shop catalog", !edit || existing.isRegistered());
        String regHint = supplier != null && !supplier.isVerified()
                ? "Your supplier account is awaiting Admin verification — items appear in Shop once verified."
                : "Uncheck to deregister this item from client ordering.";
        addField("Registration", registered, false, 2, regHint);
        description = Fields.area(edit ? existing.getDescription() : "", 2);
        addField("Description", Fields.scroll(description), false, 2, null);
    }

    public Product toDraft() throws ValidationException {
        Product p = new Product();
        p.setSupplier(supplier);
        p.setName(Validators.requireText(Fields.value(name), "Product name", 80));
        Object cat = category.getEditor().getItem();
        p.setCategory(cat == null ? "" : cat.toString().trim());
        Object u = unit.getEditor().getItem();
        p.setUnit(u == null ? "" : u.toString().trim());
        p.setRetailPrice(Fields.parseDouble(retail, "Retail price"));
        p.setWholesalePrice(Fields.parseDouble(wholesale, "Wholesale price"));
        p.setWholesaleMinQty(Fields.parseInt(minQty, "Wholesale minimum quantity"));
        p.setMemberDiscountPercent(Fields.parseDouble(discount, "Member discount"));
        p.setStockQuantity(Fields.parseInt(stock, "Stock quantity"));
        p.setReorderLevel(Fields.parseInt(reorder, "Reorder level"));
        p.setRegistered(registered.isSelected());
        p.setDescription(description.getText().trim());
        return p;
    }
}
