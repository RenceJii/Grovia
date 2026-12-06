package com.javarice.gwds.service;

import com.javarice.gwds.data.DataStore;
import com.javarice.gwds.model.Administrator;
import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.MembershipStatus;
import com.javarice.gwds.model.MembershipTier;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * C.R.U.D. for customer accounts plus the membership application workflow
 * (Use case 1: Register and manage account / membership).
 */
public class CustomerService implements CrudService<Customer, Customer> {

    private static final String UPGRADE_PREFIX = Customer.UPGRADE_PREFIX;
    private final DataStore store;
    private final RoleGuard guard = new RoleGuard();

    public CustomerService(DataStore store) {
        this.store = store;
    }

    void configureGuard(java.util.function.Supplier<com.javarice.gwds.model.User> user, java.util.function.BooleanSupplier strict) {
        guard.configure(user, strict);
    }

    @Override
    public Customer create(Customer draft) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireAdmin("Only administrators can register customer profiles directly.");
            return insertCustomer(draft);
        });
    }

    Customer createForSignup(Customer draft) throws ValidationException {
        return Tx.run(store, () -> insertCustomer(draft));
    }

    private Customer insertCustomer(Customer draft) throws ValidationException {
        validate(draft, -1);
        if (draft.getMembershipStatus() == null) {
            draft.setMembershipStatus(MembershipStatus.NONE);
        }
        if (draft.getMembershipTier() == null) {
            draft.setMembershipTier(MembershipTier.STANDARD);
        }
        draft.setRegisteredOn(LocalDate.now());
        return store.customers().insert(draft);
    }

    @Override
    public List<Customer> findAll() {
        return store.customers().findAll();
    }

    @Override
    public Optional<Customer> findById(int id) {
        return store.customers().findById(id);
    }

    @Override
    public Customer update(int id, Customer draft) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireAdmin("Only administrators can edit customer profiles.");
            Customer c = require(id);
            validate(draft, id);
            c.setFullName(draft.getFullName());
            c.setEmail(draft.getEmail());
            c.setGmailAddress(draft.getGmailAddress());
            c.setContactNumber(draft.getContactNumber());
            c.setBusinessName(draft.getBusinessName());
            c.setBarangay(draft.getBarangay());
            c.setDeliveryAddress(draft.getDeliveryAddress());
            c.setMembershipTier(draft.getMembershipTier());
            c.setMembershipDocuments(draft.getMembershipDocuments());
            if (draft.getMembershipStatus() != c.getMembershipStatus()) {
                if (draft.getMembershipStatus() == MembershipStatus.APPROVED) {
                    applyPendingUpgradeTier(c);
                }
                c.setMembershipStatus(draft.getMembershipStatus());
                c.setMembershipReviewedBy(draft.getMembershipStatus() == MembershipStatus.APPROVED
                        || draft.getMembershipStatus() == MembershipStatus.DENIED ? "Edited by administrator" : "");
            }
            return c;
        });
    }

    @Override
    public void delete(int id) throws ValidationException {
        Tx.run(store, () -> {
            guard.requireAdmin("Only administrators can delete customer accounts.");
            Customer c = require(id);
            long orders = store.orders().findAll().stream().filter(o -> o.getCustomer() == c).count();
            Validators.require(orders == 0, c.getFullName() + " has " + orders
                    + " order(s) on record. Delete or reassign those orders before removing this customer.");
            store.customers().delete(id);
            return null;
        });
    }

    public int orderCount(Customer c) {
        return (int) store.orders().findAll().stream().filter(o -> o.getCustomer() == c).count();
    }

    /** Client: applies for membership for themselves; one application waits for review at a time. */
    public Customer applyForMembership(Customer self, String documents) throws ValidationException {
        return applyForMembership(self, self == null ? MembershipTier.STANDARD : self.getMembershipTier(), documents);
    }

    /** Client: applies for membership or requests a tier upgrade for themselves. */
    public Customer applyForMembership(Customer self, MembershipTier desiredTier, String documents) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireCustomer(self, "Only client accounts can apply for membership.",
                    "You can only apply for membership on your own account.");
            Validators.require(self != null && store.customers().exists(self.getId()), "Sign in as a client to apply for membership.");
            Validators.require(self.getMembershipStatus() != MembershipStatus.PENDING,
                    "Your application is already waiting for an administrator to review it.");
            MembershipTier tier = desiredTier == null ? MembershipTier.STANDARD : desiredTier;
            if (self.isMember()) {
                Validators.require(tier != self.getMembershipTier(),
                        self.getFullName() + " is already a member on the " + tier + " tier.");
                String docs = Validators.requireText(documents, "Supporting documents", 170);
                // Keep approved tier intact until an administrator reviews the requested tier upgrade.
                self.applyMembership(UPGRADE_PREFIX + tier.name() + "] " + docs);
                return self;
            }
            self.setMembershipTier(tier);
            return applyMembershipInternal(self.getId(), documents);
        });
    }

    public Customer applyMembership(int id, String documents) throws ValidationException {
        return Tx.run(store, () -> {
            Customer c = require(id);
            if (guard.current() instanceof Customer) {
                guard.requireCustomer(c, "Only client accounts can apply for membership.",
                        "You can only apply for membership on your own account.");
            } else if (guard.current() != null) {
                guard.requireAdmin("Only clients or administrators can submit membership applications.");
            } else {
                Validators.require(!guard.isStrictSession(), "Sign in to submit a membership application.");
            }
            return applyMembershipInternal(id, documents);
        });
    }

    private Customer applyMembershipInternal(int id, String documents) throws ValidationException {
        Customer c = require(id);
        Validators.require(!c.isMember(), c.getFullName() + " is already a member.");
        String docs = Validators.requireText(documents, "Supporting documents", 200);
        c.applyMembership(docs);
        return c;
    }

    public Customer approveMembership(int id, Administrator reviewer) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireAdmin("Only administrators can approve memberships.");
            guard.requireSelf(reviewer, "Sign in as that administrator to approve memberships.");
            Customer c = require(id);
            Validators.require(c.getMembershipStatus() == MembershipStatus.PENDING,
                    "Only applications that are Pending Verification can be approved.");
            Validators.require(!c.getMembershipDocuments().isBlank(),
                    "The application has no supporting documents and cannot be approved.");
            Validators.require(reviewer != null, "An administrator account is required to review memberships.");
            applyPendingUpgradeTier(c);
            reviewer.approveMembership(c);
            return c;
        });
    }

    private static void applyPendingUpgradeTier(Customer c) {
        MembershipTier target = c.getPendingUpgradeTier();
        if (target != null) {
            c.setMembershipTier(target);
            c.setMembershipDocuments(c.getDisplayMembershipDocuments());
        }
    }

    public Customer denyMembership(int id, Administrator reviewer) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireAdmin("Only administrators can deny memberships.");
            guard.requireSelf(reviewer, "Sign in as that administrator to deny memberships.");
            Customer c = require(id);
            Validators.require(c.getMembershipStatus() == MembershipStatus.PENDING,
                    "Only applications that are Pending Verification can be denied.");
            Validators.require(reviewer != null, "An administrator account is required to review memberships.");
            if (c.isPendingUpgrade()) {
                // Keep existing approved membership intact; only the requested tier upgrade was denied.
                c.setMembershipDocuments(c.getDisplayMembershipDocuments());
                c.setMembershipStatus(MembershipStatus.APPROVED);
                c.setMembershipReviewedBy(reviewer.getFullName() + " (upgrade declined)");
            } else {
                reviewer.denyMembership(c);
            }
            return c;
        });
    }

    /** Admin: customers flagged for 3 or more consecutive cancelled orders. */
    public List<Customer> flaggedForCancellations() {
        List<Customer> flagged = new ArrayList<>();
        for (Customer c : findAll()) {
            if (c.isFlaggedForCancellations()) {
                flagged.add(c);
            }
        }
        return flagged;
    }

    /** Admin: records an official warning notice on a client flagged for consecutive cancellations. */
    public Customer sendWarningNotice(int customerId, Administrator admin, String message) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireAdmin("Only administrators can send warning notices.");
            guard.requireSelf(admin, "Sign in as that administrator to send warning notices.");
            Customer c = require(customerId);
            Validators.require(admin != null, "An administrator account is required to send warning notices.");
            String msg = Validators.requireText(message, "Warning notice", 300);
            c.setWarningNotice(msg);
            c.setWarningSentAt(LocalDateTime.now());
            return c;
        });
    }

    private Customer require(int id) throws ValidationException {
        return findById(id).orElseThrow(() -> new ValidationException("Customer #" + id + " no longer exists."));
    }

    private void validate(Customer c, int selfId) throws ValidationException {
        Validators.require(c != null, "No customer data was provided.");
        c.setFullName(Validators.requireText(c.getFullName(), "Full name", 80));
        Validators.require(c.getFullName().length() >= 2, "Full name must have at least 2 characters.");
        c.setEmail(Validators.requireEmail(c.getEmail()));
        c.setGmailAddress(Validators.optionalGmail(c.getGmailAddress()));
        Validators.require(!store.isEmailTaken(c.getEmail(), selfId),
                "The e-mail address " + c.getEmail() + " is already registered to another account.");
        c.setContactNumber(Validators.requirePhone(c.getContactNumber(), "Contact number"));
        c.setBusinessName(Validators.optionalText(c.getBusinessName(), "Business name", 80));
        Validators.requireSelected(c.getBarangay(), "the customer's Cebu City barangay");
        Validators.require(store.serviceAreas().exists(c.getBarangay().getId()), "The selected barangay no longer exists.");
        c.setDeliveryAddress(Validators.requireText(c.getDeliveryAddress(), "Street address", 150));
        c.setMembershipDocuments(Validators.optionalText(c.getMembershipDocuments(), "Supporting documents", 200));
        Validators.requireSelected(c.getMembershipStatus(), "a membership status");
        if (c.getMembershipStatus() == MembershipStatus.PENDING || c.getMembershipStatus() == MembershipStatus.APPROVED) {
            Validators.require(!c.getMembershipDocuments().isEmpty(),
                    "Membership requires supporting documents (e.g. barangay clearance, DTI permit).");
        }
    }
}
