package com.javarice.gwds.controller;

import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.MembershipStatus;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.components.Dialogs;
import com.javarice.gwds.ui.forms.CustomerForm;
import com.javarice.gwds.ui.table.Column;
import com.javarice.gwds.util.Format;
import java.awt.Window;
import java.util.List;

/**
 * Customers module: account registration and membership review.
 */
public class CustomerController extends ModuleController<Customer> {

    public CustomerController(Services services) {
        super(services);
    }

    @Override
    public String title() {
        return "Customers";
    }

    @Override
    public String description() {
        return "Register buyers, keep their Cebu City addresses current and review membership applications.";
    }

    @Override
    public String entityName() {
        return "Customer";
    }

    @Override
    public String addLabel() {
        return "Register Customer";
    }

    @Override
    public List<Column<Customer>> columns() {
        return List.of(
                Column.of("ID", Column.Kind.INTEGER, 60, Customer::getId),
                Column.text("Full Name", 170, Customer::getFullName),
                Column.text("Business", 170, c -> Format.orDash(c.getBusinessName())),
                Column.text("Contact", 115, Customer::getContactNumber),
                Column.text("Barangay", 110, c -> c.getBarangay() == null ? "" : c.getBarangay().getBarangay()),
                Column.of("Membership", Column.Kind.STATUS, 150, c -> c.getMembershipStatus().toString()),
                Column.of("Registered", Column.Kind.DATE, 110, Customer::getRegisteredOn));
    }

    @Override
    public List<Customer> loadAll() {
        return services.customers.findAll();
    }

    @Override
    public int idOf(Customer c) {
        return c.getId();
    }

    @Override
    public String label(Customer c) {
        return c.getFullName();
    }

    @Override
    public String searchText(Customer c) {
        return lower(String.valueOf(c.getId()), c.getFullName(), c.getEmail(), c.getBusinessName(), c.getContactNumber(),
                c.getBarangay() == null ? "" : c.getBarangay().getBarangay(), c.getDeliveryAddress());
    }

    @Override
    public List<String> filterOptions() {
        return List.of("All memberships", "Members", "Non-members", "Pending Verification", "Denied");
    }

    @Override
    public boolean matchesFilter(Customer c, String option) {
        switch (option) {
            case "Members":
                return c.getMembershipStatus() == MembershipStatus.APPROVED;
            case "Non-members":
                return c.getMembershipStatus() == MembershipStatus.NONE;
            case "Pending Verification":
                return c.getMembershipStatus() == MembershipStatus.PENDING;
            case "Denied":
                return c.getMembershipStatus() == MembershipStatus.DENIED;
            default:
                return true;
        }
    }

    @Override
    public RecordDetails details(Customer c) {
        return new RecordDetails(c.getFullName(), "Customer #" + c.getId() + "  •  registered " + Format.date(c.getRegisteredOn()),
                c.getMembershipStatus().toString())
                .section("Contact")
                .field("E-mail", c.getEmail())
                .field("Contact number", c.getContactNumber())
                .field("Business name", c.getBusinessName())
                .section("Address")
                .field("Barangay", c.getBarangay() == null ? "" : c.getBarangay().getBarangay() + ", Cebu City")
                .field("Street address", c.getDeliveryAddress())
                .section("Membership")
                .field("Status", c.getMembershipStatus().toString())
                .field("Supporting documents", c.getMembershipDocuments())
                .field("Reviewed by", c.getMembershipReviewedBy())
                .field("Orders on record", String.valueOf(services.customers.orderCount(c)));
    }

    @Override
    public Customer create(Window owner) {
        CustomerForm form = new CustomerForm(services, null);
        return showForm(owner, "Register New Customer", "Create a buyer account. Membership applications start as Pending Verification.",
                form, "Register Customer", () -> services.customers.create(form.toDraft()));
    }

    @Override
    public Customer edit(Window owner, Customer c) {
        CustomerForm form = new CustomerForm(services, c);
        return showForm(owner, "Edit Customer", "Update " + c.getFullName() + "'s account (Customer #" + c.getId() + ").",
                form, "Save Changes", () -> services.customers.update(c.getId(), form.toDraft()));
    }

    @Override
    protected void deleteRecord(Customer c) throws ValidationException {
        services.customers.delete(c.getId());
    }

    @Override
    public List<ExtraAction<Customer>> extraActions() {
        return List.of(
                new ExtraAction<>("Approve Membership", AppButton.Variant.PRIMARY,
                        c -> c.getMembershipStatus() == MembershipStatus.PENDING, this::approve),
                new ExtraAction<>("Deny", AppButton.Variant.SECONDARY,
                        c -> c.getMembershipStatus() == MembershipStatus.PENDING, this::deny));
    }

    private String approve(Window owner, Customer c) throws ValidationException {
        if (!Dialogs.confirm(owner, "Approve Membership", "Approve the membership application of " + c.getFullName()
                + "?\n\nDocuments: " + Format.orDash(c.getMembershipDocuments())
                + "\n\nThe customer will receive member discounts and delivery discounts.", "Approve")) {
            return null;
        }
        services.customers.approveMembership(c.getId(), services.administrators.currentAdministrator());
        return c.getFullName() + " is now a member. Notification sent to " + c.getEmail() + ".";
    }

    private String deny(Window owner, Customer c) throws ValidationException {
        if (!Dialogs.confirm(owner, "Deny Membership", "Deny the membership application of " + c.getFullName() + "?", "Deny")) {
            return null;
        }
        services.customers.denyMembership(c.getId(), services.administrators.currentAdministrator());
        return "Membership application of " + c.getFullName() + " was denied. Notification sent to " + c.getEmail() + ".";
    }
}
