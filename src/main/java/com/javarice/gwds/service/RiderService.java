package com.javarice.gwds.service;

import com.javarice.gwds.data.DataStore;
import com.javarice.gwds.model.Delivery;
import com.javarice.gwds.model.DeliveryStatus;
import com.javarice.gwds.model.Rider;
import java.util.List;
import java.util.Optional;

/**
 * C.R.U.D. for delivery riders (administrator only). A rider who still has deliveries that are
 * not finished cannot be deleted; deactivate them instead.
 */
public class RiderService implements CrudService<Rider, Rider> {

    private final DataStore store;

    public RiderService(DataStore store) {
        this.store = store;
    }

    @Override
    public Rider create(Rider draft) throws ValidationException {
        return Tx.run(store, () -> {
            validate(draft, -1);
            return store.riders().insert(draft);
        });
    }

    @Override
    public List<Rider> findAll() {
        return store.riders().findAll();
    }

    /** Riders that can be assigned new deliveries. */
    public List<Rider> active() {
        List<Rider> list = findAll();
        list.removeIf(r -> !r.isActive());
        return list;
    }

    @Override
    public Optional<Rider> findById(int id) {
        return store.riders().findById(id);
    }

    @Override
    public Rider update(int id, Rider draft) throws ValidationException {
        return Tx.run(store, () -> {
            Rider r = require(id);
            validate(draft, id);
            if (r.isActive() && !draft.isActive()) {
                Validators.require(openDeliveries(r) == 0, r.getFullName() + " still has " + openDeliveries(r)
                        + " unfinished deliveries. Reassign them before deactivating.");
            }
            r.setFullName(draft.getFullName());
            r.setEmail(draft.getEmail());
            r.setContactNumber(draft.getContactNumber());
            r.setVehicle(draft.getVehicle());
            r.setActive(draft.isActive());
            return r;
        });
    }

    @Override
    public void delete(int id) throws ValidationException {
        Tx.run(store, () -> {
            Rider r = require(id);
            long assigned = store.deliveries().findAll().stream().filter(d -> d.getRider() == r).count();
            Validators.require(assigned == 0, "Cannot delete " + r.getFullName() + ": " + assigned
                    + " delivery record(s) name this rider. Deactivate the rider instead.");
            store.riders().delete(id);
            return null;
        });
    }

    /** Deliveries of this rider that are not yet Delivered or Failed. */
    public long openDeliveries(Rider r) {
        return store.deliveries().findAll().stream()
                .filter(d -> d.getRider() == r)
                .map(Delivery::getStatus)
                .filter(s -> s == DeliveryStatus.PENDING || s == DeliveryStatus.OUT_FOR_DELIVERY)
                .count();
    }

    private Rider require(int id) throws ValidationException {
        return findById(id).orElseThrow(() -> new ValidationException("Rider #" + id + " no longer exists."));
    }

    private void validate(Rider r, int selfId) throws ValidationException {
        Validators.require(r != null, "No rider data was provided.");
        r.setFullName(Validators.requireText(r.getFullName(), "Full name", 80));
        r.setEmail(Validators.requireEmail(r.getEmail()));
        Validators.require(!store.isEmailTaken(r.getEmail(), selfId),
                "The e-mail address " + r.getEmail() + " is already registered to another account.");
        r.setContactNumber(Validators.requirePhone(r.getContactNumber(), "Contact number"));
        r.setVehicle(Validators.requireText(r.getVehicle(), "Vehicle", 60));
    }
}
