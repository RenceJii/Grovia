package com.javarice.gwds.ui;

import com.javarice.gwds.controller.ClientOrderController;
import com.javarice.gwds.controller.ClientShopController;
import com.javarice.gwds.model.Customer;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.ui.common.CrudPanel;
import com.javarice.gwds.ui.pages.MembershipPanel;
import java.util.List;

/**
 * Client console: browse products at the client's own prices, place and track their own
 * orders, and apply for membership. No business data of other clients is reachable from here.
 */
public class ClientConsole extends ConsoleFrame {

    public ClientConsole(Services services, Customer client) {
        super("Grovia — Client", services, client);
    }

    @Override
    protected List<Page> createPages() {
        Customer client = (Customer) user;
        return List.of(
                new Page("shop", "Shop", "Shop", "products", false, new CrudPanel<>(new ClientShopController(services, client))),
                new Page("orders", "My Orders", "My Orders", "orders", false, new CrudPanel<>(new ClientOrderController(services, client))),
                new Page("membership", "Member", "Membership", "user", true, new MembershipPanel(services, client)));
    }

    @Override
    protected String userLabel() {
        Customer c = (Customer) user;
        return c.getFullName() + ", " + (c.isMember() ? "Member client" : "Client");
    }
}
