package com.javarice.gwds.ui.forms;

import com.javarice.gwds.model.Product;
import com.javarice.gwds.model.RestockTransaction;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.FormPanel;
import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.util.Format;
import java.awt.Component;
import java.awt.Font;
import java.time.LocalDate;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Create / edit form for restock transactions.
 */
public class RestockForm extends FormPanel {

    private final JComboBox<Product> product;
    private final JTextField quantity;
    private final JTextField unitCost;
    private final JTextField date;
    private final JTextField remarks;
    private final JLabel costPreview = new JLabel();

    public RestockForm(Services services, RestockTransaction existing) {
        this(services, existing, null, null);
    }

    public RestockForm(Services services, RestockTransaction existing, Supplier supplierScope) {
        this(services, existing, supplierScope, null);
    }

    public RestockForm(Services services, RestockTransaction existing, Supplier supplierScope, Product preselect) {
        super(2);
        boolean edit = existing != null;
        java.util.List<Product> products = supplierScope != null
                ? services.products.productsOf(supplierScope)
                : services.products.findAll();
        product = addField("Product", Fields.combo(products), true, 2,
                edit ? "The product of a recorded restock cannot be changed." : "Stock is added to this product when saved.");
        product.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean sel, boolean focus) {
                super.getListCellRendererComponent(list, value, index, sel, focus);
                if (value instanceof Product) {
                    Product p = (Product) value;
                    setText(p.getName() + "   —   " + p.getSupplier().getCompanyName() + "   (stock " + p.getStockQuantity() + ")");
                }
                return this;
            }
        });
        if (edit) {
            product.setSelectedItem(existing.getProduct());
            product.setEnabled(false);
        } else if (preselect != null) {
            product.setSelectedItem(preselect);
        } else {
            product.setSelectedIndex(-1);
        }
        String suggestedCost = edit ? Format.number(existing.getUnitCost()) : lastUnitCost(services, preselect);
        quantity = addField("Quantity Received", Fields.text(edit ? String.valueOf(existing.getQuantityAdded()) : ""), true);
        unitCost = addField("Unit Cost (₱)", Fields.text(suggestedCost), true);
        if (!edit) {
            product.addActionListener(e -> {
                if (unitCost.getText().trim().isEmpty()) {
                    String last = lastUnitCost(services, (Product) product.getSelectedItem());
                    if (!last.isEmpty()) {
                        unitCost.setText(last);
                    }
                }
            });
        }
        date = addField("Restock Date", Fields.text((edit ? existing.getRestockDate() : LocalDate.now()).toString()), true, 1,
                "YYYY-MM-DD, not in the future");
        remarks = addField("Remarks", Fields.text(edit ? existing.getRemarks() : ""), false);
        costPreview.setFont(Theme.font(Font.BOLD, 13));
        costPreview.setForeground(Theme.text());
        addFull(costPreview);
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
        quantity.getDocument().addDocumentListener(l);
        unitCost.getDocument().addDocumentListener(l);
        updatePreview();
    }

    private static String lastUnitCost(Services services, Product p) {
        if (p == null) {
            return "";
        }
        RestockTransaction latest = null;
        for (RestockTransaction r : services.restocks.findAll()) {
            if (r.getProduct() == p && (latest == null || r.getRestockDate().isAfter(latest.getRestockDate()))) {
                latest = r;
            }
        }
        return latest == null ? "" : Format.number(latest.getUnitCost());
    }

    private void updatePreview() {
        try {
            int q = Integer.parseInt(quantity.getText().trim());
            double c = Double.parseDouble(unitCost.getText().trim().replace(",", ""));
            costPreview.setText("Total restock cost:  " + Format.peso(q * c));
        } catch (NumberFormatException e) {
            costPreview.setText("Total restock cost:  —");
        }
    }

    public RestockTransaction toDraft() throws ValidationException {
        RestockTransaction r = new RestockTransaction();
        r.setProduct((Product) product.getSelectedItem());
        r.setQuantityAdded(Fields.parseInt(quantity, "Quantity received"));
        r.setUnitCost(Fields.parseDouble(unitCost, "Unit cost"));
        r.setRestockDate(Fields.parseDate(date, "Restock date"));
        r.setRemarks(Fields.value(remarks));
        return r;
    }
}
