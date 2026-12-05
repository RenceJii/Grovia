package com.javarice.gwds.ui;

import com.javarice.gwds.controller.ClientOrderController;
import com.javarice.gwds.model.Customer;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.ui.common.CrudPanel;
import com.javarice.gwds.ui.pages.ChatPanel;
import com.javarice.gwds.ui.pages.ClientShopPanel;
import com.javarice.gwds.ui.pages.MembershipPanel;
import java.util.List;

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
        return List.of(
                new Page("shop", "Shop", "Shop", "products", false, new ClientShopPanel(services, client)),
                new Page("orders", "My Orders", "My Orders", "orders", false, new CrudPanel<>(new ClientOrderController(services, client))),
                new Page("chat", "Messages", "Messages", "chat", false, new ChatPanel(services, client)),
                new Page("membership", "Member", "Membership", "user", true, new MembershipPanel(services, client)));
    }

    @Override
    protected String userLabel() {
        Customer c = (Customer) user;
        return c.getFullName() + ", " + (c.isMember() ? "Member client" : "Client");
    }
}
