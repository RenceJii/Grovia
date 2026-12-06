package com.javarice.gwds.service;

import com.javarice.gwds.data.DataStore;
import com.javarice.gwds.model.Administrator;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * C.R.U.D. for administrator accounts.
 */
public class AdministratorService implements CrudService<Administrator, Administrator> {

    private final DataStore store;
    private final RoleGuard guard = new RoleGuard();
    private Administrator acting;

    public AdministratorService(DataStore store) {
        this.store = store;
    }

    void configureGuard(java.util.function.Supplier<com.javarice.gwds.model.User> user, java.util.function.BooleanSupplier strict) {
        guard.configure(user, strict);
    }

    @Override
    public Administrator create(Administrator draft) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireAdmin("Only administrators can create administrator accounts.");
            validate(draft, -1);
            return store.administrators().insert(draft);
        });
    }

    @Override
    public List<Administrator> findAll() {
        return store.administrators().findAll();
    }

    @Override
    public Optional<Administrator> findById(int id) {
        return store.administrators().findById(id);
    }

    /** Called by AuthService on sign-in and sign-out; null when no administrator is signed in. */
    void actAs(Administrator admin) {
        this.acting = admin;
    }

    /**
     * The administrator the console acts as: the one who signed in, or the first Super Admin when
     * nobody has (sample data and the automated tests).
     */
    public Administrator currentAdministrator() {
        if (acting != null && store.administrators().exists(acting.getId())) {
            return acting;
        }
        for (Administrator a : findAll()) {
            if (Administrator.SUPER_ADMIN.equals(a.getAdminLevel())) {
                return a;
            }
        }
        List<Administrator> all = findAll();
        return all.isEmpty() ? null : all.get(0);
    }

    @Override
    public Administrator update(int id, Administrator draft) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireAdmin("Only administrators can update administrator accounts.");
            Administrator a = require(id);
            validate(draft, id);
            if (Administrator.SUPER_ADMIN.equals(a.getAdminLevel()) && !Administrator.SUPER_ADMIN.equals(draft.getAdminLevel())) {
                Validators.require(superAdminCount() > 1, "At least one Super Admin must remain. Promote another administrator first.");
            }
            a.setFullName(draft.getFullName());
            a.setEmail(draft.getEmail());
            a.setGmailAddress(draft.getGmailAddress());
            a.setAdminLevel(draft.getAdminLevel());
            return a;
        });
    }

    @Override
    public void delete(int id) throws ValidationException {
        Tx.run(store, () -> {
            guard.requireAdmin("Only administrators can delete administrator accounts.");
            Administrator a = require(id);
            Validators.require(store.administrators().count() > 1, "The last administrator account cannot be deleted.");
            if (Administrator.SUPER_ADMIN.equals(a.getAdminLevel())) {
                Validators.require(superAdminCount() > 1, "At least one Super Admin must remain. Promote another administrator first.");
            }
            store.administrators().delete(id);
            return null;
        });
    }

    private long superAdminCount() {
        return findAll().stream().filter(x -> Administrator.SUPER_ADMIN.equals(x.getAdminLevel())).count();
    }

    private Administrator require(int id) throws ValidationException {
        return findById(id).orElseThrow(() -> new ValidationException("Administrator #" + id + " no longer exists."));
    }

    private void validate(Administrator a, int selfId) throws ValidationException {
        Validators.require(a != null, "No administrator data was provided.");
        a.setFullName(Validators.requireText(a.getFullName(), "Full name", 80));
        a.setEmail(Validators.requireEmail(a.getEmail()));
        a.setGmailAddress(Validators.optionalGmail(a.getGmailAddress()));
        Validators.require(!store.isEmailTaken(a.getEmail(), selfId),
                "The e-mail address " + a.getEmail() + " is already registered to another account.");
        Validators.require(Arrays.asList(Administrator.LEVELS).contains(a.getAdminLevel()), "Please select an admin level.");
    }
}
