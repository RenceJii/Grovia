package com.javarice.gwds.controller;

import com.javarice.gwds.model.RestockTransaction;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.forms.RestockForm;
import com.javarice.gwds.ui.table.Column;
import com.javarice.gwds.util.Format;
import java.awt.Window;
import java.time.LocalDate;
import java.util.List;

/**
 * Restocks module: purchases from suppliers that add stock.
 */
public class RestockController extends ModuleController<RestockTransaction> {

    public RestockController(Services services) {
        super(services);
    }

    @Override
    public String title() {
        return "Restocks";
    }

    @Override
    public String description() {
        return "Record restock purchases from suppliers. Stock levels update automatically.";
    }

    @Override
    public String entityName() {
        return "Restock";
    }

    @Override
    public String addLabel() {
        return "Record Restock";
    }

    @Override
    public List<Column<RestockTransaction>> columns() {
        return List.of(
                Column.text("Restock No.", 100, RestockTransaction::getCode),
                Column.of("Date", Column.Kind.DATE, 105, RestockTransaction::getRestockDate),
                Column.withIcon("Product", 220, r -> r.getProduct().getName(),
                        r -> com.javarice.gwds.ui.components.ProductImages.thumb(r.getProduct().getName(), 30)),
                Column.text("Supplier", 200, r -> r.getSupplier().getCompanyName()),
                Column.of("Qty Added", Column.Kind.INTEGER, 85, RestockTransaction::getQuantityAdded),
                Column.of("Unit Cost", Column.Kind.CURRENCY, 100, RestockTransaction::getUnitCost),
                Column.of("Total Cost", Column.Kind.CURRENCY, 115, RestockTransaction::getRestockCost));
    }

    @Override
    public List<RestockTransaction> loadAll() {
        return services.restocks.findAll();
    }

    @Override
    public int idOf(RestockTransaction r) {
        return r.getId();
    }

    @Override
    public String label(RestockTransaction r) {
        return r.getCode();
    }

    @Override
    public String searchText(RestockTransaction r) {
        return lower(r.getCode(), r.getProduct().getName(), r.getSupplier().getCompanyName(), r.getRemarks());
    }

    @Override
    public List<String> filterOptions() {
        return List.of("All dates", "Last 7 days", "Last 30 days");
    }

    @Override
    public boolean matchesFilter(RestockTransaction r, String option) {
        int days = "Last 7 days".equals(option) ? 7 : 30;
        return !r.getRestockDate().isBefore(LocalDate.now().minusDays(days));
    }

    @Override
    public RecordDetails details(RestockTransaction r) {
        return new RecordDetails(r.getCode(), Format.date(r.getRestockDate()), null)
                .image(com.javarice.gwds.ui.components.ProductImages.icon(r.getProduct().getName(), 96))
                .field("Product", r.getProduct().getName() + " (" + r.getProduct().getUnit() + ")")
                .field("Supplier", r.getSupplier().getCompanyName())
                .field("Quantity added", String.valueOf(r.getQuantityAdded()))
                .field("Unit cost", Format.peso(r.getUnitCost()))
                .field("Total restock cost", Format.peso(r.getRestockCost()))
                .field("Current stock of product", String.valueOf(r.getProduct().getStockQuantity()))
                .field("Remarks", r.getRemarks());
    }

    @Override
    protected String deleteWarning(RestockTransaction r) {
        return "Deleting this record removes " + r.getQuantityAdded() + " " + r.getProduct().getUnit() + " from the stock of "
                + r.getProduct().getName() + ".";
    }

    @Override
    public RestockTransaction create(Window owner) {
        RestockForm form = new RestockForm(services, null);
        return showForm(owner, "Record Restock", "Record stock received from a supplier.", form, "Record Restock",
                () -> services.restocks.create(form.toDraft()));
    }

    @Override
    public RestockTransaction edit(Window owner, RestockTransaction r) {
        RestockForm form = new RestockForm(services, r);
        return showForm(owner, "Edit Restock " + r.getCode(), "Corrections adjust the product's stock by the difference.",
                form, "Save Changes", () -> services.restocks.update(r.getId(), form.toDraft()));
    }

    @Override
    protected void deleteRecord(RestockTransaction r) throws ValidationException {
        services.restocks.delete(r.getId());
    }
}
