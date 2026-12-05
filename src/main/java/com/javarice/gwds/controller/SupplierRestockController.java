package com.javarice.gwds.controller;

import com.javarice.gwds.model.RestockTransaction;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.service.Validators;
import com.javarice.gwds.ui.forms.RestockForm;
import java.awt.Window;
import java.util.List;

/**
 * Supplier: inventory restock transactions scoped strictly to the signed-in supplier's products.
 */
public class SupplierRestockController extends RestockController {

    private final Supplier supplier;

    public SupplierRestockController(Services services, Supplier supplier) {
        super(services);
        this.supplier = supplier;
    }

    @Override
    public String title() {
        return "My Restocks";
    }

    @Override
    public String description() {
        return "Record stock restocks for your catalog items. Costs feed into your Financial Dashboard expenses.";
    }

    @Override
    public List<RestockTransaction> loadAll() {
        return services.restocks.restocksOf(supplier);
    }

    @Override
    public RestockTransaction create(Window owner) {
        RestockForm form = new RestockForm(services, null, supplier);
        return showForm(owner, "Record Restock", "Add incoming inventory for one of your products.",
                form, "Record Restock", () -> services.restocks.supplierCreate(supplier, form.toDraft()));
    }

    @Override
    public RestockTransaction edit(Window owner, RestockTransaction r) {
        RestockForm form = new RestockForm(services, r, supplier);
        return showForm(owner, "Edit Restock " + r.getCode(), "Corrections adjust the product's stock by the difference.",
                form, "Save Changes", () -> {
                    Validators.require(r.getSupplier() == supplier, r.getCode() + " does not belong to your account.");
                    return services.restocks.update(r.getId(), form.toDraft());
                });
    }

    @Override
    protected void deleteRecord(RestockTransaction r) throws ValidationException {
        Validators.require(r.getSupplier() == supplier, r.getCode() + " does not belong to your account.");
        services.restocks.delete(r.getId());
    }
}
