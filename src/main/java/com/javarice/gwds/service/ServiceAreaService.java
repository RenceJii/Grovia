package com.javarice.gwds.service;

import com.javarice.gwds.data.DataStore;
import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.Delivery;
import com.javarice.gwds.model.ServiceArea;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * C.R.U.D. for the Cebu City barangays that deliveries may be sent to.
 */
public class ServiceAreaService implements CrudService<ServiceArea, ServiceArea> {

    private final DataStore store;
    private final RoleGuard guard = new RoleGuard();

    public ServiceAreaService(DataStore store) {
        this.store = store;
    }

    void configureGuard(java.util.function.Supplier<com.javarice.gwds.model.User> user, java.util.function.BooleanSupplier strict) {
        guard.configure(user, strict);
    }

    @Override
    public ServiceArea create(ServiceArea draft) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireAdmin("Only administrators can manage service areas.");
            validate(draft, -1);
            return store.serviceAreas().insert(draft);
        });
    }

    @Override
    public List<ServiceArea> findAll() {
        return store.serviceAreas().findAll();
    }

    @Override
    public Optional<ServiceArea> findById(int id) {
        return store.serviceAreas().findById(id);
    }

    @Override
    public ServiceArea update(int id, ServiceArea draft) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireAdmin("Only administrators can manage service areas.");
            ServiceArea area = findById(id).orElseThrow(() -> new ValidationException("Service area #" + id + " no longer exists."));
            validate(draft, id);
            area.setBarangay(draft.getBarangay());
            area.setDistrict(draft.getDistrict());
            area.setDistanceKm(draft.getDistanceKm());
            area.setActive(draft.isActive());
            return area;
        });
    }

    @Override
    public void delete(int id) throws ValidationException {
        Tx.run(store, () -> {
            guard.requireAdmin("Only administrators can manage service areas.");
            ServiceArea area = findById(id).orElseThrow(() -> new ValidationException("Service area #" + id + " no longer exists."));
            long deliveries = store.deliveries().findAll().stream().filter(d -> d.getServiceArea() == area).count();
            Validators.require(deliveries == 0, "Barangay " + area.getBarangay() + " is used by " + deliveries
                    + " delivery record(s). Mark it inactive instead of deleting it.");
            long customers = store.customers().findAll().stream().filter(c -> c.getBarangay() == area).count();
            Validators.require(customers == 0, "Barangay " + area.getBarangay() + " is the address of " + customers
                    + " customer(s). Mark it inactive instead of deleting it.");
            store.serviceAreas().delete(id);
            return null;
        });
    }

    public long usageCount(ServiceArea area) {
        long count = 0;
        for (Delivery d : store.deliveries().findAll()) {
            if (d.getServiceArea() == area) {
                count++;
            }
        }
        for (Customer c : store.customers().findAll()) {
            if (c.getBarangay() == area) {
                count++;
            }
        }
        return count;
    }

    private void validate(ServiceArea a, int selfId) throws ValidationException {
        Validators.require(a != null, "No service area data was provided.");
        a.setBarangay(Validators.requireText(a.getBarangay(), "Barangay name", 60));
        Validators.require(Arrays.asList(ServiceArea.DISTRICTS).contains(a.getDistrict()), "Please select the district.");
        a.setDistanceKm(Validators.cents(a.getDistanceKm()));
        Validators.requireRange(a.getDistanceKm(), 0.1, 100, "Distance from hub (km)");
        for (ServiceArea other : findAll()) {
            Validators.require(other.getId() == selfId || !other.getBarangay().equalsIgnoreCase(a.getBarangay()),
                    "Barangay \"" + a.getBarangay() + "\" is already in the service area list.");
        }
    }
}
