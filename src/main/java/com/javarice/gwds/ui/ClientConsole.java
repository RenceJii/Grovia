package com.javarice.gwds.ui;

import com.javarice.gwds.controller.ClientOrderController;
import com.javarice.gwds.controller.MyReportsController;
import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.Order;
import com.javarice.gwds.model.User;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.ui.common.CrudPanel;
import com.javarice.gwds.ui.pages.ChatPanel;
import com.javarice.gwds.ui.pages.ClientShopPanel;
import com.javarice.gwds.ui.pages.MembershipPanel;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Client console: Shop & Purchase Orders (with product details + Add to Cart),
 * My Orders history, and Membership tiers.
 */
public class ClientConsole extends ConsoleFrame {

    public ClientConsole(Services services, Customer client) {
        super("Grovia — Client", services, client);
    }

    @Override
    protected List<Page> createPages() {
        Customer client = (Customer) user;
        ClientShopPanel shopPanel = new ClientShopPanel(services, client);
        java.util.function.Consumer<Order> reorderToShop = order -> {
            showPage("shop");
            shopPanel.loadOrderIntoCart(order);
        };
        java.util.function.BiConsumer<User, String> messageUser = (peer, prefill) -> {
            showPage("chat");
            if (page("chat") instanceof ChatPanel cp) {
                cp.openConversation(peer, prefill);
            }
        };
        return List.of(
                new Page("shop", "Shop", "Shop", "products", false, shopPanel),
                new Page("orders", "My Orders", "My Orders", "orders", false,
                        new CrudPanel<>(new ClientOrderController(services, client, false, reorderToShop, messageUser))),
                new Page("history", "History", "Order History", "history", false,
                        new CrudPanel<>(new ClientOrderController(services, client, true, reorderToShop, messageUser))),
                new Page("chat", "Messages", "Messages", "chat", true, new ChatPanel(services, client)),
                new Page("membership", "Member", "Membership", "user", false, new MembershipPanel(services, client)),
                new Page("reports", "Reports", "My Reports", "alert", false, new CrudPanel<>(new MyReportsController(services, client))));
    }

    @Override
    protected Map<String, Integer> railBadges() {
        Customer client = (Customer) user;
        Map<String, Integer> badges = new LinkedHashMap<>();
        if (client == null) {
            return badges;
        }
        int activeOrders = (int) services.orders.ordersOf(client).stream()
                .filter(o -> !o.getStatus().isFinished()).count();
        int unreadChat = services.chat.totalUnreadCount(client);
        badges.put("orders", activeOrders);
        badges.put("chat", unreadChat);
        return badges;
    }

    @Override
    protected List<PaletteEntry> paletteRecords() {
        Customer client = (Customer) user;
        List<PaletteEntry> out = new java.util.ArrayList<>();
        if (client == null) {
            return out;
        }
        for (Order o : services.orders.ordersOf(client)) {
            out.add(new PaletteEntry(o.getCode() + "  ·  " + o.getStatus(),
                    o.getStatus().isFinished() ? "Order History" : "Active Order",
                    () -> openPage(o.getStatus().isFinished() ? "history" : "orders", null, o.getId())));
        }
        return out;
    }

    @Override
    protected String userLabel() {
        Customer c = (Customer) user;
        return c.getFullName() + ", " + (c.isMember() ? "Member client" : "Client");
    }
}
