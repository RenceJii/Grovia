package com.javarice.gwds.service;

import com.javarice.gwds.data.DataStore;
import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.MembershipStatus;
import com.javarice.gwds.model.MembershipTier;
import com.javarice.gwds.model.Rider;
import com.javarice.gwds.model.RiderStatus;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.model.User;

/**
 * Sign-in for all four roles: Administrator, Client (Customer), Supplier and Rider.
 * <p>
 * Every user who has credentials signs in through {@code User.login()} (the class diagram's login
 * method), which compares SHA-256 hashes. This sample project seeds one demo account per role,
 * shown openly on the sign-in screen. After {@link #MAX_ATTEMPTS} wrong passwords in a row the form stays
 * locked for 30 seconds.
 */
public class AuthService {

    /** Demo accounts seeded by SeedData and shown on the sign-in screen (passwords stored only as hashes). */
    public static final String DEMO_USERNAME = "admin";
    public static final String DEMO_PASSWORD = "admin123";
    public static final String DEMO_CLIENT = "client";
    public static final String DEMO_CLIENT_PASSWORD = "client123";
    public static final String DEMO_SUPPLIER = "supplier";
    public static final String DEMO_SUPPLIER_PASSWORD = "supplier123";
    public static final String DEMO_RIDER = "rider";
    public static final String DEMO_RIDER_PASSWORD = "rider123";
    public static final int MAX_ATTEMPTS = 5;
    /** Field names carried by sign-in errors (see {@link ValidationException#getField()}). */
    public static final String USERNAME = "username";
    public static final String PASSWORD = "password";
    private static final long LOCK_MILLIS = 30_000;

    private final DataStore store;
    private final AdministratorService administrators;
    private final CustomerService customers;
    private final SupplierService suppliers;
    private final RiderService riders;
    private int failures;
    private long lockedUntil;
    private User signedIn;

    public AuthService(DataStore store, AdministratorService administrators) {
        this(store, administrators, new CustomerService(store), new SupplierService(store), new RiderService(store));
    }

    public AuthService(DataStore store, AdministratorService administrators, CustomerService customers,
                       SupplierService suppliers, RiderService riders) {
        this.store = store;
        this.administrators = administrators;
        this.customers = customers;
        this.suppliers = suppliers;
        this.riders = riders;
    }

    /**
     * Checks the credentials and returns the user who is now signed in: an Administrator, a
     * Customer (client), a Supplier or a Rider. The caller opens the console for that role.
     *
     * @throws ValidationException with a message for the sign-in form when a field is empty,
     *                             the credentials are wrong, or the form is locked
     */
    public User signIn(String username, String password) throws ValidationException {
        long now = System.currentTimeMillis();
        if (now < lockedUntil) {
            throw locked(lockedUntil - now);
        }
        String user = username == null ? "" : username.trim();
        if (user.isEmpty()) {
            throw new ValidationException("Username is required.", USERNAME);
        }
        if (password == null || password.isEmpty()) {
            throw new ValidationException("Password is required.", PASSWORD);
        }
        User candidate = null;
        for (User u : store.allUsers()) {
            if (u.hasUsername(user)) {
                candidate = u;
                break;
            }
        }
        User found = null;
        if (candidate == null) {
            com.javarice.gwds.model.PasswordHash.verifyDummy(password); // unknown usernames take as long
        } else if (candidate.login(user, password)) { // the class diagram's User.login()
            found = candidate;
        }
        if (found == null) {
            failures++;
            if (failures >= MAX_ATTEMPTS) {
                failures = 0;
                lockedUntil = now + LOCK_MILLIS;
                throw locked(LOCK_MILLIS);
            }
            // one message for both cases, so the form never reveals which usernames exist
            throw new ValidationException("Password is incorrect for that username. Check both and try again.", PASSWORD);
        }
        failures = 0;
        signedIn = found;
        administrators.actAs(found instanceof com.javarice.gwds.model.Administrator ? (com.javarice.gwds.model.Administrator) found : null);
        return found;
    }

