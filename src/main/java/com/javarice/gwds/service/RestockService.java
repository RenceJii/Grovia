package com.javarice.gwds.service;

import com.javarice.gwds.data.DataStore;
import com.javarice.gwds.model.Administrator;
import com.javarice.gwds.model.Product;
import com.javarice.gwds.model.RestockTransaction;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.model.User;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * C.R.U.D. for restock purchases. Creating, editing or deleting a restock keeps the
 * product's stock level in step with the recorded quantity. Owned by Suppliers (blocked for Admins).
 */
public class RestockService implements CrudService<RestockTransaction, RestockTransaction> {

    private final DataStore store;
    private final RoleGuard guard = new RoleGuard();

    public RestockService(DataStore store) {
        this.store = store;
    }

    void configureGuard(java.util.function.Supplier<User> user, java.util.function.BooleanSupplier strict) {
        guard.configure(user, strict);
    }

    private void requireSupplierAccess(Supplier owner) throws ValidationException {
        if (guard.current() instanceof Administrator) {
            throw new ValidationException("Administrators cannot manage product inventory or restocks. Only Suppliers manage inventory.");
        }
        guard.requireSupplier(owner,
                "Only Suppliers can manage inventory restocks.",
                "You can only manage restocks for your own products.");
    }

    public List<RestockTransaction> restocksOf(Supplier supplier) {
        List<RestockTransaction> mine = new ArrayList<>();
        for (RestockTransaction r : findAll()) {
            if (supplier != null && r.getSupplier() == supplier) {
                mine.add(r);
            }
        }
        return mine;
    }

    @Override
    public RestockTransaction create(RestockTransaction draft) throws ValidationException {
        return Tx.run(store, () -> {
            Validators.require(draft != null, "No restock data was provided.");
            Product p = Validators.requireSelected(draft.getProduct(), "the product being restocked");
            Validators.require(store.products().exists(p.getId()), "The selected product no longer exists.");
            Validators.require(p.getSupplier() != null, p.getName() + " has no supplier assigned.");
            requireSupplierAccess(p.getSupplier());
            validateValues(draft);
            draft.setSupplier(p.getSupplier());
            draft.computeRestockCost();
            store.restocks().insert(draft);
            draft.recordRestock();
            return draft;
        });
    }

    public RestockTransaction supplierCreate(Supplier supplier, RestockTransaction draft) throws ValidationException {
        return Tx.run(store, () -> {
            requireSupplierAccess(supplier);
            Validators.require(supplier != null && store.suppliers().exists(supplier.getId()),
                    "Sign in as a supplier to record a restock.");
            Validators.require(draft != null, "No restock data was provided.");
            Product p = Validators.requireSelected(draft.getProduct(), "the product being restocked");
            Validators.require(p.getSupplier() == supplier, p.getName() + " is not one of your products.");
            return create(draft);
        });
    }

    @Override
    public List<RestockTransaction> findAll() {
        return store.restocks().findAll();
    }

    @Override
    public Optional<RestockTransaction> findById(int id) {
        return store.restocks().findById(id);
    }

    @Override
    public RestockTransaction update(int id, RestockTransaction draft) throws ValidationException {
        return Tx.run(store, () -> {
            RestockTransaction r = require(id);
            requireSupplierAccess(r.getSupplier());
            Validators.require(draft != null, "No restock data was provided.");
            Validators.require(draft.getProduct() == null || draft.getProduct() == r.getProduct(),
                    "The product of a recorded restock cannot be changed. Delete it and record a new restock instead.");
            validateValues(draft);
            Product p = r.getProduct();
            int delta = draft.getQuantityAdded() - r.getQuantityAdded();
            Validators.require(p.getStockQuantity() + delta >= 0, "Cannot reduce the restock to " + draft.getQuantityAdded()
                    + ": " + (r.getQuantityAdded() - p.getStockQuantity()) + " of these units have already been sold.");
            p.setStockQuantity(p.getStockQuantity() + delta);
            r.setQuantityAdded(draft.getQuantityAdded());
            r.setUnitCost(draft.getUnitCost());
            r.setRestockDate(draft.getRestockDate());
            r.setRemarks(draft.getRemarks());
            r.computeRestockCost();
            return r;
        });
    }

    @Override
    public void delete(int id) throws ValidationException {
        Tx.run(store, () -> {
            RestockTransaction r = require(id);
            requireSupplierAccess(r.getSupplier());
            Product p = r.getProduct();
            Validators.require(p.getStockQuantity() >= r.getQuantityAdded(), "Cannot delete " + r.getCode() + ": only "
                    + p.getStockQuantity() + " " + p.getUnit() + " of " + p.getName()
                    + " remain in stock, but this restock added " + r.getQuantityAdded() + ".");
            p.setStockQuantity(p.getStockQuantity() - r.getQuantityAdded());
            store.restocks().delete(id);
            return null;
        });
    }

    private RestockTransaction require(int id) throws ValidationException {
        return findById(id).orElseThrow(() -> new ValidationException("Restock #" + id + " no longer exists."));
    }

    private void validateValues(RestockTransaction r) throws ValidationException {
        Validators.requireRange(r.getQuantityAdded(), 1, 100_000, "Quantity received");
        r.setUnitCost(Validators.cents(r.getUnitCost()));
        Validators.requireRange(r.getUnitCost(), 0.01, 1_000_000, "Unit cost");
        Validators.requireSelected(r.getRestockDate(), "the restock date");
        Validators.require(!r.getRestockDate().isAfter(LocalDate.now()), "The restock date cannot be in the future.");
        r.setRemarks(Validators.optionalText(r.getRemarks(), "Remarks", 200));
    }
}
