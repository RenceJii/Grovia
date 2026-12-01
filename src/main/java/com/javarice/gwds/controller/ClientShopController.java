package com.javarice.gwds.controller;

import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.Product;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.ui.table.Column;
import java.awt.Window;
import java.util.List;

/**
 * Client: the product catalogue, read-only, with the prices this client actually pays.
 * Orders are placed from My Orders.
 */
public class ClientShopController extends ProductController {

    private final Customer client;

    public ClientShopController(Services services, Customer client) {
        super(services);
        this.client = client;
    }

    @Override
    public String title() {
        return "Shop";
    }

    @Override
    public String description() {
        return client.isMember()
                ? "Products from verified Cebu suppliers. Your member discount is already in Your Price."
                : "Products from verified Cebu suppliers. Wholesale prices apply from the minimum quantity.";
    }

    @Override
    public List<Column<Product>> columns() {
        return List.of(
                Column.text("Product", 190, Product::getName),
                Column.text("Category", 120, Product::getCategory),
                Column.text("Unit", 110, Product::getUnit),
                Column.of("Your Price", Column.Kind.CURRENCY, 105, p -> p.calculateUnitPrice(1, client.isMember())),
                Column.of("Wholesale", Column.Kind.CURRENCY, 105, p -> p.calculateUnitPrice(p.getWholesaleMinQty(), client.isMember())),
                Column.of("From Qty", Column.Kind.INTEGER, 80, Product::getWholesaleMinQty),
                Column.text("Supplier", 200, p -> p.getSupplier().getCompanyName()),
                Column.of("Availability", Column.Kind.STATUS, 120, Product::getStockStatus));
    }

    @Override
    public List<Product> loadAll() {
        return services.products.findOrderable();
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
    public List<ExtraAction<Product>> extraActions() {
        return List.of();
    }
}
