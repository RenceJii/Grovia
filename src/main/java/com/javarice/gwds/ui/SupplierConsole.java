package com.javarice.gwds.ui;

import com.javarice.gwds.controller.MyReportsController;
import com.javarice.gwds.controller.SupplierOrderController;
import com.javarice.gwds.controller.SupplierProductController;
import com.javarice.gwds.controller.SupplierRestockController;
import com.javarice.gwds.model.DeliveryStatus;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.model.User;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.ui.common.CrudPanel;
import com.javarice.gwds.ui.pages.ChatPanel;
import com.javarice.gwds.ui.pages.SupplierFinancialPanel;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
        java.util.function.BiConsumer<User, String> messageUser = (peer, prefill) -> {
            showPage("chat");
            if (page("chat") instanceof ChatPanel cp) {
                cp.openConversation(peer, prefill);
            }
        };
        return List.of(
                new Page("dashboard", "Financials", "Financial Dashboard", "sales", false,
                        new SupplierFinancialPanel(services, s, this::showPage)),
                new Page("products", "Products", "My Products", "products", false,
                        new CrudPanel<>(new SupplierProductController(services, s))),
                new Page("orders", "Prepare", "Orders to Prepare", "orders", false,
                        new CrudPanel<>(new SupplierOrderController(services, s, false, messageUser))),
                new Page("history", "History", "Order History", "history", false,
                        new CrudPanel<>(new SupplierOrderController(services, s, true, messageUser))),
                new Page("restocks", "Restocks", "My Restocks", "restocks", false,
                        new CrudPanel<>(new SupplierRestockController(services, s))),
                new Page("chat", "Messages", "Messages & Admin Escalation", "chat", true, new ChatPanel(services, s)),
                new Page("reports", "Reports", "My Reports", "alert", false, new CrudPanel<>(new MyReportsController(services, s))));
    }

    @Override
    protected Map<String, Integer> railBadges() {
        Supplier s = (Supplier) user;
        Map<String, Integer> badges = new LinkedHashMap<>();
        if (s == null) {
            return badges;
        }
        int lowStock = (int) services.products.productsOf(s).stream()
                .filter(p -> p.isRegistered() && p.isLowStock()).count();
        int activeOrders = (int) services.orders.ordersForSupplier(s).stream()
                .filter(o -> !o.getStatus().isFinished()
                        && (o.getDelivery() == null || o.getDelivery().getStatus() != DeliveryStatus.DELIVERED))
                .count();
        int unreadChat = services.chat.totalUnreadCount(s);
        badges.put("products", lowStock);
        badges.put("orders", activeOrders);
        badges.put("chat", unreadChat);
        return badges;
    }

    @Override
    protected List<PaletteEntry> paletteRecords() {
        Supplier s = (Supplier) user;
        List<PaletteEntry> out = new java.util.ArrayList<>();
        if (s == null) {
            return out;
        }
        for (com.javarice.gwds.model.Order o : services.orders.ordersForSupplier(s)) {
            if (!o.getStatus().isFinished()) {
                out.add(new PaletteEntry(o.getCode() + "  ·  " + o.getCustomer().getFullName(), "Prepare Order",
                        () -> openPage("orders", null, o.getId())));
            }
        }
        for (com.javarice.gwds.model.Product p : services.products.productsOf(s)) {
            out.add(new PaletteEntry(p.getName() + "  (" + p.getStockStatus() + ")", "My Product",
                    () -> openPage("products", null, p.getId())));
        }
        return out;
    }

    @Override
    protected String userLabel() {
        return ((Supplier) user).getCompanyName() + ", Supplier";
    }
}
