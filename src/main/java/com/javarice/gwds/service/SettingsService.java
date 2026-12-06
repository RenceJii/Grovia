package com.javarice.gwds.service;

import com.javarice.gwds.data.DataStore;
import com.javarice.gwds.model.DeliverySettings;

/**
 * Reads and updates the delivery fee configuration. Changes apply to deliveries
 * created or re-routed afterwards; existing fees are kept as recorded.
 */
public class SettingsService {

    private final DataStore store;
    private final RoleGuard guard = new RoleGuard();

    public SettingsService(DataStore store) {
        this.store = store;
    }

    void configureGuard(java.util.function.Supplier<com.javarice.gwds.model.User> user, java.util.function.BooleanSupplier strict) {
        guard.configure(user, strict);
    }

    public DeliverySettings get() {
        return store.deliverySettings().copy();
    }

    public DeliverySettings update(DeliverySettings draft) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireAdmin("Only administrators can update delivery fee settings.");
            Validators.require(draft != null, "No settings were provided.");
            draft.setBaseFee(Validators.cents(draft.getBaseFee()));
            draft.setRatePerKm(Validators.cents(draft.getRatePerKm()));
            draft.setMaxDistanceKm(Validators.cents(draft.getMaxDistanceKm()));
            draft.setMemberDeliveryDiscountPercent(Validators.cents(draft.getMemberDeliveryDiscountPercent()));
            Validators.requireRange(draft.getBaseFee(), 0, 1000, "Base delivery fee");
            Validators.requireRange(draft.getRatePerKm(), 0, 500, "Rate per km");
            Validators.requireRange(draft.getMaxDistanceKm(), 1, 100, "Maximum delivery distance");
            Validators.requireRange(draft.getMemberDeliveryDiscountPercent(), 0, 100, "Member delivery discount");
            DeliverySettings s = store.deliverySettings();
            s.setBaseFee(draft.getBaseFee());
            s.setRatePerKm(draft.getRatePerKm());
            s.setMaxDistanceKm(draft.getMaxDistanceKm());
            s.setMemberDeliveryDiscountPercent(draft.getMemberDeliveryDiscountPercent());
            return s.copy();
        });
    }
}
