package com.javarice.gwds.controller;

import com.javarice.gwds.model.Delivery;
import com.javarice.gwds.model.DeliveryStatus;
import com.javarice.gwds.service.DeliveryDraft;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.forms.DeliveryForm;
import com.javarice.gwds.ui.table.Column;
import com.javarice.gwds.util.Format;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JOptionPane;

/**
 * Deliveries module: Cebu City delivery fees and tracking (Use case 3).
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
        return "Track Cebu City deliveries. Fees are distance-based; destinations beyond the limit are rejected.";
    }

    @Override
    public String entityName() {
        return "Delivery";
    }

    @Override
    public String addLabel() {
        return "Schedule Delivery";
    }

    @Override
    public String emptyHint() {
        return "Deliveries are created with delivery orders, or here for pickup orders that need delivery.";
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

    @Override
    public Delivery create(Window owner) {
        if (services.deliveries.ordersWithoutDelivery().isEmpty()) {
            JOptionPane.showMessageDialog(owner,
                    "Every open order already has a delivery record.\nDeliveries are created automatically with new delivery orders.",
                    "Schedule Delivery", JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        DeliveryForm form = new DeliveryForm(services, null);
        return showForm(owner, "Schedule Delivery", "Convert a store-pickup order into a Cebu City delivery.", form,
                "Schedule Delivery", () -> services.deliveries.create(form.toDraft()));
    }

    @Override
    public Delivery edit(Window owner, Delivery d) {
        DeliveryForm form = new DeliveryForm(services, d);
        return showForm(owner, "Edit Delivery " + d.getCode(), "Update the destination, dispatch details or tracking status.",
                form, "Save Changes", () -> services.deliveries.update(d.getId(), form.toDraft()));
    }

    @Override
    protected String deleteWarning(Delivery d) {
        return d.getOrder().getCode() + " will become a store-pickup order and its delivery fee of "
                + Format.peso(d.getDeliveryFee()) + " will be removed from the total.";
    }

    @Override
    protected void deleteRecord(Delivery d) throws ValidationException {
        services.deliveries.delete(d.getId());
    }

    @Override
    public List<ExtraAction<Delivery>> extraActions() {
        return List.of(
                new ExtraAction<>("Out for Delivery", AppButton.Variant.PRIMARY,
                        d -> d.getStatus() == DeliveryStatus.PENDING || d.getStatus() == DeliveryStatus.FAILED,
                        (owner, d) -> {
                            if (!d.hasDispatch()) {
                                String rider = JOptionPane.showInputDialog(owner, "Dispatch details (rider and vehicle):",
                                        "Out for Delivery", JOptionPane.QUESTION_MESSAGE);
                                if (rider == null) {
                                    return null;
                                }
                                DeliveryDraft draft = DeliveryDraft.from(d);
                                draft.setDispatchDetails(rider);
                                draft.setStatus(DeliveryStatus.OUT_FOR_DELIVERY);
                                services.deliveries.update(d.getId(), draft);
                            } else {
                                services.deliveries.updateStatus(d.getId(), DeliveryStatus.OUT_FOR_DELIVERY);
                            }
                            return d.getCode() + " is out for delivery. The customer can now track it.";
                        }),
                new ExtraAction<>("Mark Delivered", AppButton.Variant.SECONDARY,
                        d -> d.getStatus() == DeliveryStatus.OUT_FOR_DELIVERY,
                        (owner, d) -> {
                            services.deliveries.updateStatus(d.getId(), DeliveryStatus.DELIVERED);
                            return d.getCode() + " was delivered to " + d.getBarangay() + ". Delivery record saved.";
                        }));
    }
}
