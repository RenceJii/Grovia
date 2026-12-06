package com.javarice.gwds.controller;

import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.components.Logos;
import com.javarice.gwds.ui.forms.SupplierForm;
import com.javarice.gwds.ui.table.Column;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;

/**
 * Suppliers module: Cebu wholesaler profiles, logos and verification.
 */
public class SupplierController extends ModuleController<Supplier> {

    public SupplierController(Services services) {
        super(services);
    }

    @Override
    public String title() {
        return "Suppliers";
    }

    @Override
    public String description() {
        return "Cebu wholesalers of meat, produce, seafood, pantry and dairy goods. Only verified suppliers' products can be ordered.";
    }

    @Override
    public String entityName() {
        return "Supplier";
    }

    @Override
    public List<Column<Supplier>> columns() {
        return List.of(
                Column.of("", Column.Kind.IMAGE, 50, s -> Logos.of(s, 30)),
                Column.text("Company", 250, Supplier::getCompanyName),
                Column.text("Category", 150, Supplier::getCategory),
                Column.text("Contact No.", 130, Supplier::getContactNumber),
                Column.text("Service Area", 220, Supplier::getServiceArea),
                Column.of("Products", Column.Kind.INTEGER, 80, s -> services.suppliers.productCount(s)),
                Column.of("Status", Column.Kind.STATUS, 110, s -> s.isVerified() ? "Verified" : "Unverified"));
    }

    @Override
    public List<Supplier> loadAll() {
        return services.suppliers.findAll();
    }

    @Override
    public int idOf(Supplier s) {
        return s.getId();
    }

    @Override
    public String label(Supplier s) {
        return s.getCompanyName();
    }

    @Override
    public String searchText(Supplier s) {
        return lower(String.valueOf(s.getId()), s.getCompanyName(), s.getCategory(), s.getProductsOffered(), s.getServiceArea(),
                s.getFullName(), s.getEmail(), s.getContactNumber(), s.getAlternateNumber(), s.getAddress());
    }

    @Override
    public List<String> filterOptions() {
        List<String> options = new ArrayList<>(List.of("All suppliers", "Verified", "Unverified"));
        options.addAll(List.of(Supplier.CATEGORIES));
        return options;
    }

    @Override
    public boolean matchesFilter(Supplier s, String option) {
        if ("Verified".equals(option)) {
            return s.isVerified();
        }
        if ("Unverified".equals(option)) {
            return !s.isVerified();
        }
        return option.equals(s.getCategory());
    }

    @Override
    public RecordDetails details(Supplier s) {
        return new RecordDetails(s.getCompanyName(), s.getCategory() + "  •  Supplier #" + s.getId(),
                s.isVerified() ? "Verified" : "Unverified")
                .image(Logos.of(s, 96))
                .section("Catalogue")
                .field("Products offered", s.getProductsOffered())
                .field("Products listed in Grovia", String.valueOf(services.suppliers.productCount(s)))
                .field("Service area", s.getServiceArea())
                .section("Compliance & Contact")
                .field("Business permit / TIN", s.getBusinessPermitTin())
                .field("Warehouse address", s.getWarehouseAddress())
                .field("Contact number", s.getContactNumber())
                .field("Alternate number", s.getAlternateNumber())
                .field("Contact person", s.getFullName())
                .field("E-mail", s.getEmail())
                .field("Business address", s.getAddress());
    }

    @Override
    public Supplier create(Window owner) {
        SupplierForm form = new SupplierForm(null);
        return showForm(owner, "Add Supplier", "Create a wholesaler / supplier profile.", form, "Add Supplier",
                () -> services.suppliers.create(form.toDraft()));
    }

    @Override
    public Supplier edit(Window owner, Supplier s) {
        SupplierForm form = new SupplierForm(s);
        return showForm(owner, "Edit Supplier", "Update the profile of " + s.getCompanyName() + ".", form, "Save Changes",
                () -> services.suppliers.update(s.getId(), form.toDraft()));
    }

    @Override
    protected void deleteRecord(Supplier s) throws ValidationException {
        services.suppliers.delete(s.getId());
    }

    @Override
    public List<ExtraAction<Supplier>> extraActions() {
        return List.of(ExtraAction.async("Verify Supplier", AppButton.Variant.PRIMARY, s -> !s.isVerified(), (owner, s) -> {
            services.suppliers.verify(s.getId(), services.administrators.currentAdministrator());
            return s.getCompanyName() + " is now a verified supplier.";
        }));
    }
}
