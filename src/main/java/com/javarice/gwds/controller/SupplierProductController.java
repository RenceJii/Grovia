package com.javarice.gwds.controller;

import com.javarice.gwds.model.Product;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.forms.SupplierProductForm;
import com.javarice.gwds.ui.table.Column;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;

/**
 * Supplier: My Products. Exclusively owns adding, editing, registering/deregistering,
 * and deleting this supplier's catalog items.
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
        return "Add products, register or deregister items, and manage stock and wholesale pricing tiers.";
    }

    @Override
    public String addLabel() {
        return "Add Product";
    }

    @Override
    public List<Column<Product>> columns() {
        return List.of(
                Column.of("ID", Column.Kind.ID, 50, Product::getId),
                Column.withIcon("Product", 215, Product::getName,
                        p -> com.javarice.gwds.ui.components.ProductImages.thumb(p.getName(), 30)),
                Column.text("Category", 110, Product::getCategory),
                Column.text("Unit", 105, Product::getUnit),
                Column.of("Retail", Column.Kind.CURRENCY, 90, Product::getRetailPrice),
                Column.of("Wholesale", Column.Kind.CURRENCY, 90, Product::getWholesalePrice),
                Column.of("Stock", Column.Kind.INTEGER, 65, Product::getStockQuantity),
                Column.of("Availability", Column.Kind.STATUS, 115, Product::getStockStatus),
                Column.of("Catalog", Column.Kind.STATUS, 115, p -> p.isRegistered() ? "Registered" : "Deregistered"));
    }

    @Override
    public List<Product> loadAll() {
        return services.products.productsOf(supplier);
    }

    @Override
    public List<String> filterOptions() {
        List<String> options = new ArrayList<>();
        options.add("All products");
        options.add("Registered");
        options.add("Deregistered");
        options.add("Low / out of stock");
        for (String c : services.products.categories()) {
            options.add("Category: " + c);
        }
        return options;
    }

    @Override
    public boolean matchesFilter(Product p, String option) {
        if ("Registered".equals(option)) {
            return p.isRegistered();
        }
        if ("Deregistered".equals(option)) {
            return !p.isRegistered();
        }
        return super.matchesFilter(p, option);
    }

    @Override
    public boolean canAdd() {
        return true;
    }

    @Override
    public boolean canEdit() {
        return true;
    }

    @Override
    public boolean canDelete() {
        return true;
    }

    @Override
    public Product create(Window owner) {
        SupplierProductForm form = new SupplierProductForm(services, supplier, null);
        return showForm(owner, "Add Product", "Register a new product under " + supplier.getCompanyName() + ".",
                form, "Add Product", () -> services.products.supplierCreate(supplier, form.toDraft()));
    }

    @Override
    public Product edit(Window owner, Product p) {
        SupplierProductForm form = new SupplierProductForm(services, supplier, p);
        return showForm(owner, "Update " + p.getName(), "Update pricing, stock, registration, or description.",
                form, "Save Changes", () -> services.products.supplierUpdate(supplier, p.getId(), form.toDraft()));
    }

    @Override
    protected void deleteRecord(Product p) throws ValidationException {
        services.products.supplierDelete(supplier, p.getId());
    }

    @Override
    public List<ExtraAction<Product>> extraActions() {
        return List.of(
                new ExtraAction<>("Restock", AppButton.Variant.SECONDARY,
                        p -> true,
                        (owner, p) -> {
                            com.javarice.gwds.ui.forms.RestockForm form =
                                    new com.javarice.gwds.ui.forms.RestockForm(services, null, supplier, p);
                            com.javarice.gwds.ui.components.FormDialog dlg = new com.javarice.gwds.ui.components.FormDialog(
                                    owner, "Restock " + p.getName(),
                                    "Add incoming inventory for " + p.getName() + " (current stock: " + p.getStockQuantity() + ").",
                                    form, "Record Restock");
                            dlg.setAsync(savesToDatabase());
                            com.javarice.gwds.model.RestockTransaction[] created = new com.javarice.gwds.model.RestockTransaction[1];
                            dlg.setSaveAction(() -> created[0] = services.restocks.supplierCreate(supplier, form.toDraft()));
                            return dlg.open() && created[0] != null
                                    ? "Restocked +" + created[0].getQuantityAdded() + " " + p.getUnit() + " of " + p.getName() + "."
                                    : null;
                        }),
                ExtraAction.async("Register Item", AppButton.Variant.PRIMARY,
                        p -> !p.isRegistered(),
                        (owner, p) -> {
                            services.products.supplierSetRegistered(supplier, p.getId(), true);
                            return p.getName() + " is now Registered in the catalog.";
                        }),
                ExtraAction.async("Deregister Item", AppButton.Variant.SECONDARY,
                        Product::isRegistered,
                        (owner, p) -> {
                            services.products.supplierSetRegistered(supplier, p.getId(), false);
                            return p.getName() + " was Deregistered and hidden from the Shop.";
                        }));
    }
}
