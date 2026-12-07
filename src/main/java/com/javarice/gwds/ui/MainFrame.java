package com.javarice.gwds.ui;

import com.javarice.gwds.controller.AdministratorController;
import com.javarice.gwds.controller.CustomerController;
import com.javarice.gwds.controller.DeliveryController;
import com.javarice.gwds.controller.OrderController;
import com.javarice.gwds.controller.ProductController;
import com.javarice.gwds.controller.ReportController;
import com.javarice.gwds.controller.RiderController;
import com.javarice.gwds.controller.ServiceAreaController;
import com.javarice.gwds.controller.SupplierController;
import com.javarice.gwds.controller.UserAccountsController;
import com.javarice.gwds.model.Administrator;
import com.javarice.gwds.model.DeliveryStatus;
import com.javarice.gwds.model.MembershipStatus;
import com.javarice.gwds.model.OrderStatus;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.ui.common.CrudPanel;
import com.javarice.gwds.ui.pages.ChatPanel;
import com.javarice.gwds.ui.pages.DashboardPanel;
import com.javarice.gwds.ui.pages.PricingPanel;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
        java.util.function.Supplier<com.javarice.gwds.model.User> actingAdmin =
                () -> user != null ? user : services.administrators.currentAdministrator();
        return List.of(
                new Page("dashboard", "Dashboard", "Dashboard", "dashboard", false, new DashboardPanel(services, this::openPage)),
                new Page("products", "Products", "Products", "products", true, new CrudPanel<>(new ProductController(services))),
                new Page("orders", "Orders", "Orders", "orders", false, new CrudPanel<>(new OrderController(services))),
                new Page("deliveries", "Deliveries", "Deliveries", "deliveries", false, new CrudPanel<>(new DeliveryController(services))),
                new Page("customers", "Customers", "Customers", "customers", true, new CrudPanel<>(new CustomerController(services))),
                new Page("suppliers", "Suppliers", "Suppliers", "suppliers", false, new CrudPanel<>(new SupplierController(services))),
                new Page("riders", "Riders", "Riders", "rider", false, new CrudPanel<>(new RiderController(services))),
                new Page("administrators", "Admins", "Administrators", "administrators", false,
                        new CrudPanel<>(new AdministratorController(services))),
                new Page("areas", "Areas", "Service Areas", "areas", true, new CrudPanel<>(new ServiceAreaController(services))),
                new Page("pricing", "Fees", "Delivery Fee Rules", "pricing", false, new PricingPanel(services)),
                new Page("chat", "Messages", "Supplier Messages", "chat", true,
                        new ChatPanel(services, () -> user != null ? user : services.administrators.currentAdministrator())),
                new Page("reports", "Reports", "User Reports", "alert", false, new CrudPanel<>(new ReportController(services, actingAdmin))),
                new Page("users", "Users", "All Users", "user", false, new CrudPanel<>(new UserAccountsController(services, actingAdmin))));
    }

    @Override
    protected Map<String, Integer> railBadges() {
        Map<String, Integer> badges = new LinkedHashMap<>();
        int pendingOrders = (int) services.orders.findAll().stream()
                .filter(o -> o.getStatus() == OrderStatus.PENDING).count();
        int deliveryAlerts = (int) services.deliveries.findAll().stream()
                .filter(d -> d.getOrder().getStatus() != OrderStatus.CANCELLED
                        && ((d.getStatus() == DeliveryStatus.PENDING && !d.hasDispatch())
                        || d.getStatus() == DeliveryStatus.FAILED))
                .count();
        int customerReviews = (int) services.customers.findAll().stream()
                .filter(c -> c.getMembershipStatus() == MembershipStatus.PENDING || c.isFlaggedForCancellations())
                .count();
        int unverifiedSuppliers = (int) services.suppliers.findAll().stream()
                .filter(s -> !s.isVerified()).count();
        com.javarice.gwds.model.User acting = user != null ? user : services.administrators.currentAdministrator();
        int unreadChat = acting == null ? 0 : services.chat.totalUnreadCount(acting);
        int openReports = (int) services.reports.openCount();
        badges.put("orders", pendingOrders);
        badges.put("deliveries", deliveryAlerts);
        badges.put("customers", customerReviews);
        badges.put("suppliers", unverifiedSuppliers);
        badges.put("chat", unreadChat);
        badges.put("reports", openReports);
        return badges;
    }

    /** Ctrl+K Quick Command Palette: open bulk orders by code/buyer and all suppliers. */
    @Override
    protected List<PaletteEntry> paletteRecords() {
        List<PaletteEntry> out = new java.util.ArrayList<>();
        for (com.javarice.gwds.model.Order o : services.orders.findAll()) {
            if (!o.getStatus().isFinished()) {
                out.add(new PaletteEntry(o.getCode() + "  ·  " + o.getCustomer().getFullName(), "Open Order",
                        () -> openPage("orders", null, o.getId())));
            }
        }
        for (com.javarice.gwds.model.Supplier s : services.suppliers.findAll()) {
            out.add(new PaletteEntry(s.getCompanyName(), "Supplier", () -> openPage("suppliers", null, s.getId())));
        }
        return out;
    }

    @Override
    protected String userLabel() {
        Administrator a = (Administrator) user;
        return a == null ? "Administrator" : a.getFullName() + ", " + a.getAdminLevel();
    }
}
