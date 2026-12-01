package com.javarice.gwds.controller;

import com.javarice.gwds.model.ServiceArea;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.forms.ServiceAreaForm;
import com.javarice.gwds.ui.table.Column;
import com.javarice.gwds.util.Format;
import java.awt.Window;
import java.util.List;

/**
 * Service Areas module: Cebu City barangays and their distance from the hub.
 */
public class ServiceAreaController extends ModuleController<ServiceArea> {

    public ServiceAreaController(Services services) {
        super(services);
    }

    private double maxKm() {
        return services.settings.get().getMaxDistanceKm();
    }

    private String coverage(ServiceArea a) {
        if (!a.isActive()) {
            return "Inactive";
        }
        return a.getDistanceKm() <= maxKm() ? "Active" : "Outside Limit";
    }

    @Override
    public String title() {
        return "Service Areas";
    }

    @Override
    public String description() {
        return "Cebu City barangays served by delivery. Distance from the hub drives the delivery fee.";
    }

    @Override
    public String entityName() {
        return "Service Area";
    }

    @Override
    public String addLabel() {
        return "Add Barangay";
    }

    @Override
    public List<Column<ServiceArea>> columns() {
        return List.of(
                Column.of("ID", Column.Kind.INTEGER, 50, ServiceArea::getId),
                Column.text("Barangay", 180, ServiceArea::getBarangay),
                Column.text("District", 130, ServiceArea::getDistrict),
                Column.of("Distance", Column.Kind.KM, 100, ServiceArea::getDistanceKm),
                Column.of("Member Fee", Column.Kind.CURRENCY, 110, a -> services.deliveries.quote(a, true).getFee()),
                Column.of("Standard Fee", Column.Kind.CURRENCY, 110, a -> services.deliveries.quote(a, false).getFee()),
                Column.of("Coverage", Column.Kind.STATUS, 130, this::coverage));
    }

    @Override
    public List<ServiceArea> loadAll() {
        return services.areas.findAll();
    }

    @Override
    public int idOf(ServiceArea a) {
        return a.getId();
    }

    @Override
    public String label(ServiceArea a) {
        return a.getBarangay();
    }

    @Override
    public String searchText(ServiceArea a) {
        return lower(a.getBarangay(), a.getDistrict());
    }

    @Override
    public List<String> filterOptions() {
        return List.of("All coverage", "Active", "Outside Limit", "Inactive", ServiceArea.DISTRICTS[0], ServiceArea.DISTRICTS[1]);
    }

    @Override
    public boolean matchesFilter(ServiceArea a, String option) {
        if (option.endsWith("District")) {
            return option.equals(a.getDistrict());
        }
        return option.equals(coverage(a));
    }

    @Override
    public RecordDetails details(ServiceArea a) {
        return new RecordDetails(a.getBarangay(), a.getDistrict() + ", Cebu City", coverage(a))
                .field("Distance from hub", Format.km(a.getDistanceKm()))
                .field("Delivery limit", Format.km(maxKm()))
                .field("Standard delivery fee", Format.peso(services.deliveries.quote(a, false).getFee()))
                .field("Member delivery fee", Format.peso(services.deliveries.quote(a, true).getFee()))
                .field("Accepting deliveries", a.isActive() && a.getDistanceKm() <= maxKm() ? "Yes" : "No")
                .field("Used by customers / deliveries", String.valueOf(services.areas.usageCount(a)));
    }

    @Override
    public ServiceArea create(Window owner) {
        ServiceAreaForm form = new ServiceAreaForm(null, maxKm());
        return showForm(owner, "Add Barangay", "Add a Cebu City barangay to the delivery service area.", form, "Add Barangay",
                () -> services.areas.create(form.toDraft()));
    }

    @Override
    public ServiceArea edit(Window owner, ServiceArea a) {
        ServiceAreaForm form = new ServiceAreaForm(a, maxKm());
        return showForm(owner, "Edit Barangay", "Update " + a.getBarangay() + ". Existing delivery fees are not changed.",
                form, "Save Changes", () -> services.areas.update(a.getId(), form.toDraft()));
    }

    @Override
    protected void deleteRecord(ServiceArea a) throws ValidationException {
        services.areas.delete(a.getId());
    }
}
