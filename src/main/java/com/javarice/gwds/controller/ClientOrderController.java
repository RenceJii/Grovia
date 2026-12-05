package com.javarice.gwds.controller;

import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.Order;
import com.javarice.gwds.model.OrderStatus;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.components.Dialogs;
import com.javarice.gwds.ui.forms.OrderForm;
import com.javarice.gwds.ui.table.Column;
import java.awt.Window;
import java.util.List;

/**
 * Client: My Orders. The client places orders for themselves, tracks them with their delivery
 * status, and can cancel only while an order is still Pending. No editing or deleting.
 */
public class ClientOrderController extends OrderController {

    private final Customer client;

    public ClientOrderController(Services services, Customer client) {
        super(services);
        this.client = client;
    }

    @Override
    public String title() {
        return "My Orders";
    }

    @Override
    public String description() {
        return "Your order history and delivery status. Place new purchase orders from the Shop page.";
    }

    @Override
    public boolean canAdd() {
        return false;
    }

    @Override
    public String addLabel() {
        return "Place Order";
    }

    @Override
    public String emptyTitle() {
        return "No orders yet";
    }

    @Override
    public String emptyHint() {
        return "Place your first order. Wholesale and member prices apply automatically.";
    }

    @Override
    public List<Column<Order>> columns() {
        return List.of(
                Column.text("Order No.", 100, Order::getCode),
                Column.of("Date", Column.Kind.DATETIME, 160, Order::getOrderDate),
                Column.of("Lines", Column.Kind.INTEGER, 60, o -> o.getItems().size()),
                Column.of("Fulfillment", Column.Kind.STATUS, 120, o -> o.getFulfillment().toString()),
                Column.of("Total", Column.Kind.CURRENCY, 110, Order::getTotalAmount),
                Column.of("Status", Column.Kind.STATUS, 130, o -> o.getStatus().toString()),
                Column.of("Delivery", Column.Kind.STATUS, 140,
                        o -> o.getDelivery() == null ? "Store Pickup" : o.getDelivery().getStatus().toString()));
    }

    @Override
    public List<Order> loadAll() {
        return services.orders.ordersOf(client);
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
    public Order create(Window owner) {
        OrderForm form = new OrderForm(services, client);
        return showForm(owner, "Place Order", "Build your cart and choose delivery or store pickup.", form, "Place Order",
                () -> services.orders.placeForClient(client, form.toDraft()));
    }

    @Override
    public Order edit(Window owner, Order o) {
        return null;
    }

    @Override
    public List<ExtraAction<Order>> extraActions() {
        return List.of(new ExtraAction<>("Order Again", AppButton.Variant.SECONDARY,
                o -> !o.getItems().isEmpty(),
                (owner, o) -> {
                    OrderForm form = OrderForm.reorder(services, client, o);
                    Order placed = showForm(owner, "Order Again", "A copy of " + o.getCode()
                            + " at today's prices and stock. Change anything before placing it.", form, "Place Order",
                            () -> services.orders.placeForClient(client, form.toDraft()));
                    return placed == null ? null
                            : placed.getCode() + " was placed. It stays Pending until the supplier starts preparing it.";
                }),
                new ExtraAction<>("Cancel Order", AppButton.Variant.SECONDARY,
                o -> o.getStatus() == OrderStatus.PENDING,
                (owner, o) -> {
                    if (!Dialogs.confirm(owner, "Cancel Order", "Cancel " + o.getCode() + "? Its items go back to stock.", "Cancel Order")) {
                        return null;
                    }
                    services.orders.cancelOwn(client, o.getId());
                    return o.getCode() + " was cancelled.";
                }));
    }
}
