package com.javarice.gwds.ui;

import com.javarice.gwds.controller.SupplierOrderController;
import com.javarice.gwds.controller.SupplierProductController;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.ui.common.CrudPanel;
import java.util.List;

/**
 * Supplier console: keep its own listings' stock and prices current, and prepare orders that
 * contain its products.
 */
public class SupplierConsole extends ConsoleFrame {

    public SupplierConsole(Services services, Supplier supplier) {
        super("Grovia — Supplier", services, supplier);
    }

    @Override
    protected List<Page> createPages() {
        Supplier s = (Supplier) user;
        return List.of(
                new Page("products", "Products", "My Products", "products", false, new CrudPanel<>(new SupplierProductController(services, s))),
                new Page("orders", "Prepare", "Orders to Prepare", "orders", false, new CrudPanel<>(new SupplierOrderController(services, s))));
    }

    @Override
    protected String userLabel() {
        return ((Supplier) user).getCompanyName() + ", Supplier";
    }
}
