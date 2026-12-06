package com.javarice.gwds.service;

import com.javarice.gwds.data.DataStore;
import com.javarice.gwds.data.SeedData;

/**
 * Wires every service to one shared DataStore: MySQL-backed in normal use (see Startup), or
 * in memory only for demo mode and the test suites.
 */
public final class Services {

    public final DataStore store;
    public final ServiceAreaService areas;
    public final SettingsService settings;
    public final CustomerService customers;
    public final SupplierService suppliers;
    public final AdministratorService administrators;
    public final ProductService products;
    public final DeliveryService deliveries;
    public final OrderService orders;
    public final RestockService restocks;
    public final SupplierExpenseService expenses;
    public final RiderService riders;
    public final ChatService chat;
    public final ReportService reports;
    public final AuthService auth;
    private volatile boolean strictSession;
    private volatile com.javarice.gwds.data.db.Database database;

    public Services(DataStore store) {
        this.store = store;
        this.areas = new ServiceAreaService(store);
        this.settings = new SettingsService(store);
        this.customers = new CustomerService(store);
        this.suppliers = new SupplierService(store);
        this.administrators = new AdministratorService(store);
        this.products = new ProductService(store);
        this.deliveries = new DeliveryService(store);
        this.orders = new OrderService(store, deliveries);
        this.restocks = new RestockService(store);
        this.expenses = new SupplierExpenseService(store);
        this.riders = new RiderService(store);
        this.chat = new ChatService(store);
        this.reports = new ReportService(store);
        this.auth = new AuthService(store, administrators, customers, suppliers, riders);

        java.util.function.Supplier<com.javarice.gwds.model.User> user = this.auth::signedIn;
        java.util.function.BooleanSupplier strict = () -> this.strictSession;
        this.areas.configureGuard(user, strict);
        this.settings.configureGuard(user, strict);
        this.customers.configureGuard(user, strict);
        this.suppliers.configureGuard(user, strict);
        this.administrators.configureGuard(user, strict);
        this.products.configureGuard(user, strict);
        this.deliveries.configureGuard(user, strict);
        this.orders.configureGuard(user, strict);
        this.restocks.configureGuard(user, strict);
        this.expenses.configureGuard(user, strict);
        this.riders.configureGuard(user, strict);
        this.chat.configureGuard(user, strict);
        this.reports.configureGuard(user, strict);
        this.auth.configureGuard(user, strict);
    }

    /** Enforces an authenticated session for all domain mutations (enabled by the UI runtime). */
    public void enableStrictSession() {
        this.strictSession = true;
    }

    /** Runs startup seeding without strict-session enforcement even when enabled later. */
    public void seedSampleData() throws ValidationException {
        boolean wasStrict = this.strictSession;
        this.strictSession = false;
        try {
            Tx.run(store, () -> {
                SeedData.load(this);
                return null;
            });
        } finally {
            this.strictSession = wasStrict;
        }
    }

    /** Refreshes the in-memory store from MySQL when backed by a database and idle. */
    public boolean syncFromDatabase() {
        return store.syncFromPersistence();
    }

    /** Phase 1 (off EDT): reads committed MySQL rows without mutating live domain objects. */
    public Object fetchSyncSnapshot() {
        return store.fetchPersistenceSnapshot();
    }

    /** Phase 2 (on EDT): applies a fetched snapshot into the store atomically. */
    public boolean applySyncSnapshot(Object snapshot) {
        return store.applyPersistenceSnapshot(snapshot);
    }

    public void attachDatabase(com.javarice.gwds.data.db.Database database) {
        this.database = database;
    }

    public com.javarice.gwds.data.db.Database database() {
        return database;
    }

    /** Empty data store (used by tests). */
    public static Services empty() {
        return new Services(new DataStore());
    }

    /** Demo mode: data store filled with simulated sample records, kept in memory only. */
    public static Services withSampleData() {
        Services s = empty();
        SeedData.load(s);
        return s;
    }

    /** True when changes are saved to MySQL; false in demo mode. */
    public boolean savesToDatabase() {
        return store.isPersistent();
    }
}
