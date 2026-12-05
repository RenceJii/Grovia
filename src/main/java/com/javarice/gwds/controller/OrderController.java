package com.javarice.gwds.controller;

import com.javarice.gwds.model.Order;
import com.javarice.gwds.model.OrderItem;
import com.javarice.gwds.model.OrderStatus;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.table.Column;
import com.javarice.gwds.util.Format;
import java.awt.Window;
import java.util.List;
import javax.swing.JComponent;

/**
 * Orders module as the administrator sees it: read-only oversight of every order (Use case 2).
 * Clients place and cancel orders and suppliers fulfil them, each through their own subclass.
 */
public class OrderController extends ModuleController<Order> {

    public OrderController(Services services) {
        super(services);
    }

    @Override
    public String title() {
        return "Orders";
    }

    @Override
    public String description() {
        return "Oversee every order on the platform. View only: clients place orders and suppliers fulfil them.";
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
    public String emptyHint() {
        return "Orders appear here when clients place them.";
    }

    @Override
    public String entityName() {
        return "Order";
    }

    @Override
    public String addLabel() {
        return "New Order";
    }

    @Override
    public List<Column<Order>> columns() {
        return List.of(
                Column.text("Order No.", 100, Order::getCode),
                Column.of("Date", Column.Kind.DATETIME, 160, Order::getOrderDate),
                Column.text("Customer", 160, o -> o.getCustomer().getFullName()),
                Column.of("Tag", Column.Kind.STATUS, 115, Order::getCustomerTag),
                Column.of("Lines", Column.Kind.INTEGER, 60, o -> o.getItems().size()),
                Column.of("Fulfillment", Column.Kind.STATUS, 120, o -> o.getFulfillment().toString()),
                Column.of("Total", Column.Kind.CURRENCY, 110, Order::getTotalAmount),
                Column.of("Status", Column.Kind.STATUS, 130, o -> o.getStatus().toString()));
    }

    @Override
    public List<Order> loadAll() {
        return newestFirst(services.orders.findAll());
    }

    /** Newest orders on top, as on every other order list. */
    protected static List<Order> newestFirst(List<Order> orders) {
        List<Order> sorted = new java.util.ArrayList<>(orders);
        sorted.sort(java.util.Comparator.comparing(Order::getOrderDate).thenComparing(Order::getId).reversed());
        return sorted;
    }

    @Override
    public int idOf(Order o) {
        return o.getId();
    }

    @Override
    public String label(Order o) {
        return o.getCode();
    }

    @Override
    public String searchText(Order o) {
        StringBuilder sb = new StringBuilder(lower(o.getCode(), o.getCustomer().getFullName(), o.getCustomer().getBusinessName(),
                o.getCustomerTag(), o.getStatus().toString(), o.getNotes()));
        for (OrderItem i : o.getItems()) {
            sb.append(i.getProduct().getName().toLowerCase()).append(' ');
        }
        return sb.toString();
    }

    @Override
    public List<String> filterOptions() {
        List<String> options = new java.util.ArrayList<>();
        options.add("All statuses");
        for (OrderStatus s : OrderStatus.values()) {
            options.add(s.toString());
        }
        options.add("Members only");
        options.add("Non-members only");
        return options;
    }

    @Override
    public boolean matchesFilter(Order o, String option) {
        if ("Members only".equals(option)) {
            return "Member".equals(o.getCustomerTag());
        }
        if ("Non-members only".equals(option)) {
            return "Non-member".equals(o.getCustomerTag());
        }
        return o.getStatus().toString().equals(option);
    }

    @Override
    public RecordDetails details(Order o) {
        RecordDetails d = new RecordDetails(o.getCode(), Format.dateTime(o.getOrderDate()), o.getStatus().toString())
                .section("Customer")
                .field("Customer", o.getCustomer().getFullName() + " (" + o.getCustomerTag() + ")")
                .field("Business", o.getCustomer().getBusinessName())
                .section("Fulfillment")
                .field("Fulfillment", o.getFulfillment().toString());
        if (o.getDelivery() != null) {
            d.field("Delivery", o.getDelivery().getCode() + "  •  " + o.getDelivery().getStatus())
                    .field("Destination", o.getDelivery().getAddress() + ", " + o.getDelivery().getBarangay() + ", Cebu City")
                    .field("Distance", Format.km(o.getDelivery().getDistanceKm()));
        }
        d.section("Amounts")
                .field("Items subtotal", Format.peso(o.getSubtotal()))
                .field("Delivery fee", Format.peso(o.getDeliveryFee())
                        + (o.getDelivery() != null && o.getDelivery().getMemberDiscountAmount() > 0
                        ? "  (member discount -" + Format.peso(o.getDelivery().getMemberDiscountAmount()) + ")" : ""))
                .field("Total amount", Format.peso(o.getTotalAmount()))
                .field("Notes", o.getNotes());
        d.extra("Line items (" + o.getItems().size() + ")", () -> itemsTable(o));
        return d;
    }

    private JComponent itemsTable(Order o) {
        return new com.javarice.gwds.ui.components.OrderLinesView(o.getItems(), true);
    }

    // The administrator only oversees orders: no create, edit, delete or status actions here.

    @Override
    public Order create(Window owner) {
        return null;
    }

    @Override
    public Order edit(Window owner, Order o) {
        return null;
    }

    @Override
    protected void deleteRecord(Order o) throws ValidationException {
        throw new ValidationException("Orders cannot be deleted from this page.");
    }
}
