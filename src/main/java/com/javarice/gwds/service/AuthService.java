package com.javarice.gwds.service;

import com.javarice.gwds.data.DataStore;
import com.javarice.gwds.model.Administrator;
import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.MembershipStatus;
import com.javarice.gwds.model.MembershipTier;
import com.javarice.gwds.model.Rider;
import com.javarice.gwds.model.RiderStatus;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.model.User;
import java.util.List;

/**
 * Sign-in for all four roles: Administrator, Client (Customer), Supplier and Rider.
 * <p>
 * Every user who has credentials signs in through {@code User.login()}, which verifies
 * salted PBKDF2-HMAC-SHA256 hashes (600,000 iterations). Failed attempts are rate-limited
 * per username (5 attempts -> 30s lockout, persisted across restarts in database mode).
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
    private final RoleGuard guard = new RoleGuard();
    private final java.util.Map<String, Integer> failuresByUser = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.Map<String, Long> lockUntilByUser = new java.util.concurrent.ConcurrentHashMap<>();
    private volatile User signedIn;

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
        loadPersistedLockouts();
    }

    void configureGuard(java.util.function.Supplier<User> user, java.util.function.BooleanSupplier strict) {
        guard.configure(user, strict);
    }

    /**
     * Checks the credentials and returns the user who is now signed in: an Administrator, a
     * Customer (client), a Supplier or a Rider. The caller opens the console for that role.
     *
     * @throws ValidationException with a message for the sign-in form when a field is empty,
     *                             the credentials are wrong, or the form is locked
     */
    public User signIn(String username, String password) throws ValidationException {
        String user = username == null ? "" : username.trim();
        if (user.isEmpty()) {
            throw new ValidationException("Username is required.", USERNAME);
        }
        String key = user.toLowerCase();
        long now = System.currentTimeMillis();
        long lockedUntil = lockUntilByUser.getOrDefault(key, 0L);
        if (now < lockedUntil) {
            throw locked(lockedUntil - now);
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
            int fails = failuresByUser.getOrDefault(key, 0) + 1;
            if (fails >= MAX_ATTEMPTS) {
                failuresByUser.put(key, 0);
                lockUntilByUser.put(key, now + LOCK_MILLIS);
                savePersistedLockouts();
                throw locked(LOCK_MILLIS);
            }
            failuresByUser.put(key, fails);
            savePersistedLockouts();
            // one message for both cases, so the form never reveals which usernames exist
            throw new ValidationException("Password is incorrect for that username. Check both and try again.", PASSWORD);
        }
        failuresByUser.remove(key);
        lockUntilByUser.remove(key);
        savePersistedLockouts();
        signedIn = found;
        administrators.actAs(found instanceof com.javarice.gwds.model.Administrator ? (com.javarice.gwds.model.Administrator) found : null);
        return found;
    }

    private java.nio.file.Path lockoutFile() {
        return java.nio.file.Paths.get(System.getProperty("user.home"), ".grovia", "auth-lockout.properties");
    }

    /** Reloads persisted brute-force lockouts once database persistence has been attached. */
    public void reloadPersistedLockouts() {
        loadPersistedLockouts();
    }

    private void loadPersistedLockouts() {
        if (!store.isPersistent()) {
            return;
        }
        java.nio.file.Path f = lockoutFile();
        if (!java.nio.file.Files.isRegularFile(f)) {
            return;
        }
        java.util.Properties p = new java.util.Properties();
        try (java.io.InputStream in = java.nio.file.Files.newInputStream(f)) {
            p.load(in);
            long now = System.currentTimeMillis();
            for (String k : p.stringPropertyNames()) {
                if (k.startsWith("fail.")) {
                    String u = k.substring(5);
                    failuresByUser.put(u, Integer.parseInt(p.getProperty(k, "0")));
                } else if (k.startsWith("lock.")) {
                    String u = k.substring(5);
                    long until = Long.parseLong(p.getProperty(k, "0"));
                    if (until > now) {
                        lockUntilByUser.put(u, until);
                    }
                }
            }
        } catch (Exception ignored) {
            // corrupted lockout cache resets cleanly
        }
    }

    private void savePersistedLockouts() {
        if (!store.isPersistent()) {
            return;
        }
        java.nio.file.Path f = lockoutFile();
        java.util.Properties p = new java.util.Properties();
        long now = System.currentTimeMillis();
        failuresByUser.forEach((u, cnt) -> {
            if (cnt > 0) {
                p.setProperty("fail." + u, String.valueOf(cnt));
            }
        });
        lockUntilByUser.forEach((u, until) -> {
            if (until > now) {
                p.setProperty("lock." + u, String.valueOf(until));
            }
        });
        try {
            java.nio.file.Files.createDirectories(f.getParent());
            try (java.io.OutputStream out = java.nio.file.Files.newOutputStream(f)) {
                p.store(out, "Grovia auth rate-limit state");
            }
        } catch (Exception ignored) {
            // do not block auth on non-writable home dir
        }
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
            return customers.createForSignup(draft);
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
            return suppliers.createForSignup(draft);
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
            return riders.createForSignup(draft);
        });
    }

    // ---------------------------------------------------------------- account oversight (administrator)

    /** Every account on the platform, for the administrator's Users page. */
    public List<User> allAccounts() {
        return store.allUsers();
    }

    /**
     * An administrator sets a new temporary password for an account; passwords are stored only as
     * hashes, so they can be replaced but never shown. Only a Super Admin may reset an administrator.
     */
    public void resetPassword(User admin, int userId, String newPassword) throws ValidationException {
        Tx.run(store, () -> {
            guard.requireAdmin("Only administrators can reset passwords.");
            guard.requireSelf(admin, "Sign in as that administrator to reset passwords.");
            Validators.require(admin instanceof Administrator, "Only administrators can reset passwords.");
            User target = store.findUserById(userId);
            Validators.require(target != null, "That account no longer exists.");
            Validators.require(!target.getUsername().isEmpty(), target.getFullName() + " has no login to reset.");
            Validators.require(!(target instanceof Administrator)
                    || Administrator.SUPER_ADMIN.equals(((Administrator) admin).getAdminLevel()),
                    "Only a Super Admin can reset an administrator's password.");
            Validators.requireStrongPassword(newPassword, target.getUsername(), PASSWORD);
            target.setCredentials(target.getUsername(), newPassword);
            failuresByUser.remove(target.getUsername().toLowerCase());
            lockUntilByUser.remove(target.getUsername().toLowerCase());
            savePersistedLockouts();
            return null;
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
        Validators.requireStrongPassword(password, uname, PASSWORD);
        user.setGmailAddress(Validators.optionalGmail(user.getGmailAddress()));
        user.setCredentials(uname, password);
    }

}
