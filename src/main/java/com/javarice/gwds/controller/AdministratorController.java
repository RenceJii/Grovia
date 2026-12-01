package com.javarice.gwds.controller;

import com.javarice.gwds.model.Administrator;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.forms.AdministratorForm;
import com.javarice.gwds.ui.table.Column;
import java.awt.Window;
import java.util.List;

/**
 * Administrators module: system user accounts.
 */
public class AdministratorController extends ModuleController<Administrator> {

    public AdministratorController(Services services) {
        super(services);
    }

    @Override
    public String title() {
        return "Administrators";
    }

    @Override
    public String description() {
        return "Manage the accounts that approve memberships, verify suppliers and configure pricing.";
    }

    @Override
    public String entityName() {
        return "Administrator";
    }

    @Override
    public List<Column<Administrator>> columns() {
        return List.of(
                Column.of("ID", Column.Kind.INTEGER, 60, Administrator::getId),
                Column.text("Full Name", 200, Administrator::getFullName),
                Column.text("E-mail", 240, Administrator::getEmail),
                Column.of("Admin Level", Column.Kind.STATUS, 160, Administrator::getAdminLevel));
    }

    @Override
    public List<Administrator> loadAll() {
        return services.administrators.findAll();
    }

    @Override
    public int idOf(Administrator a) {
        return a.getId();
    }

    @Override
    public String label(Administrator a) {
        return a.getFullName();
    }

    @Override
    public String searchText(Administrator a) {
        return lower(String.valueOf(a.getId()), a.getFullName(), a.getEmail(), a.getAdminLevel());
    }

    @Override
    public List<String> filterOptions() {
        return List.of("All levels", Administrator.SUPER_ADMIN, Administrator.MANAGER, Administrator.CUSTOMER_SERVICE, Administrator.STAFF);
    }

    @Override
    public boolean matchesFilter(Administrator a, String option) {
        return option.equals(a.getAdminLevel());
    }

    @Override
    public RecordDetails details(Administrator a) {
        Administrator current = services.administrators.currentAdministrator();
        return new RecordDetails(a.getFullName(), "Administrator #" + a.getId(), a.getAdminLevel())
                .field("E-mail", a.getEmail())
                .field("Role", a.getRole())
                .field("Admin level", a.getAdminLevel())
                .field("Signed in to this console", a == current ? "Yes" : "No");
    }

    @Override
    public Administrator create(Window owner) {
        AdministratorForm form = new AdministratorForm(null);
        return showForm(owner, "Add Administrator", "Create an administrator account.", form, "Add Administrator",
                () -> services.administrators.create(form.toDraft()));
    }

    @Override
    public Administrator edit(Window owner, Administrator a) {
        AdministratorForm form = new AdministratorForm(a);
        return showForm(owner, "Edit Administrator", "Update " + a.getFullName() + "'s account.", form, "Save Changes",
                () -> services.administrators.update(a.getId(), form.toDraft()));
    }

    @Override
    protected void deleteRecord(Administrator a) throws ValidationException {
        services.administrators.delete(a.getId());
    }
}
