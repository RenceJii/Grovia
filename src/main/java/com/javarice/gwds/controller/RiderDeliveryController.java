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
import java.util.List;

/**
 * Rider: My Deliveries. Only deliveries assigned to this rider; the rider moves each one along
 * (Out for Delivery once the supplier has prepared the order, then Delivered or Failed).
 */
public class RiderDeliveryController extends DeliveryController {

    private final Rider rider;

    public RiderDeliveryController(Services services, Rider rider) {
        super(services);
        this.rider = rider;
    }

    @Override
    public String title() {
        return "My Deliveries";
    }

    @Override
    public String description() {
        return "Deliveries assigned to you. Take an order out once it is Preparing, then mark it Delivered.";
    }

    @Override
    public String emptyTitle() {
        return "No deliveries assigned";
    }

    @Override
    public String emptyHint() {
        return "Grovia assigns deliveries to you; they appear here.";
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
        return services.deliveries.assignedTo(rider);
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
                            return d.getCode() + " was marked Failed / Returned.";
                        }));
    }
}
