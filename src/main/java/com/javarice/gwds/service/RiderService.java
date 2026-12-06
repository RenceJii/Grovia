package com.javarice.gwds.service;

import com.javarice.gwds.data.DataStore;
import com.javarice.gwds.model.Delivery;
import com.javarice.gwds.model.DeliveryStatus;
import com.javarice.gwds.model.Rider;
import com.javarice.gwds.model.RiderStatus;
import java.util.List;
import java.util.Optional;

/**
 * C.R.U.D. for delivery riders (administrator only). A rider who still has deliveries that are
 * not finished cannot be deleted; deactivate them instead.
 */
public class RiderService implements CrudService<Rider, Rider> {

    private final DataStore store;
    private final RoleGuard guard = new RoleGuard();

    public RiderService(DataStore store) {
        this.store = store;
    }

    void configureGuard(java.util.function.Supplier<com.javarice.gwds.model.User> user, java.util.function.BooleanSupplier strict) {
        guard.configure(user, strict);
    }

    @Override
    public Rider create(Rider draft) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireAdmin("Only administrators can create rider profiles directly.");
            validate(draft, -1);
            return store.riders().insert(draft);
        });
    }

    Rider createForSignup(Rider draft) throws ValidationException {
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
            guard.requireAdmin("Only administrators can edit rider profiles.");
            Rider r = require(id);
            validate(draft, id);
            if (r.isActive() && !draft.isActive()) {
                Validators.require(openDeliveries(r) == 0, r.getFullName() + " still has " + openDeliveries(r)
                        + " unfinished deliveries. Reassign them before changing status to " + draft.getStatus() + ".");
            }
            r.setFullName(draft.getFullName());
            r.setEmail(draft.getEmail());
            r.setGmailAddress(draft.getGmailAddress());
            r.setContactNumber(draft.getContactNumber());
            r.setVehicleType(draft.getVehicleType());
            r.setPlateNumber(draft.getPlateNumber());
            r.setVehicle(draft.getVehicle());
            r.setStatus(draft.getStatus());
            return r;
        });
    }

    /** Rider self-service: updates availability status and records statusUpdatedAt. */
    public Rider updateStatus(Rider rider, RiderStatus newStatus) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireRider(rider, "Only riders can update availability status.", "You can only update your own availability status.");
            Validators.require(rider != null && store.riders().exists(rider.getId()), "Sign in as a rider to update status.");
            Validators.requireSelected(newStatus, "a rider status");
            Rider r = require(rider.getId());
            if (r.isActive() && !newStatus.isAvailable()) {
                Validators.require(openDeliveries(r) == 0, r.getFullName() + " still has " + openDeliveries(r)
                        + " unfinished deliveries. Complete or reassign them before setting status to " + newStatus + ".");
            }
            r.setStatus(newStatus);
            return r;
        });
    }

    @Override
    public void delete(int id) throws ValidationException {
        Tx.run(store, () -> {
            guard.requireAdmin("Only administrators can delete rider accounts.");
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
        r.setGmailAddress(Validators.optionalGmail(r.getGmailAddress()));
        Validators.require(!store.isEmailTaken(r.getEmail(), selfId),
                "The e-mail address " + r.getEmail() + " is already registered to another account.");
        r.setContactNumber(Validators.requirePhone(r.getContactNumber(), "Contact number"));
        r.setVehicleType(Validators.optionalText(r.getVehicleType(), "Vehicle type", 30));
        r.setPlateNumber(Validators.optionalText(r.getPlateNumber(), "Plate number", 30));
        r.setVehicle(Validators.requireText(r.getVehicle(), "Vehicle", 60));
        if (r.getStatus() == null) {
            r.setStatus(RiderStatus.ACTIVE);
        }
    }
}
