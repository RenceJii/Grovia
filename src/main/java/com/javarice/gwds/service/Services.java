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
    public final AuthService auth;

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
        this.auth = new AuthService(store, administrators, customers, suppliers, riders);
        this.products.setCurrentUserProvider(this.auth::signedIn);
        this.restocks.setCurrentUserProvider(this.auth::signedIn);
        this.orders.setCurrentUserProvider(this.auth::signedIn);
        this.deliveries.setCurrentUserProvider(this.auth::signedIn);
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

    /** Loads the sample records as one transaction: in database mode, all are saved or none. */
    public void seedSampleData() throws ValidationException {
        Tx.run(store, () -> {
            SeedData.load(this);
            return null;
        });
    }

    /** True when changes are saved to MySQL; false in demo mode. */
    public boolean savesToDatabase() {
        return store.isPersistent();
    }
}
