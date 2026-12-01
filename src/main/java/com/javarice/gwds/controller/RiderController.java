package com.javarice.gwds.controller;

import com.javarice.gwds.model.Rider;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.forms.RiderForm;
import com.javarice.gwds.ui.table.Column;
import java.awt.Window;
import java.util.List;

/**
 * Riders module (administrator): the delivery riders deliveries are assigned to.
 */
public class RiderController extends ModuleController<Rider> {

    public RiderController(Services services) {
        super(services);
    }

    @Override
    public String title() {
        return "Riders";
    }

    @Override
    public String description() {
        return "Delivery riders and their vehicles. Assign them to deliveries; they sign in to update delivery status.";
    }

    @Override
    public String entityName() {
        return "Rider";
    }

    @Override
    public List<Column<Rider>> columns() {
        return List.of(
                Column.of("ID", Column.Kind.INTEGER, 60, Rider::getId),
                Column.text("Full Name", 190, Rider::getFullName),
                Column.text("Contact", 130, Rider::getContactNumber),
                Column.text("Vehicle", 190, Rider::getVehicle),
                Column.of("Open Deliveries", Column.Kind.INTEGER, 120, r -> (int) services.riders.openDeliveries(r)),
                Column.of("Status", Column.Kind.STATUS, 110, r -> r.isActive() ? "Active" : "Inactive"));
    }

    @Override
    public List<Rider> loadAll() {
        return services.riders.findAll();
    }

    @Override
    public int idOf(Rider r) {
        return r.getId();
    }

    @Override
    public String label(Rider r) {
        return r.getFullName();
    }

    @Override
    public String searchText(Rider r) {
        return lower(String.valueOf(r.getId()), r.getFullName(), r.getEmail(), r.getContactNumber(), r.getVehicle());
    }

    @Override
    public List<String> filterOptions() {
        return List.of("All riders", "Active", "Inactive");
    }

    @Override
    public boolean matchesFilter(Rider r, String option) {
        return option.equals(r.isActive() ? "Active" : "Inactive");
    }

    @Override
    public RecordDetails details(Rider r) {
        return new RecordDetails(r.getFullName(), "Rider #" + r.getId(), r.isActive() ? "Active" : "Inactive")
                .field("E-mail", r.getEmail())
                .field("Contact number", r.getContactNumber())
                .field("Vehicle", r.getVehicle())
                .field("Open deliveries", String.valueOf(services.riders.openDeliveries(r)))
                .field("Can sign in", r.getUsername().isEmpty() ? "No" : "Yes, as " + r.getUsername());
    }

    @Override
    public Rider create(Window owner) {
        RiderForm form = new RiderForm(null);
        return showForm(owner, "Add Rider", "Register a delivery rider.", form, "Add Rider",
                () -> services.riders.create(form.toDraft()));
    }

    @Override
    public Rider edit(Window owner, Rider r) {
        RiderForm form = new RiderForm(r);
        return showForm(owner, "Edit Rider", "Update " + r.getFullName() + ".", form, "Save Changes",
                () -> services.riders.update(r.getId(), form.toDraft()));
    }

    @Override
    protected void deleteRecord(Rider r) throws ValidationException {
        services.riders.delete(r.getId());
    }
}
