package com.javarice.gwds.service;

import com.javarice.gwds.data.DataStore;
import com.javarice.gwds.model.Administrator;
import com.javarice.gwds.model.Supplier;
import java.util.List;
import java.util.Optional;

/**
 * C.R.U.D. for wholesaler / supplier profiles.
 */
public class SupplierService implements CrudService<Supplier, Supplier> {

    private final DataStore store;
    private final RoleGuard guard = new RoleGuard();

    public SupplierService(DataStore store) {
        this.store = store;
    }

    void configureGuard(java.util.function.Supplier<com.javarice.gwds.model.User> user, java.util.function.BooleanSupplier strict) {
        guard.configure(user, strict);
    }

    @Override
    public Supplier create(Supplier draft) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireAdmin("Only administrators can register supplier profiles directly.");
            validate(draft, -1);
            return store.suppliers().insert(draft);
        });
    }

    Supplier createForSignup(Supplier draft) throws ValidationException {
        return Tx.run(store, () -> {
            validate(draft, -1);
            return store.suppliers().insert(draft);
        });
    }

    @Override
    public List<Supplier> findAll() {
        return store.suppliers().findAll();
    }

    @Override
    public Optional<Supplier> findById(int id) {
        return store.suppliers().findById(id);
    }

    @Override
    public Supplier update(int id, Supplier draft) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireAdmin("Only administrators can edit supplier profiles.");
            Supplier s = require(id);
            validate(draft, id);
            s.setCompanyName(draft.getCompanyName());
            s.setBusinessPermitTin(draft.getBusinessPermitTin());
            s.setFullName(draft.getFullName());
            s.setEmail(draft.getEmail());
            s.setGmailAddress(draft.getGmailAddress());
            s.setContactNumber(draft.getContactNumber());
            s.setAddress(draft.getAddress());
            s.setWarehouseAddress(draft.getWarehouseAddress());
            s.setCategory(draft.getCategory());
            s.setProductsOffered(draft.getProductsOffered());
            s.setServiceArea(draft.getServiceArea());
            s.setAlternateNumber(draft.getAlternateNumber());
            s.setLogo(draft.getLogo());
            s.setVerified(draft.isVerified());
            return s;
        });
    }

    @Override
    public void delete(int id) throws ValidationException {
        Tx.run(store, () -> {
            guard.requireAdmin("Only administrators can remove supplier profiles.");
            Supplier s = require(id);
            int products = productCount(s);
            Validators.require(products == 0, s.getCompanyName() + " still supplies " + products
                    + " product(s). Delete or reassign those products first.");
            long restocks = store.restocks().findAll().stream().filter(r -> r.getSupplier() == s).count();
            Validators.require(restocks == 0, s.getCompanyName() + " has " + restocks
                    + " restock transaction(s) on record and cannot be deleted.");
            store.suppliers().delete(id);
            return null;
        });
    }

    public Supplier verify(int id, Administrator admin) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireAdmin("Only administrators can verify suppliers.");
            guard.requireSelf(admin, "Sign in as that administrator to verify suppliers.");
            Supplier s = require(id);
            Validators.require(!s.isVerified(), s.getCompanyName() + " is already verified.");
            Validators.require(admin != null, "An administrator account is required to verify suppliers.");
            admin.verifySupplier(s);
            return s;
        });
    }

    public int productCount(Supplier s) {
        return (int) store.products().findAll().stream().filter(p -> p.getSupplier() == s).count();
    }

    private Supplier require(int id) throws ValidationException {
        return findById(id).orElseThrow(() -> new ValidationException("Supplier #" + id + " no longer exists."));
    }

    private void validate(Supplier s, int selfId) throws ValidationException {
        Validators.require(s != null, "No supplier data was provided.");
        s.setCompanyName(Validators.requireText(s.getCompanyName(), "Company name", 80));
        s.setBusinessPermitTin(Validators.optionalText(s.getBusinessPermitTin(), "Business Permit / TIN", 60));
        for (Supplier other : findAll()) {
            Validators.require(other.getId() == selfId || !other.getCompanyName().equalsIgnoreCase(s.getCompanyName()),
                    "A supplier named \"" + s.getCompanyName() + "\" already exists.");
        }
        Validators.require(java.util.Arrays.asList(Supplier.CATEGORIES).contains(s.getCategory()), "Please select the supplier category.");
        s.setProductsOffered(Validators.requireText(s.getProductsOffered(), "Products offered", 250));
        s.setServiceArea(Validators.requireText(s.getServiceArea(), "Service area", 200));
        s.setContactNumber(Validators.requirePhone(s.getContactNumber(), "Contact number"));
        String alt = Validators.optionalText(s.getAlternateNumber(), "Alternate number", 20);
        s.setAlternateNumber(alt.isEmpty() ? "" : Validators.requirePhone(alt, "Alternate number"));
        s.setFullName(Validators.optionalText(s.getFullName(), "Contact person", 80));
        // e-mail and address are optional: the Cebu supplier list only gives phone numbers
        String email = Validators.optionalText(s.getEmail(), "E-mail address", 80);
        s.setEmail(email.isEmpty() ? "" : Validators.requireEmail(email));
        s.setGmailAddress(Validators.optionalGmail(s.getGmailAddress()));
        Validators.require(!store.isEmailTaken(s.getEmail(), selfId),
                "The e-mail address " + s.getEmail() + " is already registered to another account.");
        s.setAddress(Validators.optionalText(s.getAddress(), "Business address", 150));
        s.setWarehouseAddress(Validators.optionalText(s.getWarehouseAddress(), "Warehouse address", 150));
        s.setLogo(s.getLogo() == null ? "" : s.getLogo());
    }
}
