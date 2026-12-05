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
 */
public class SupplierOrderController extends OrderController {

    private final Supplier supplier;

    public SupplierOrderController(Services services, Supplier supplier) {
        super(services);
        this.supplier = supplier;
    }

    @Override
    public String title() {
        return "Orders to Prepare";
    }

    @Override
    public String description() {
        return "Prepare orders, mark Direct Purchase pickups, or assign an active Rider to delivery orders.";
    }

    @Override
    public List<Column<Order>> columns() {
        return List.of(
                Column.text("Order No.", 95, Order::getCode),
                Column.of("Date", Column.Kind.DATETIME, 150, Order::getOrderDate),
                Column.text("Client", 150, o -> o.getCustomer().getFullName()),
                Column.text("To prepare", 260, this::pickList),
                Column.of("Fulfillment", Column.Kind.STATUS, 115, o -> o.getFulfillment().toString()),
                Column.text("Assigned Rider", 145, o -> o.getDelivery() == null || o.getDelivery().getRider() == null
                        ? (o.getFulfillment() == FulfillmentType.PICKUP ? "No rider (Pickup)" : "Unassigned")
                        : o.getDelivery().getRider().getFullName()),
                Column.of("Status", Column.Kind.STATUS, 130, o -> o.getStatus().toString()));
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
                .section("For")
                .field("Client", o.getCustomer().getFullName())
                .field("Business", o.getCustomer().getBusinessName())
                .field("Fulfillment", o.getFulfillment().toString());
        if (o.getDelivery() != null) {
            d.field("Deliver to", o.getDelivery().getBarangay() + ", Cebu City")
                    .field("Assigned rider", o.getDelivery().getRider() == null
                            ? "Not assigned yet"
                            : o.getDelivery().getRider().getFullName() + " (" + o.getDelivery().getRider().getVehicle() + ")");
        }
        d.field("Notes", o.getNotes());
        int others = o.getItems().size() - mine(o).size();
        d.extra("Your items to prepare (" + mine(o).size() + ")" + (others > 0 ? ", plus " + others + " from other suppliers" : ""),
                () -> new com.javarice.gwds.ui.components.OrderLinesView(mine(o), false));
        return d;
    }

    @Override
    public List<Order> loadAll() {
        return services.orders.ordersForSupplier(supplier);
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

    @Override
    public List<ExtraAction<Order>> extraActions() {
        return List.of(
                new ExtraAction<>("Start Preparing", AppButton.Variant.PRIMARY,
                        o -> o.getStatus() == OrderStatus.PENDING,
                        (owner, o) -> {
                            services.orders.startPreparing(supplier, o.getId());
                            return o.getCode() + " is now Preparing.";
                        }),
                new ExtraAction<>("Assign Rider", AppButton.Variant.SECONDARY,
                        o -> o.getFulfillment() == FulfillmentType.DELIVERY
                                && o.getDelivery() != null
                                && o.getDelivery().getStatus() == DeliveryStatus.PENDING
                                && (o.getStatus() == OrderStatus.PENDING || o.getStatus() == OrderStatus.PREPARING),
                        this::assignRider),
                new ExtraAction<>("Direct Purchase", AppButton.Variant.SECONDARY,
                        o -> (o.getStatus() == OrderStatus.PENDING || o.getStatus() == OrderStatus.PREPARING)
                                && (o.getDelivery() == null || o.getDelivery().getStatus() != DeliveryStatus.OUT_FOR_DELIVERY),
                        (owner, o) -> {
                            if (!Dialogs.confirm(owner, "Mark Direct Purchase",
                                    "Mark " + o.getCode() + " as Direct Purchase (walk-in / direct pickup without a rider)?",
                                    "Mark Direct Purchase")) {
                                return null;
                            }
                            services.orders.markDirectPurchase(supplier, o.getId());
                            return o.getCode() + " is now marked Direct Purchase (no rider required).";
                        }),
                new ExtraAction<>("Complete Pickup", AppButton.Variant.PRIMARY,
                        o -> o.getStatus() == OrderStatus.DIRECT_PURCHASE
                                || (o.getStatus() == OrderStatus.PREPARING && o.getFulfillment() == FulfillmentType.PICKUP),
                        (owner, o) -> {
                            services.orders.completeDirectPurchase(supplier, o.getId());
                            return o.getCode() + " was marked Completed.";
                        }));
    }

    private String assignRider(Window owner, Order o) {
        List<Rider> activeRiders = services.riders.active();
        if (activeRiders.isEmpty()) {
            Dialogs.error(owner, "Assign Rider", "No active riders are currently available.");
            return null;
        }
        FormPanel form = new FormPanel(1);
        form.addFull(new JLabel("Order " + o.getCode() + "  •  Deliver to " + o.getDelivery().getBarangay()));
        JComboBox<Rider> riderBox = form.addField("Active Rider", Fields.combo(activeRiders), true, 1,
                "Only riders with status Active appear here.");
        if (o.getDelivery().getRider() != null && activeRiders.contains(o.getDelivery().getRider())) {
            riderBox.setSelectedItem(o.getDelivery().getRider());
        }
        FormDialog dlg = new FormDialog(owner, "Assign Rider to " + o.getCode(),
                "Select an active rider to handle this delivery.", form, "Assign Rider");
        Rider[] assigned = new Rider[1];
        dlg.setSaveAction(() -> {
            Rider chosen = (Rider) riderBox.getSelectedItem();
            services.deliveries.assignRider(supplier, o.getDelivery().getId(), chosen);
            assigned[0] = chosen;
        });
        if (!dlg.open() || assigned[0] == null) {
            return null;
        }
        return "Assigned " + assigned[0].getFullName() + " to " + o.getCode() + ".";
    }
}