    /** Lock message with the seconds still to wait, rounded up. */
    private static ValidationException locked(long millisLeft) {
        long secs = Math.max(1, (millisLeft + 999) / 1000);
        return new ValidationException("Too many wrong passwords. Try again in " + secs + " seconds.", PASSWORD);
    }

    public void signOut() {
        signedIn = null;
        administrators.actAs(null);
    }

    public User signedIn() {
        return signedIn;
    }

    // ---------------------------------------------------------------- role-specific signup

    /** Registers a new Client (Customer) account with store name, membership tier, and optional Gmail link. */
    public Customer registerClient(Customer draft, String username, String password) throws ValidationException {
        return Tx.run(store, () -> {
            Validators.require(draft != null, "No client registration data was provided.");
            draft.setStoreName(Validators.requireText(draft.getStoreName(), "Store name", 80));
            if (draft.getMembershipTier() == null) {
                draft.setMembershipTier(MembershipTier.STANDARD);
            }
            if (draft.getMembershipDocuments() != null && !draft.getMembershipDocuments().isBlank()) {
                draft.setMembershipStatus(MembershipStatus.PENDING);
            } else {
                draft.setMembershipStatus(MembershipStatus.NONE);
            }
            prepareCredentials(draft, username, password);
            return customers.create(draft);
        });
    }

    /** Registers a new Supplier account with company name, business permit/TIN, warehouse address, and optional Gmail link. */
    public Supplier registerSupplier(Supplier draft, String username, String password) throws ValidationException {
        return Tx.run(store, () -> {
            Validators.require(draft != null, "No supplier registration data was provided.");
            draft.setCompanyName(Validators.requireText(draft.getCompanyName(), "Company name", 80));
            draft.setBusinessPermitTin(Validators.requireText(draft.getBusinessPermitTin(), "Business Permit / TIN", 60));
            draft.setWarehouseAddress(Validators.requireText(draft.getWarehouseAddress(), "Warehouse address", 150));
            if (draft.getAddress().isBlank()) {
                draft.setAddress(draft.getWarehouseAddress());
            }
            if (draft.getServiceArea().isBlank()) {
                draft.setServiceArea("Cebu City");
            }
            if (draft.getProductsOffered().isBlank()) {
                draft.setProductsOffered(draft.getCategory() == null ? "Wholesale grocery goods" : draft.getCategory());
            }
            draft.setVerified(false);
            prepareCredentials(draft, username, password);
            return suppliers.create(draft);
        });
    }

    /** Registers a new Rider account with vehicle type, plate number, and optional Gmail link. */
    public Rider registerRider(Rider draft, String username, String password) throws ValidationException {
        return Tx.run(store, () -> {
            Validators.require(draft != null, "No rider registration data was provided.");
            draft.setVehicleType(Validators.requireText(draft.getVehicleType(), "Vehicle type", 30));
            draft.setPlateNumber(Validators.requireText(draft.getPlateNumber(), "Plate number", 30));
            draft.setStatus(RiderStatus.ACTIVE);
            prepareCredentials(draft, username, password);
            return riders.create(draft);
        });
    }

    private void prepareCredentials(User user, String username, String password) throws ValidationException {
        String uname = Validators.requireText(username, "Username", 50);
        if (uname.length() < 3) {
            throw new ValidationException("Username must be at least 3 characters.", USERNAME);
        }
        if (uname.contains(" ")) {
            throw new ValidationException("Username cannot contain spaces.", USERNAME);
        }
        for (User existing : store.allUsers()) {
            if (existing.hasUsername(uname)) {
                throw new ValidationException("Username \"" + uname + "\" is already taken.", USERNAME);
            }
        }
        if (password == null || password.length() < 6) {
            throw new ValidationException("Password must be at least 6 characters.", PASSWORD);
        }
        user.setGmailAddress(Validators.optionalGmail(user.getGmailAddress()));
        user.setCredentials(uname, password);
    }

}
