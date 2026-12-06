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
                Column.of("ID", Column.Kind.ID, 60, Customer::getId),
                Column.text("Full Name", 165, Customer::getFullName),
                Column.text("Business", 160, c -> Format.orDash(c.getBusinessName())),
                Column.text("Contact", 115, Customer::getContactNumber),
                Column.text("Barangay", 110, c -> c.getBarangay() == null ? "" : c.getBarangay().getBarangay()),
                Column.of("Tier", Column.Kind.STATUS, 95, c -> c.getMembershipTier().toString()),
                Column.of("Membership", Column.Kind.STATUS, 145, c -> c.getMembershipStatus().toString()),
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
        return List.of("All memberships", "Members", "Non-members", "Pending Verification", "Denied", "Flagged (3+ Cancels)");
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
            case "Flagged (3+ Cancels)":
                return c.isFlaggedForCancellations();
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
                .field("Linked Gmail", c.getGmailAddress())
                .field("Contact number", c.getContactNumber())
                .field("Store / Business", c.getBusinessName())
                .section("Address")
                .field("Barangay", c.getBarangay() == null ? "" : c.getBarangay().getBarangay() + ", Cebu City")
                .field("Street address", c.getDeliveryAddress())
                .section("Membership & Standing")
                .field("Status", c.getMembershipStatus().toString() + " (" + c.getMembershipTier() + ")")
                .field("Supporting documents", c.getMembershipDocuments())
                .field("Reviewed by", c.getMembershipReviewedBy())
                .field("Orders on record", String.valueOf(services.customers.orderCount(c)))
                .field("Consecutive cancellations", String.valueOf(c.getConsecutiveCancellations()))
                .field("Warning notice", c.getWarningNotice());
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
                        c -> c.getMembershipStatus() == MembershipStatus.PENDING, this::deny),
                new ExtraAction<>("Send Warning Notice", AppButton.Variant.DANGER,
                        Customer::isFlaggedForCancellations, this::warnClient));
    }

    private String warnClient(Window owner, Customer c) throws ValidationException {
        String defaultMsg = "Notice: Your account has " + c.getConsecutiveCancellations()
                + " consecutive cancelled orders. Repeated cancellations may restrict ordering privileges.";
        com.javarice.gwds.ui.components.FormPanel form = new com.javarice.gwds.ui.components.FormPanel(1);
        javax.swing.JTextArea area = com.javarice.gwds.ui.components.Fields.area(defaultMsg, 4);
        form.addField("Warning Message", area, true);
        com.javarice.gwds.ui.components.FormDialog dialog = new com.javarice.gwds.ui.components.FormDialog(
                owner, "Send Admin Warning Notice",
                "Send a formal cancellation warning notice to " + c.getFullName() + ".",
                form, "Send Warning");
        dialog.setAsync(savesToDatabase());
        dialog.setSaveAction(() -> {
            String msg = area.getText().trim();
            if (msg.isEmpty()) {
                throw new ValidationException("Warning message is required.");
            }
            services.customers.sendWarningNotice(c.getId(), services.administrators.currentAdministrator(), msg);
        });
        return dialog.open() ? "Warning notice sent to " + c.getFullName() + "." : null;
    }

    private String approve(Window owner, Customer c) throws ValidationException {
        String targetTier = c.isPendingUpgrade() && c.getPendingUpgradeTier() != null
                ? " (" + c.getMembershipTier() + " → " + c.getPendingUpgradeTier() + " upgrade)"
                : " (" + c.getMembershipTier() + " tier)";
        if (!Dialogs.confirm(owner, "Approve Membership", "Approve the membership application of " + c.getFullName()
                + targetTier + "?\n\nDocuments: " + Format.orDash(c.getDisplayMembershipDocuments())
                + "\n\nThe client will receive member discounts and delivery discounts.", "Approve")) {
            return null;
        }
        services.customers.approveMembership(c.getId(), services.administrators.currentAdministrator());
        return c.getFullName() + " is now an approved " + c.getMembershipTier() + " member.";
    }

    private String deny(Window owner, Customer c) throws ValidationException {
        String detail = c.isPendingUpgrade()
                ? "Decline the tier upgrade request of " + c.getFullName() + "? Their existing approved membership will remain active."
                : "Deny the membership application of " + c.getFullName() + "?";
        if (!Dialogs.confirm(owner, "Deny Membership", detail, "Deny")) {
            return null;
        }
        services.customers.denyMembership(c.getId(), services.administrators.currentAdministrator());
        return c.getMembershipStatus() == MembershipStatus.APPROVED
                ? "Tier upgrade request for " + c.getFullName() + " was declined; existing membership preserved."
                : "Membership application of " + c.getFullName() + " was denied.";
    }
}
