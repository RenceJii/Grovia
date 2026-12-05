package com.javarice.gwds.controller;

import com.javarice.gwds.model.Delivery;
import com.javarice.gwds.model.DeliveryStatus;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.table.Column;
import com.javarice.gwds.util.Format;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;

/**
 * Deliveries module as the administrator sees it: read-only oversight of Cebu City deliveries
 * (Use case 3). Suppliers assign riders and riders update deliveries, each through their own page.
 */
public class DeliveryController extends ModuleController<Delivery> {

    public DeliveryController(Services services) {
        super(services);
    }

    @Override
    public String title() {
        return "Deliveries";
    }

    @Override
    public String description() {
        return "Oversee Cebu City deliveries. View only: suppliers assign riders and riders update deliveries.";
    }

    @Override
    public String entityName() {
        return "Delivery";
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
        return "Deliveries appear here when clients place delivery orders.";
    }

    @Override
    public List<Column<Delivery>> columns() {
        return List.of(
                Column.text("Delivery No.", 100, Delivery::getCode),
                Column.text("Order", 95, d -> d.getOrder().getCode()),
                Column.text("Customer", 150, d -> d.getOrder().getCustomer().getFullName()),
                Column.text("Barangay", 120, Delivery::getBarangay),
                Column.text("Rider", 130, d -> d.getRider() == null ? "Not assigned" : d.getRider().getFullName()),
                Column.of("Distance", Column.Kind.KM, 85, Delivery::getDistanceKm),
                Column.of("Fee", Column.Kind.CURRENCY, 90, Delivery::getDeliveryFee),
                Column.of("Status", Column.Kind.STATUS, 140, d -> d.getStatus().toString()),
                Column.of("Updated", Column.Kind.DATETIME, 155, Delivery::getLastUpdated));
    }

    @Override
    public List<Delivery> loadAll() {
        return services.deliveries.findAll();
    }

    @Override
    public int idOf(Delivery d) {
        return d.getId();
    }

    @Override
    public String label(Delivery d) {
        return d.getCode();
    }

    @Override
    public String searchText(Delivery d) {
        return lower(d.getCode(), d.getOrder().getCode(), d.getOrder().getCustomer().getFullName(), d.getBarangay(),
                d.getAddress(), d.getDispatchDetails(), d.getStatus().toString());
    }

    @Override
    public List<String> filterOptions() {
        List<String> options = new ArrayList<>();
        options.add("All statuses");
        for (DeliveryStatus s : DeliveryStatus.values()) {
            options.add(s.toString());
        }
        return options;
    }

    @Override
    public boolean matchesFilter(Delivery d, String option) {
        return d.getStatus().toString().equals(option);
    }

    @Override
    public RecordDetails details(Delivery d) {
        return new RecordDetails(d.getCode(), "For " + d.getOrder().getCode() + "  •  " + d.getOrder().getCustomer().getFullName(),
                d.getStatus().toString())
                .section("Destination")
                .field("Address", d.getAddress())
                .field("Barangay", d.getBarangay() + ", Cebu City")
                .field("Distance from hub", Format.km(d.getDistanceKm()))
                .section("Fee")
                .field("Distance-based fee", Format.peso(d.getFeeBeforeDiscount()))
                .field("Member discount", d.getMemberDiscountAmount() > 0 ? "-" + Format.peso(d.getMemberDiscountAmount()) : "Not applicable")
                .field("Delivery fee charged", Format.peso(d.getDeliveryFee()))
                .section("Dispatch")
                .field("Rider", d.getRider() == null ? "Not assigned yet" : d.getRider().getFullName() + " (" + d.getRider().getContactNumber() + ")")
                .field("Dispatch details", d.getDispatchDetails())
                .field("Order status", d.getOrder().getStatus().toString())
                .field("Last updated", Format.dateTime(d.getLastUpdated()));
    }

    // The administrator only oversees deliveries: no scheduling, editing, deleting or status actions here.

    @Override
    public Delivery create(Window owner) {
        return null;
    }

    @Override
    public Delivery edit(Window owner, Delivery d) {
        return null;
    }

    @Override
    protected void deleteRecord(Delivery d) throws ValidationException {
        throw new ValidationException("Deliveries cannot be deleted from this page.");
    }
}
