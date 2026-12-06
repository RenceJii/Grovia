package com.javarice.gwds.controller;

import com.javarice.gwds.model.DeliveryStatus;
import com.javarice.gwds.model.FulfillmentType;
import com.javarice.gwds.model.Order;
import com.javarice.gwds.model.OrderItem;
import com.javarice.gwds.model.OrderStatus;
import com.javarice.gwds.model.Rider;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.components.Dialogs;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.FormDialog;
import com.javarice.gwds.ui.components.FormPanel;
import com.javarice.gwds.ui.table.Column;
import com.javarice.gwds.util.Format;
import java.awt.Window;
import java.util.List;
import javax.swing.JComboBox;
import javax.swing.JLabel;

/**
 * Supplier: orders that contain this supplier's products.
 * Supports Start Preparing, Direct Purchase (walk-in/direct pickup without a rider),
 * Complete Pickup, and Rider delivery assignment (Supplier -> Rider).
 * Two pages: Orders to Prepare holds the active orders; Order History the Delivered, Completed
 * and Cancelled ones, which move there as soon as they finish.
 */
public class SupplierOrderController extends OrderController {

    private final Supplier supplier;
    /** True for the Order History page, false for the active Orders to Prepare. */
    private final boolean history;
    private final java.util.function.BiConsumer<com.javarice.gwds.model.User, String> onMessageUser;

    public SupplierOrderController(Services services, Supplier supplier) {
        this(services, supplier, false, null);
    }

    public SupplierOrderController(Services services, Supplier supplier, boolean history) {
        this(services, supplier, history, null);
    }

    public SupplierOrderController(Services services, Supplier supplier, boolean history,
                                   java.util.function.BiConsumer<com.javarice.gwds.model.User, String> onMessageUser) {
        super(services);
        this.supplier = supplier;
        this.history = history;
        this.onMessageUser = onMessageUser;
    }

    @Override
    public String title() {
        return history ? "Order History" : "Orders to Prepare";
    }

    @Override
    public String description() {
        return history
                ? "Completed (delivered and pickup) and cancelled orders with your products."
                : "Pending deliveries and active orders awaiting preparation, pickup, or rider delivery. Delivered orders move directly to Order History as Completed.";
    }

    @Override
    public boolean showsDetailsPanel() {
        return true;
    }

    @Override
    public String emptyTitle() {
        return history ? "No completed or cancelled orders yet" : "No pending deliveries or orders";
    }

