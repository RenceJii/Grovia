package com.javarice.gwds.controller;

import com.javarice.gwds.model.Delivery;
import com.javarice.gwds.model.DeliveryStatus;
import com.javarice.gwds.model.OrderStatus;
import com.javarice.gwds.model.Rider;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.components.Dialogs;
import com.javarice.gwds.ui.table.Column;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;

/**
 * Rider: My Deliveries. Only deliveries assigned to this rider; the default view keeps
 * only active deliveries (Pending Dispatch / Out for Delivery) in the main queue while
 * Completed History (Delivered / Failed) remains accessible via the filter dropdown.
 */
public class RiderDeliveryController extends DeliveryController {

    public static final String FILTER_ACTIVE = "Active Deliveries";
    public static final String FILTER_HISTORY = "Completed History";
    public static final String FILTER_ALL = "All statuses";

    private final Rider rider;
    private String viewFilter = FILTER_ACTIVE;
    private Runnable onDeliveriesChanged;

    public RiderDeliveryController(Services services, Rider rider) {
        super(services);
        this.rider = rider;
    }

    public void setViewFilter(String viewFilter) {
        this.viewFilter = viewFilter == null ? FILTER_ACTIVE : viewFilter;
    }

    public String getViewFilter() {
        return viewFilter;
    }

    /** Optional hook invoked right after Mark Delivered / Mark Failed persists to MySQL. */
    public void setOnDeliveriesChanged(Runnable onDeliveriesChanged) {
        this.onDeliveriesChanged = onDeliveriesChanged;
    }

    @Override
    public String title() {
        return "My Deliveries";
    }

    @Override
    public String description() {
        return "Active deliveries assigned to you. Switch the filter to view Completed History.";
    }

    @Override
    public String emptyTitle() {
        return "No active deliveries right now";
    }

    @Override
    public String emptyHint() {
        return "New deliveries assigned to you will appear here. Use Completed History to review past drops.";
    }

    @Override
    public List<String> filterOptions() {
        return List.of(FILTER_ACTIVE, FILTER_HISTORY, FILTER_ALL);
    }

    @Override
    public boolean matchesFilter(Delivery d, String option) {
        if (FILTER_HISTORY.equals(option)) {
            return isCompletedOrFailed(d);
        }
        if (FILTER_ALL.equals(option)) {
            return true;
        }
        return !isCompletedOrFailed(d);
    }

    private static boolean isCompletedOrFailed(Delivery d) {
        return d.getStatus() == DeliveryStatus.DELIVERED || d.getStatus() == DeliveryStatus.FAILED;
    }

    @Override
    public List<Column<Delivery>> columns() {
        return List.of(
                Column.text("Delivery No.", 100, Delivery::getCode),
                Column.text("Order", 95, d -> d.getOrder().getCode()),
                Column.text("Client", 160, d -> d.getOrder().getCustomer().getFullName()),
                Column.text("Contact", 120, d -> d.getOrder().getCustomer().getContactNumber()),
                Column.text("Barangay", 120, Delivery::getBarangay),
                Column.text("Address", 190, Delivery::getAddress),
                Column.of("Order", Column.Kind.STATUS, 120, d -> d.getOrder().getStatus().toString()),
                Column.of("Delivery", Column.Kind.STATUS, 140, d -> d.getStatus().toString()));
    }

    @Override
    public List<Delivery> loadAll() {
        List<Delivery> assigned = services.deliveries.assignedTo(rider);
        if (FILTER_ALL.equals(viewFilter)) {
            return assigned;
        }
        List<Delivery> filtered = new ArrayList<>();
        boolean wantHistory = FILTER_HISTORY.equals(viewFilter);
        for (Delivery d : assigned) {
            boolean done = isCompletedOrFailed(d);
            if (wantHistory == done) {
                filtered.add(d);
            }
        }
        return filtered;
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
    public Delivery create(Window owner) {
        return null;
    }

    @Override
    public Delivery edit(Window owner, Delivery d) {
        return null;
    }

    @Override
    public List<ExtraAction<Delivery>> extraActions() {
        return List.of(
                new ExtraAction<>("Out for Delivery", AppButton.Variant.PRIMARY,
                        d -> d.getStatus() == DeliveryStatus.PENDING && d.getOrder().getStatus() == OrderStatus.PREPARING,
                        (owner, d) -> {
                            services.deliveries.riderUpdate(rider, d.getId(), DeliveryStatus.OUT_FOR_DELIVERY);
                            return d.getCode() + " is out for delivery to " + d.getBarangay() + ".";
                        }),
                new ExtraAction<>("Mark Delivered", AppButton.Variant.SECONDARY,
                        d -> d.getStatus() == DeliveryStatus.OUT_FOR_DELIVERY,
                        (owner, d) -> {
                            services.deliveries.riderUpdate(rider, d.getId(), DeliveryStatus.DELIVERED);
                            if (onDeliveriesChanged != null) {
                                onDeliveriesChanged.run();
                            }
                            return d.getCode() + " was delivered.";
                        }),
                new ExtraAction<>("Mark Failed", AppButton.Variant.DANGER,
                        d -> d.getStatus() == DeliveryStatus.OUT_FOR_DELIVERY,
                        (owner, d) -> {
                            if (!Dialogs.confirm(owner, "Mark Failed", "Mark " + d.getCode()
                                    + " as Failed / Returned? Grovia will follow up with the client.", "Mark Failed")) {
                                return null;
                            }
                            services.deliveries.riderUpdate(rider, d.getId(), DeliveryStatus.FAILED);
                            if (onDeliveriesChanged != null) {
                                onDeliveriesChanged.run();
                            }
                            return d.getCode() + " was marked Failed / Returned.";
                        }));
    }
}
