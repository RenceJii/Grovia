package com.javarice.gwds.controller;

import com.javarice.gwds.model.Order;
import com.javarice.gwds.model.OrderStatus;
import com.javarice.gwds.model.OrderItem;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.util.Format;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.table.Column;
import java.awt.Window;
import java.util.List;

/**
 * Supplier: orders that contain this supplier's products. The supplier starts preparing a
 * Pending order (Pending to Preparing); nothing else can be changed here.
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
        return "Orders with your products. Start preparing a Pending order; a rider takes it out once it is Preparing.";
    }

    @Override
    public List<Column<Order>> columns() {
        return List.of(
                Column.text("Order No.", 100, Order::getCode),
                Column.of("Date", Column.Kind.DATETIME, 160, Order::getOrderDate),
                Column.text("Client", 170, o -> o.getCustomer().getFullName()),
                Column.text("To prepare", 320, this::pickList),
                Column.of("Fulfillment", Column.Kind.STATUS, 120, o -> o.getFulfillment().toString()),
                Column.of("Status", Column.Kind.STATUS, 130, o -> o.getStatus().toString()));
    }

    /** This supplier's lines of the order, for example "6 kg Bread Flour, 10 sack (25 kg) Sugar". */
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

    /** What the supplier needs to prepare and label the order; other suppliers' lines and the money stay private. */
    @Override
    public RecordDetails details(Order o) {
        RecordDetails d = new RecordDetails(o.getCode(), Format.dateTime(o.getOrderDate()), o.getStatus().toString())
                .section("For")
                .field("Client", o.getCustomer().getFullName())
                .field("Business", o.getCustomer().getBusinessName())
                .field("Fulfillment", o.getFulfillment().toString());
        if (o.getDelivery() != null) {
            d.field("Deliver to", o.getDelivery().getBarangay() + ", Cebu City");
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
        return List.of(new ExtraAction<>("Start Preparing", AppButton.Variant.PRIMARY,
                o -> o.getStatus() == OrderStatus.PENDING,
                (owner, o) -> {
                    services.orders.startPreparing(supplier, o.getId());
                    return o.getCode() + " is now Preparing.";
                }));
    }
}