    @Override
    public String emptyHint() {
        return history
                ? "Delivered orders move directly here as Completed, alongside completed pickups and cancelled orders."
                : "Pending deliveries and new orders appear here. Delivered orders move directly to Order History as Completed.";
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
    public List<Column<Order>> columns() {
        return List.of(
                Column.text("Order No.", 95, Order::getCode),
                Column.of("Date", Column.Kind.DATETIME, 145, Order::getOrderDate),
                Column.text("Client", 140, o -> o.getCustomer().getFullName()),
                Column.withIcon(history ? "Products" : "To prepare", 240, this::pickList,
                        o -> com.javarice.gwds.ui.components.ProductImages.orderThumb(mine(o), 30)),
                Column.of("Fulfillment", Column.Kind.STATUS, 105, o -> o.getFulfillment().toString()),
                Column.text("Assigned Rider", 135, o -> o.getDelivery() == null || o.getDelivery().getRider() == null
                        ? (o.getFulfillment() == FulfillmentType.PICKUP ? "No rider (Pickup)" : "Unassigned")
                        : o.getDelivery().getRider().getFullName()),
                Column.of("Delivery", Column.Kind.STATUS, 130,
                        o -> o.getDelivery() == null ? "Store Pickup" : o.getDelivery().getStatus().toString()),
                Column.of("Status", Column.Kind.STATUS, 120, o -> o.getStatus().toString()));
    }

    private String pickList(Order o) {
        StringBuilder s = new StringBuilder();
        for (OrderItem i : mine(o)) {
            s.append(s.length() == 0 ? "" : ", ").append(i.getQuantity()).append(' ').append(i.getProduct().getUnit())
                    .append(' ').append(i.getProduct().getName());
        }
        return s.toString();
    }

    private List<OrderItem> mine(Order o) {
        List<OrderItem> lines = new java.util.ArrayList<>();
        for (OrderItem i : o.getItems()) {
            if (i.getProduct().getSupplier() == supplier) {
                lines.add(i);
            }
        }
        return lines;
    }

    @Override
    public RecordDetails details(Order o) {
        RecordDetails d = new RecordDetails(o.getCode(), Format.dateTime(o.getOrderDate()), o.getStatus().toString())
                .headerWidget(() -> new com.javarice.gwds.ui.components.FulfillmentTimeline(o))
                .section("For")
                .field("Client", o.getCustomer().getFullName())
                .field("Contact", o.getCustomer().getContactNumber())
                .field("Business", o.getCustomer().getBusinessName())
                .field("Fulfillment", o.getFulfillment().toString());
        if (o.getDelivery() != null) {
            d.field("Deliver to", o.getDelivery().getBarangay() + ", Cebu City")
                    .field("Delivery status", o.getDelivery().getStatus().toString())
                    .field("Assigned rider", o.getDelivery().getRider() == null
                            ? "Not assigned yet"
                            : o.getDelivery().getRider().getFullName() + " (" + o.getDelivery().getRider().getVehicle() + ")")
                    .field("Dispatch notes", o.getDelivery().getDispatchDetails());
        }
        d.field("Notes", o.getNotes());
        int others = o.getItems().size() - mine(o).size();
        d.extra("Your items to prepare (" + mine(o).size() + ")" + (others > 0 ? ", plus " + others + " from other suppliers" : ""),
                () -> new com.javarice.gwds.ui.components.OrderLinesView(mine(o), false))
                .extraFirst()
                .extraText(RecordDetails.itemLines(mine(o)));
        return d;
    }

    private static boolean isCompletedOrFinished(Order o) {
        return o.getStatus().isFinished()
                || (o.getDelivery() != null && o.getDelivery().getStatus() == DeliveryStatus.DELIVERED);
    }

    @Override
    public List<Order> loadAll() {
        return services.orders.ordersForSupplier(supplier).stream()
                .filter(o -> isCompletedOrFinished(o) == history)
                .toList();
    }

    @Override
    public boolean canAdd() {
        return false;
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
        return null;
    }

    @Override
    public Order edit(Window owner, Order o) {
        return null;
    }

    private boolean allMine(Order o) {
        return !o.getItems().isEmpty() && mine(o).size() == o.getItems().size();
    }

    @Override
    public List<ExtraAction<Order>> extraActions() {
        List<ExtraAction<Order>> actions = new java.util.ArrayList<>();
        if (!history) {
            actions.add(ExtraAction.async("Start Preparing", AppButton.Variant.SECONDARY,
                    o -> o.getStatus() == OrderStatus.PENDING,
                    (owner, o) -> {
                        services.orders.startPreparing(supplier, o.getId());
                        return o.getCode() + " is now Preparing.";
                    }));
            actions.add(new ExtraAction<>("Assign Rider", AppButton.Variant.PRIMARY,
                    o -> o.getFulfillment() == FulfillmentType.DELIVERY
                            && o.getDelivery() != null
                            && (o.getDelivery().getStatus() == DeliveryStatus.PENDING
                                || o.getDelivery().getStatus() == DeliveryStatus.FAILED)
                            && (o.getStatus() == OrderStatus.PENDING || o.getStatus() == OrderStatus.PREPARING),
                    this::assignRider));
            actions.add(new ExtraAction<>("Direct Purchase", AppButton.Variant.SECONDARY,
                    o -> (o.getStatus() == OrderStatus.PENDING || o.getStatus() == OrderStatus.PREPARING)
                            && (o.getFulfillment() == FulfillmentType.PICKUP || allMine(o))
                            && (o.getDelivery() == null || o.getDelivery().getStatus() != DeliveryStatus.OUT_FOR_DELIVERY),
                    (owner, o) -> {
                        String extra = o.getDelivery() != null && o.getDelivery().getRider() != null
                                ? "\n\nNote: This will detach assigned rider " + o.getDelivery().getRider().getFullName() + "."
                                : "";
                        if (!Dialogs.confirm(owner, "Mark Direct Purchase",
                                "Mark " + o.getCode() + " as Direct Purchase (walk-in / direct pickup without a rider)?" + extra,
                                "Mark Direct Purchase")) {
                            return null;
                        }
                        services.orders.markDirectPurchase(supplier, o.getId());
                        return o.getCode() + " is now marked Direct Purchase (no rider required).";
                    }));
            actions.add(ExtraAction.async("Complete Pickup", AppButton.Variant.PRIMARY,
                    o -> o.getStatus() == OrderStatus.DIRECT_PURCHASE
                            || (o.getStatus() == OrderStatus.PREPARING && o.getFulfillment() == FulfillmentType.PICKUP),
                    (owner, o) -> {
                        services.orders.completeDirectPurchase(supplier, o.getId());
                        return o.getCode() + " was marked Completed.";
                    }));
            actions.add(new ExtraAction<>("Cancel Order", AppButton.Variant.DANGER,
                    o -> (o.getStatus() == OrderStatus.PENDING || o.getStatus() == OrderStatus.PREPARING)
                            && (o.getDelivery() == null || o.getDelivery().getStatus() != DeliveryStatus.OUT_FOR_DELIVERY),
                    (owner, o) -> {
                        if (!Dialogs.confirm(owner, "Cancel Order",
                                "Cancel " + o.getCode() + " and restore all reserved stock to inventory?", "Cancel Order")) {
                            return null;
                        }
                        services.orders.supplierCancel(supplier, o.getId());
                        return o.getCode() + " was cancelled and stock restored.";
                    }));
        }
        if (onMessageUser != null) {
            actions.add(new ExtraAction<>("Message Client", AppButton.Variant.SECONDARY,
                    o -> o.getCustomer() != null && !"Walk-in Customer".equalsIgnoreCase(o.getCustomer().getFullName()),
                    (owner, o) -> {
                        onMessageUser.accept(o.getCustomer(), "Regarding " + o.getCode() + ": ");
                        return null;
                    }));
        }
        return actions;
    }

    private String assignRider(Window owner, Order o) {
        List<Rider> activeRiders = services.riders.active();
        if (activeRiders.isEmpty()) {
            Dialogs.error(owner, "Assign Rider", "No active riders are currently available.");
            return null;
        }
        boolean wasFailed = o.getDelivery().getStatus() == DeliveryStatus.FAILED;
        boolean wasPending = o.getStatus() == OrderStatus.PENDING;
        FormPanel form = new FormPanel(1);
        JLabel hdr = new JLabel("Order " + o.getCode() + "  •  Deliver to " + o.getDelivery().getBarangay()
                + (wasFailed ? "  (Re-dispatch after Failed Delivery)" : ""));
        hdr.setForeground(com.javarice.gwds.ui.theme.Theme.text());
        form.addFull(hdr);
        JComboBox<Rider> riderBox = form.addField("Active Rider", Fields.combo(activeRiders), true, 1,
                wasPending ? "Saving automatically advances this order to Preparing and dispatches the selected rider."
                        : "Only riders with status Active appear here.");
        if (o.getDelivery().getRider() != null && activeRiders.contains(o.getDelivery().getRider())) {
            riderBox.setSelectedItem(o.getDelivery().getRider());
        }
        FormDialog dlg = new FormDialog(owner, (wasFailed ? "Re-dispatch " : "Prepare & Assign Rider to ") + o.getCode(),
                "Select an active rider to handle this delivery.", form, "Assign Rider");
        dlg.setAsync(savesToDatabase());
        Rider[] assigned = new Rider[1];
        dlg.setSaveAction(() -> {
            Rider chosen = (Rider) riderBox.getSelectedItem();
            services.orders.prepareAndAssignRider(supplier, o.getId(), chosen);
            assigned[0] = chosen;
        });
        if (!dlg.open() || assigned[0] == null) {
            return null;
        }
        return (wasFailed ? "Re-dispatched " : "Prepared & assigned ") + assigned[0].getFullName() + " to " + o.getCode() + ".";
    }
}
