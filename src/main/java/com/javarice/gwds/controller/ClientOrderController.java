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
 * Client orders, in two pages: My Orders lists the orders still in progress, Order History the
 * ones that are Delivered, Completed or Cancelled. An order moves to the history page as soon as
 * it finishes. The client can cancel only while an order is still Pending. No editing or deleting.
 */
public class ClientOrderController extends OrderController {

    private final Customer client;
    /** True for the Order History page, false for the active orders on My Orders. */
    private final boolean history;
    private final java.util.function.Consumer<Order> onReorderToShop;
    private final java.util.function.BiConsumer<com.javarice.gwds.model.User, String> onMessageUser;

    public ClientOrderController(Services services, Customer client) {
        this(services, client, false, null, null);
    }

    public ClientOrderController(Services services, Customer client, boolean history) {
        this(services, client, history, null, null);
    }

    public ClientOrderController(Services services, Customer client, boolean history,
                                 java.util.function.Consumer<Order> onReorderToShop,
                                 java.util.function.BiConsumer<com.javarice.gwds.model.User, String> onMessageUser) {
        super(services);
        this.client = client;
        this.history = history;
        this.onReorderToShop = onReorderToShop;
        this.onMessageUser = onMessageUser;
    }

    @Override
    public String title() {
        return history ? "Order History" : "My Orders";
    }

    @Override
    public String description() {
        return history
                ? "Orders that were delivered, completed or cancelled."
                : "Orders still in progress and their delivery status. Finished orders move to Order History.";
    }

    @Override
    public boolean showsDetailsPanel() {
        return true;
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
        return history ? "No finished orders yet" : "No orders in progress";
    }

    @Override
    public String emptyHint() {
        return history
                ? "Delivered, completed and cancelled orders appear here."
                : "Place an order from the Shop page. Finished orders are in Order History.";
    }

    @Override
    public List<Column<Order>> columns() {
        return List.of(
                Column.text("Order No.", 95, Order::getCode),
                Column.withIcon("Products", 220, o -> itemsSummary(o.getItems()),
                        o -> com.javarice.gwds.ui.components.ProductImages.orderThumb(o.getItems(), 30)),
                Column.of("Date", Column.Kind.DATETIME, 150, Order::getOrderDate),
                Column.of("Lines", Column.Kind.INTEGER, 55, o -> o.getItems().size()),
                Column.of("Fulfillment", Column.Kind.STATUS, 115, o -> o.getFulfillment().toString()),
                Column.of("Total", Column.Kind.CURRENCY, 105, Order::getTotalAmount),
                Column.of("Status", Column.Kind.STATUS, 120, o -> o.getStatus().toString()),
                Column.of("Delivery", Column.Kind.STATUS, 130,
                        o -> o.getDelivery() == null ? "Store Pickup" : o.getDelivery().getStatus().toString()));
    }

    private static boolean isCompletedOrFinished(Order o) {
        return o.getStatus().isFinished()
                || (o.getDelivery() != null && o.getDelivery().getStatus() == com.javarice.gwds.model.DeliveryStatus.DELIVERED);
    }

    @Override
    public List<Order> loadAll() {
        return services.orders.ordersOf(client).stream()
                .filter(o -> isCompletedOrFinished(o) == history)
                .toList();
    }

    @Override
    public List<String> filterOptions() {
        List<String> options = new java.util.ArrayList<>();
        options.add("All statuses");
        for (OrderStatus s : OrderStatus.values()) {
            if (s != OrderStatus.DELIVERED && s.isFinished() == history) {
                options.add(s.toString());
            }
        }
        return options;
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
        List<ExtraAction<Order>> actions = new java.util.ArrayList<>();
        actions.add(new ExtraAction<>("Order Again", AppButton.Variant.SECONDARY,
                o -> !o.getItems().isEmpty(),
                (owner, o) -> {
                    if (onReorderToShop != null) {
                        onReorderToShop.accept(o);
                        return null;
                    }
                    OrderForm form = OrderForm.reorder(services, client, o);
                    Order placed = showForm(owner, "Order Again", "A copy of " + o.getCode()
                            + " at today's prices and stock. Change anything before placing it.", form, "Place Order",
                            () -> services.orders.placeForClient(client, form.toDraft()));
                    return placed == null ? null
                            : placed.getCode() + " was placed. It stays Pending until the supplier starts preparing it.";
                }));
        if (!history) {
            actions.add(new ExtraAction<>("Cancel Order", AppButton.Variant.DANGER,
                    o -> o.getStatus() == OrderStatus.PENDING,
                    (owner, o) -> {
                        if (!Dialogs.confirm(owner, "Cancel Order", "Cancel " + o.getCode() + "? Its items go back to stock.", "Cancel Order")) {
                            return null;
                        }
                        services.orders.cancelOwn(client, o.getId());
                        return o.getCode() + " was cancelled.";
                    }));
        }
        if (onMessageUser != null) {
            actions.add(new ExtraAction<>("Message Supplier", AppButton.Variant.SECONDARY,
                    o -> !o.getItems().isEmpty() && o.getItems().get(0).getProduct().getSupplier() != null,
                    (owner, o) -> {
                        onMessageUser.accept(o.getItems().get(0).getProduct().getSupplier(),
                                "Regarding order " + o.getCode() + ": ");
                        return null;
                    }));
        }
        return actions;
    }
}
