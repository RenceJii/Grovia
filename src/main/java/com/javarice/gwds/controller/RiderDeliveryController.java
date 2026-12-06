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
    private final java.util.function.BiConsumer<com.javarice.gwds.model.User, String> onMessageUser;
    private String viewFilter = FILTER_ACTIVE;
    private Runnable onDeliveriesChanged;

    public RiderDeliveryController(Services services, Rider rider) {
        this(services, rider, null);
    }

    public RiderDeliveryController(Services services, Rider rider,
                                   java.util.function.BiConsumer<com.javarice.gwds.model.User, String> onMessageUser) {
        super(services);
        this.rider = rider;
        this.onMessageUser = onMessageUser;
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
                Column.text("Delivery No.", 95, Delivery::getCode),
                Column.text("Order No.", 90, d -> d.getOrder().getCode()),
                Column.withIcon("Products", 200, d -> OrderController.itemsSummary(d.getOrder().getItems()),
                        d -> com.javarice.gwds.ui.components.ProductImages.orderThumb(d.getOrder().getItems(), 30)),
                Column.text("Client", 145, d -> d.getOrder().getCustomer().getFullName()),
                Column.text("Contact", 115, d -> d.getOrder().getCustomer().getContactNumber()),
                Column.text("Barangay", 120, Delivery::getBarangay),
                Column.text("Address", 190, Delivery::getAddress),
                Column.of("Order Status", Column.Kind.STATUS, 120, d -> d.getOrder().getStatus().toString()),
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

    private void notifyDeliveriesChanged() {
        if (onDeliveriesChanged != null) {
            if (javax.swing.SwingUtilities.isEventDispatchThread()) {
                onDeliveriesChanged.run();
            } else {
                javax.swing.SwingUtilities.invokeLater(onDeliveriesChanged);
            }
        }
    }

    @Override
    public List<ExtraAction<Delivery>> extraActions() {
        List<ExtraAction<Delivery>> actions = new ArrayList<>();
        actions.add(ExtraAction.async("Out for Delivery", AppButton.Variant.PRIMARY,
                d -> d.getStatus() == DeliveryStatus.PENDING && d.getOrder().getStatus() == OrderStatus.PREPARING,
                (owner, d) -> {
                    services.deliveries.riderUpdate(rider, d.getId(), DeliveryStatus.OUT_FOR_DELIVERY);
                    return d.getCode() + " is out for delivery to " + d.getBarangay() + ".";
                }));
        actions.add(ExtraAction.async("Mark Delivered", AppButton.Variant.SECONDARY,
                d -> d.getStatus() == DeliveryStatus.OUT_FOR_DELIVERY,
                (owner, d) -> {
                    services.deliveries.riderUpdate(rider, d.getId(), DeliveryStatus.DELIVERED, "Delivered by " + rider.getFullName());
                    notifyDeliveriesChanged();
                    return d.getCode() + " was delivered and the order is now Completed.";
                }));
        actions.add(new ExtraAction<>("Mark Failed", AppButton.Variant.DANGER,
                d -> d.getStatus() == DeliveryStatus.OUT_FOR_DELIVERY,
                (owner, d) -> {
                    com.javarice.gwds.ui.components.FormPanel form = new com.javarice.gwds.ui.components.FormPanel(1);
                    javax.swing.JComboBox<String> reasonBox = form.addField("Failure Reason",
                            com.javarice.gwds.ui.components.Fields.combo(List.of(
                                    "Client unavailable / store closed",
                                    "Wrong or unreachable address",
                                    "Client refused delivery",
                                    "Vehicle / weather disruption",
                                    "Other")), true);
                    javax.swing.JTextField note = form.addField("Additional Note (Optional)",
                            com.javarice.gwds.ui.components.Fields.text(""), false);
                    com.javarice.gwds.ui.components.FormDialog dlg = new com.javarice.gwds.ui.components.FormDialog(
                            owner, "Report Failed Delivery " + d.getCode(),
                            "Record why this drop could not be completed. Supplier & Admin will be alerted.",
                            form, "Mark Failed");
                    dlg.setAsync(savesToDatabase());
                    dlg.setSaveAction(() -> {
                        String reason = String.valueOf(reasonBox.getSelectedItem());
                        String extra = note.getText().trim();
                        String full = extra.isEmpty() ? reason : reason + " — " + extra;
                        services.deliveries.riderUpdate(rider, d.getId(), DeliveryStatus.FAILED, full);
                    });
                    if (!dlg.open()) {
                        return null;
                    }
                    notifyDeliveriesChanged();
                    return d.getCode() + " was marked Failed / Returned.";
                }));
        if (onMessageUser != null) {
            actions.add(new ExtraAction<>("Message Client", AppButton.Variant.SECONDARY,
                    d -> d.getOrder() != null && d.getOrder().getCustomer() != null
                            && !"Walk-in Customer".equalsIgnoreCase(d.getOrder().getCustomer().getFullName()),
                    (owner, d) -> {
                        onMessageUser.accept(d.getOrder().getCustomer(), "Regarding delivery " + d.getCode()
                                + " (" + d.getOrder().getCode() + "): ");
                        return null;
                    }));
        }
        return actions;
    }
}
