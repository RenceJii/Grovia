package com.javarice.gwds.controller;

import com.javarice.gwds.model.Product;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.ui.forms.SupplierProductForm;
import java.awt.Window;
import java.util.List;

/**
 * Supplier: My Products. Only the supplier's own listings; it can update stock, prices and
 * description, but not add or delete listings (the administrator does that).
 */
public class SupplierProductController extends ProductController {

    private final Supplier supplier;

    public SupplierProductController(Services services, Supplier supplier) {
        super(services);
        this.supplier = supplier;
    }

    @Override
    public String title() {
        return "My Products";
    }

    @Override
    public String description() {
        return "Your listings on Grovia. Keep stock and prices current; clients order from these numbers.";
    }

    @Override
    public List<Product> loadAll() {
        return services.products.productsOf(supplier);
    }

    @Override
    public boolean canAdd() {
        return false;
    }

    @Override
    public boolean canDelete() {
        return false;
    }

    @Override
    public Product create(Window owner) {
        return null;
    }

    @Override
    public Product edit(Window owner, Product p) {
        SupplierProductForm form = new SupplierProductForm(p);
        return showForm(owner, "Update " + p.getName(), "Change stock, prices or the description of your listing.", form,
                "Save Changes", () -> services.products.supplierUpdate(supplier, p.getId(), form.stock(), form.retail(),
                        form.wholesale(), form.description()));
    }

    @Override
    public List<ExtraAction<Product>> extraActions() {
        return List.of();
    }
}
