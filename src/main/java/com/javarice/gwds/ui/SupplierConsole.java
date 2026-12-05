package com.javarice.gwds.ui;

import com.javarice.gwds.controller.SupplierOrderController;
import com.javarice.gwds.controller.SupplierProductController;
import com.javarice.gwds.controller.SupplierRestockController;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.ui.common.CrudPanel;
import com.javarice.gwds.ui.pages.ChatPanel;
import com.javarice.gwds.ui.pages.SupplierFinancialPanel;
import java.util.List;

/**
 * Supplier console: Financial Dashboard (Revenue/Expenses/Net Income), exclusive Product
 * catalog (Add, Register/Deregister, Edit, Delete), Orders to Prepare (Direct Purchase &
 * Rider Assignment), and Inventory Restocks.
 */
public class SupplierConsole extends ConsoleFrame {

    public SupplierConsole(Services services, Supplier supplier) {
        super("Grovia — Supplier", services, supplier);
    }

    @Override
    protected List<Page> createPages() {
        Supplier s = (Supplier) user;
        return List.of(
                new Page("dashboard", "Financials", "Financial Dashboard", "sales", false, new SupplierFinancialPanel(services, s)),
                new Page("products", "Products", "My Products", "products", false, new CrudPanel<>(new SupplierProductController(services, s))),
                new Page("orders", "Prepare", "Orders to Prepare", "orders", false, new CrudPanel<>(new SupplierOrderController(services, s))),
                new Page("restocks", "Restocks", "My Restocks", "restocks", false, new CrudPanel<>(new SupplierRestockController(services, s))),
                new Page("chat", "Messages", "Messages & Admin Escalation", "chat", true, new ChatPanel(services, s)));
    }

    @Override
    protected String userLabel() {
        return ((Supplier) user).getCompanyName() + ", Supplier";
    }
}
