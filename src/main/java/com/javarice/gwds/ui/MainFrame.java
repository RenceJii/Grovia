package com.javarice.gwds.ui;

import com.javarice.gwds.controller.AdministratorController;
import com.javarice.gwds.controller.CustomerController;
import com.javarice.gwds.controller.DeliveryController;
import com.javarice.gwds.controller.OrderController;
import com.javarice.gwds.controller.ProductController;
import com.javarice.gwds.controller.RestockController;
import com.javarice.gwds.controller.RiderController;
import com.javarice.gwds.controller.ServiceAreaController;
import com.javarice.gwds.controller.SupplierController;
import com.javarice.gwds.model.Administrator;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.ui.common.CrudPanel;
import com.javarice.gwds.ui.pages.DashboardPanel;
import com.javarice.gwds.ui.pages.PricingPanel;
import java.util.List;

/**
 * Administrator console: every module of the business. Only an administrator signs in here.
 */
public class MainFrame extends ConsoleFrame {

    /** Admin console as the administrator the services act as (the signed-in one, or the Super Admin). */
    public MainFrame(Services services) {
        this(services, services.administrators.currentAdministrator());
    }

    public MainFrame(Services services, Administrator admin) {
        super("Grovia — Administrator console", services, admin);
    }

    @Override
    protected List<Page> createPages() {
        return List.of(
                new Page("dashboard", "Dashboard", "Dashboard", "dashboard", false, new DashboardPanel(services, this::showPage)),
                new Page("products", "Products", "Products", "products", true, new CrudPanel<>(new ProductController(services))),
                new Page("orders", "Orders", "Orders", "orders", false, new CrudPanel<>(new OrderController(services))),
                new Page("deliveries", "Deliveries", "Deliveries", "deliveries", false, new CrudPanel<>(new DeliveryController(services))),
                new Page("restocks", "Restocks", "Restocks", "restocks", false, new CrudPanel<>(new RestockController(services))),
                new Page("customers", "Customers", "Customers", "customers", true, new CrudPanel<>(new CustomerController(services))),
                new Page("suppliers", "Suppliers", "Suppliers", "suppliers", false, new CrudPanel<>(new SupplierController(services))),
                new Page("riders", "Riders", "Riders", "rider", false, new CrudPanel<>(new RiderController(services))),
                new Page("administrators", "Admins", "Administrators", "administrators", false,
                        new CrudPanel<>(new AdministratorController(services))),
                new Page("areas", "Areas", "Service Areas", "areas", true, new CrudPanel<>(new ServiceAreaController(services))),
                new Page("pricing", "Pricing", "Pricing & Discounts", "pricing", false, new PricingPanel(services)));
    }

    @Override
    protected String userLabel() {
        Administrator a = (Administrator) user;
        return a == null ? "Administrator" : a.getFullName() + ", " + a.getAdminLevel();
    }
}
