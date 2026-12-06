package com.javarice.gwds.controller;

import com.javarice.gwds.model.Product;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.table.Column;
import com.javarice.gwds.util.Format;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;

/**
 * Products module: listings, stock availability and wholesale pricing.
 */
public class ProductController extends ModuleController<Product> {

    private final boolean orderableOnly;

    public ProductController(Services services) {
        this(services, false);
    }

    public ProductController(Services services, boolean orderableOnly) {
        super(services);
        this.orderableOnly = orderableOnly;
    }

    @Override
    public String title() {
        return "Products";
    }

    @Override
    public String description() {
        return "Product listings with retail and wholesale pricing tiers and live stock availability.";
    }

    @Override
    public String entityName() {
        return "Product";
    }

    @Override
    public List<Column<Product>> columns() {
        return List.of(
                Column.of("ID", Column.Kind.ID, 50, Product::getId),
                Column.withIcon("Product", 220, Product::getName,
                        p -> com.javarice.gwds.ui.components.ProductImages.thumb(p.getName(), 30)),
                Column.text("Category", 110, Product::getCategory),
                Column.text("Unit", 110, Product::getUnit),
                Column.of("Retail", Column.Kind.CURRENCY, 95, Product::getRetailPrice),
                Column.of("Wholesale", Column.Kind.CURRENCY, 95, Product::getWholesalePrice),
                Column.of("Min Qty", Column.Kind.INTEGER, 70, Product::getWholesaleMinQty),
                Column.of("Stock", Column.Kind.INTEGER, 65, Product::getStockQuantity),
                Column.of("Availability", Column.Kind.STATUS, 120, Product::getStockStatus));
    }

    @Override
    public List<Product> loadAll() {
        return orderableOnly ? services.products.findOrderable() : services.products.findAll();
    }

    @Override
    public int idOf(Product p) {
        return p.getId();
    }

    @Override
    public String label(Product p) {
        return p.getName();
    }

    @Override
    public String searchText(Product p) {
        return lower(String.valueOf(p.getId()), p.getName(), p.getCategory(), p.getUnit(),
                p.getSupplier() == null ? "" : p.getSupplier().getCompanyName());
    }

    @Override
    public List<String> filterOptions() {
        List<String> options = new ArrayList<>();
        options.add("All products");
        options.add("Low / out of stock");
        options.add("Member-discounted");
        for (String c : services.products.categories()) {
            options.add("Category: " + c);
        }
        return options;
    }

    @Override
    public boolean matchesFilter(Product p, String option) {
        if ("Low / out of stock".equals(option)) {
            return p.isLowStock();
        }
        if ("Member-discounted".equals(option)) {
            return p.getMemberDiscountPercent() > 0;
        }
        if (option.startsWith("Category: ")) {
            return p.getCategory().equalsIgnoreCase(option.substring(10));
        }
        return true;
    }

    @Override
    public RecordDetails details(Product p) {
        double saving = p.getRetailPrice() > 0 ? (p.getRetailPrice() - p.getWholesalePrice()) / p.getRetailPrice() * 100 : 0;
        return new RecordDetails(p.getName(), p.getCategory() + "  •  " + p.getUnit() + "  •  Product #" + p.getId(),
                p.getStockStatus())
                .image(com.javarice.gwds.ui.components.ProductImages.icon(p.getName(), 96))
                .section("Pricing tier")
                .field("Retail price", Format.peso(p.getRetailPrice()))
                .field("Wholesale price", Format.peso(p.getWholesalePrice()) + "  (from " + p.getWholesaleMinQty() + " units, saves "
                        + Format.percent(Math.round(saving * 10) / 10.0) + ")")
                .field("Member discount", p.getMemberDiscountPercent() > 0 ? Format.percent(p.getMemberDiscountPercent())
                        + " off for approved members" : "None")
                .section("Inventory")
                .field("Stock on hand", p.getStockQuantity() + " " + p.getUnit())
                .field("Reorder level", String.valueOf(p.getReorderLevel()))
                .field("Inventory value (retail)", Format.peso(p.getStockQuantity() * p.getRetailPrice()))
                .section("Supplier")
                .field("Supplier", p.getSupplier().getCompanyName() + (p.getSupplier().isVerified() ? "" : " (unverified: not orderable)"))
                .field("Description", p.getDescription());
    }

    @Override
    public boolean canAdd() {
        return false;
    }

    @Override
    public boolean canEdit() {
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
        return null;
    }

    @Override
    protected void deleteRecord(Product p) throws ValidationException {
        throw new ValidationException("Only suppliers can delete products from their catalog.");
    }
}
