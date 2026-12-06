package com.javarice.gwds.verify;

import com.javarice.gwds.data.DataStore;
import com.javarice.gwds.data.db.Database;
import com.javarice.gwds.data.db.DatabaseConfig;
import com.javarice.gwds.data.db.MySqlServer;
import com.javarice.gwds.data.db.Persistence;
import com.javarice.gwds.model.Administrator;
import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.DeliverySettings;
import com.javarice.gwds.model.FulfillmentType;
import com.javarice.gwds.model.MembershipStatus;
import com.javarice.gwds.model.Order;
import com.javarice.gwds.model.OrderStatus;
import com.javarice.gwds.model.Product;
import com.javarice.gwds.model.RestockTransaction;
import com.javarice.gwds.model.ServiceArea;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.model.User;
import com.javarice.gwds.service.AuthService;
import com.javarice.gwds.service.OrderDraft;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Verifies the MySQL persistence layer against a real server, in its own database
 * {@code grovia_test} (dropped and recreated, never the app's {@code grovia} database).
 * Starts XAMPP's MySQL when it is off, like the app does. Run: needs mysql-connector-j on the
 * classpath. Exit code 0 when everything passes.
 */
public final class DatabaseVerification {

    private static final String TEST_DB = "grovia_test";
    private static int passed;
    private static final List<String> FAILURES = new ArrayList<>();
    private static Database db;

    private interface Action {
        void run() throws Exception;
    }

    private DatabaseVerification() {
    }

    public static void main(String[] args) throws Exception {
        db = new Database(DatabaseConfig.load().withDatabaseName(TEST_DB));
        section("MySQL server", DatabaseVerification::server);
        if (FAILURES.isEmpty()) {
            section("Schema migration", DatabaseVerification::schema);
            section("Constraints in the database", DatabaseVerification::constraints);
            section("Seeding and loading", DatabaseVerification::seedAndReload);
            section("Every change is saved", DatabaseVerification::changesAreSaved);
            section("Failures roll back memory and database", DatabaseVerification::rollbacks);
            section("Passwords", DatabaseVerification::passwords);
        }
        try {
            db.dropDatabase();
        } catch (SQLException e) {
            System.out.println("  (could not drop " + TEST_DB + ": " + e.getMessage() + ")");
        }
        System.out.println();
        System.out.println("DATABASE VERIFICATION: " + passed + " passed, " + FAILURES.size() + " failed");
        FAILURES.forEach(f -> System.out.println("  FAILED: " + f));
        System.exit(FAILURES.isEmpty() ? 0 : 1);
    }

    // ------------------------------------------------------------------ server and schema

    private static void server() throws Exception {
        SQLException down = db.probe();
        if (down != null) {
            System.out.println("  MySQL is off; starting XAMPP's MySQL as the app would…");
            check(MySqlServer.isInstalled(db.config()), "XAMPP's MySQL is installed at " + db.config().xamppHome);
            String problem = MySqlServer.startAndWait(db);
            check(problem == null, "the app's auto-start brought MySQL up" + (problem == null ? "" : ": " + problem));
        } else {
            check(true, "MySQL answers at " + db.config().host + ":" + db.config().port);
        }
    }

    private static void schema() throws Exception {
        db.dropDatabase();
        check(db.prepare() == 4, "a new database is migrated to schema version 4");
        check(db.prepare() == 4, "preparing again changes nothing (migrations run once)");
        try (Connection c = db.connect()) {
            check(count(c, "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE()") == 16,
                    "16 tables: 15 for the data plus schema_version");
            check(count(c, "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE()"
                    + " AND (engine <> 'InnoDB' OR table_collation <> 'utf8mb4_unicode_ci')") == 0,
                    "every table is InnoDB with utf8mb4_unicode_ci");
            long fks = count(c, "SELECT COUNT(*) FROM information_schema.referential_constraints"
                    + " WHERE constraint_schema = DATABASE()");
            check(fks == 19, "19 foreign keys (found " + fks + ")");
            check(count(c, "SELECT COUNT(*) FROM information_schema.referential_constraints"
                    + " WHERE constraint_schema = DATABASE() AND table_name = 'issue_reports'") == 2,
                    "issue_reports links its reporter and responder to users");
            check(count(c, "SELECT COUNT(*) FROM information_schema.table_constraints WHERE table_schema = DATABASE()"
                    + " AND constraint_type = 'CHECK'") >= 25, "at least 25 CHECK constraints");
            check(text(c, "SELECT @@SESSION.sql_mode").contains("STRICT_ALL_TABLES"), "the app's connections run in strict mode");
        }
    }

    /** The database itself refuses bad data, even typed straight into phpMyAdmin. */
    private static void constraints() throws Exception {
        try (Connection c = db.connect(); Statement st = c.createStatement()) {
            c.setAutoCommit(false);
            st.execute("INSERT INTO service_areas (area_id, barangay, district, distance_km) VALUES (900, 'Testville', 'North District', 5.00)");
            st.execute("INSERT INTO users (user_id, role, full_name, email) VALUES (900, 'SUPPLIER', '', NULL)");
            st.execute("INSERT INTO suppliers (user_id, company_name, category, products_offered, service_area, contact_number)"
                    + " VALUES (900, 'Test Co', 'Meat', 'pork', 'Cebu', '09171234567')");
            refused(st, "INSERT INTO products (supplier_id, name, category, unit, retail_price, wholesale_price, wholesale_min_qty)"
                    + " VALUES (900, 'Bad', 'Meat', 'kg', 100.00, 100.00, 5)", "wholesale price not below retail");
            refused(st, "INSERT INTO products (supplier_id, name, category, unit, retail_price, wholesale_price, wholesale_min_qty)"
                    + " VALUES (999, 'Orphan', 'Meat', 'kg', 100.00, 90.00, 5)", "product of a supplier that does not exist");
            refused(st, "INSERT INTO customers (user_id, contact_number, delivery_address, service_area_id, registered_on)"
                    + " VALUES (900, '09171234567', 'x', 900, CURDATE())", "customers row for a SUPPLIER user (subtypes are exclusive)");
            refused(st, "INSERT INTO service_areas (barangay, district, distance_km) VALUES ('Testville', 'North District', 3.00)",
                    "a second barangay with the same name");
            refused(st, "INSERT INTO service_areas (barangay, district, distance_km) VALUES ('" + "x".repeat(61) + "', 'North District', 3.00)",
                    "a barangay name over 60 characters (strict mode, no silent cut)");
            refused(st, "INSERT INTO service_areas (barangay, district, distance_km) VALUES ('Far', 'North District', 150.00)",
                    "a distance over 100 km");
            refused(st, "INSERT INTO users (role, full_name, username, password_hash) VALUES ('RIDER', 'X', 'x', NULL)",
                    "a username without a password hash");
            refused(st, "INSERT INTO delivery_settings (settings_id, base_fee, rate_per_km, max_distance_km, member_delivery_discount_percent)"
                    + " VALUES (2, 50, 12, 20, 20)", "a second delivery-settings row");
            c.rollback();
        }
    }

    // ------------------------------------------------------------------ data round trips

    private static void seedAndReload() throws Exception {
        db.dropDatabase();
        db.prepare();
        Services app = open();
        check(app.savesToDatabase(), "the services save to the database");
        try (Connection c = db.connect()) {
            check(count(c, "SELECT COUNT(*) FROM users") == app.store.allUsers().size(), "every user is a users row ("
                    + app.store.allUsers().size() + ")");
            check(count(c, "SELECT COUNT(*) FROM products") == app.products.findAll().size(), "every product is saved ("
                    + app.products.findAll().size() + ")");
            check(count(c, "SELECT COUNT(*) FROM orders") == app.orders.findAll().size(), "every order is saved");
            long items = app.orders.findAll().stream().mapToLong(o -> o.getItems().size()).sum();
            check(count(c, "SELECT COUNT(*) FROM order_items") == items, "every order line is saved (" + items + ")");
            check(count(c, "SELECT COUNT(*) FROM deliveries") == app.deliveries.findAll().size(), "every delivery is saved");
            check(count(c, "SELECT COUNT(*) FROM restock_transactions") == app.restocks.findAll().size(), "every restock is saved");
            check(count(c, "SELECT COUNT(*) FROM service_areas") == app.areas.findAll().size(), "every barangay is saved");
            check(count(c, "SELECT COUNT(*) FROM delivery_settings") == 1, "the fee settings are one row");
        }
        Services reloaded = open();
        check(Persistence.sameRecords(app.store, reloaded.store),
                "reloading gives back every record field for field (prices, fees, dates, links)");
        check(reloaded.orders.findAll().stream().allMatch(o -> o.getDelivery() == null
                        || o.getDelivery().getOrder() == o),
                "order and delivery link back to each other after loading");
        Order withItems = reloaded.orders.findAll().stream().filter(o -> !o.getItems().isEmpty()).findFirst().orElseThrow();
        check(withItems.getItems().get(0).getProduct() == reloaded.products.findById(
                withItems.getItems().get(0).getProduct().getId()).orElseThrow(),
                "loaded order lines point at the loaded product objects");
        int highestUserId = reloaded.store.allUsers().stream().mapToInt(User::getId).max().orElse(0);
        Customer added = reloaded.customers.create(customer("New Buyer", "new.buyer@example.com",
                reloaded.customers.findAll().get(0).getBarangay()));
        check(added.getId() == highestUserId + 1, "a new user id continues after the loaded ones (one user sequence)");
    }

    private static void changesAreSaved() throws Exception {
        db.dropDatabase();
        db.prepare();
        Services app = open();
        Administrator admin = app.administrators.findAll().get(0);

        Supplier sup = app.suppliers.findAll().stream().filter(Supplier::isVerified).findFirst().orElseThrow();
        Product p = new Product();
        p.setName("DB Test Rice");
        p.setCategory("Rice");
        p.setUnit("sack (25 kg)");
        p.setRetailPrice(1450.005); // rounded to cents before saving
        p.setWholesalePrice(1380);
        p.setWholesaleMinQty(5);
        p.setStockQuantity(40);
        p.setSupplier(sup);
        Product made = app.products.create(p);
        check(made.getRetailPrice() == 1450.01, "a price is rounded to cents before it is checked and saved");
        Services again = open();
        Product loaded = again.products.findById(made.getId()).orElseThrow();
        check(loaded.getName().equals("DB Test Rice") && loaded.getRetailPrice() == 1450.01
                && loaded.getSupplier().getId() == sup.getId(), "CREATE: a new product is in the database");

        made.setName("ignored"); // changes outside a service call are not saved by themselves
        Product draft = copy(again.products.findById(made.getId()).orElseThrow());
        draft.setName("DB Test Rice Premium");
        draft.setStockQuantity(55);
        app.products.update(made.getId(), draft);
        loaded = open().products.findById(made.getId()).orElseThrow();
        check(loaded.getName().equals("DB Test Rice Premium") && loaded.getStockQuantity() == 55,
                "UPDATE: the edited product is in the database");

        // an order: stock, order, lines and delivery all in one transaction
        Customer client = app.customers.findAll().stream().filter(c -> c.getUsername().equals(AuthService.DEMO_CLIENT))
                .findFirst().orElseThrow();
        int stockBefore = app.products.findById(made.getId()).orElseThrow().getStockQuantity();
        OrderDraft d = new OrderDraft();
        d.setCustomer(client);
        d.setFulfillment(FulfillmentType.DELIVERY);
        d.setArea(client.getBarangay());
        d.setAddress(client.getDeliveryAddress());
        d.setStatus(OrderStatus.PENDING);
        d.addLine(made, 6);
        Order order = app.orders.placeForClient(client, d);
        Services after = open();
        Order savedOrder = after.orders.findById(order.getId()).orElseThrow();
        check(savedOrder.getItems().size() == 1 && savedOrder.getItems().get(0).getQuantity() == 6
                && savedOrder.getDelivery() != null && savedOrder.getTotalAmount() == order.getTotalAmount(),
                "a placed order is saved with its line, delivery and total");
        check(after.products.findById(made.getId()).orElseThrow().getStockQuantity() == stockBefore - 6,
                "the stock it took is saved too");

        app.orders.cancelOwn(client, order.getId());
        after = open();
        check(after.orders.findById(order.getId()).orElseThrow().getStatus() == OrderStatus.CANCELLED
                        && after.products.findById(made.getId()).orElseThrow().getStockQuantity() == stockBefore,
                "cancelling is saved and the stock comes back");

        RestockTransaction r = new RestockTransaction();
        r.setProduct(made);
        r.setQuantityAdded(10);
        r.setUnitCost(1200);
        r.setRestockDate(LocalDate.now());
        app.restocks.create(r);
        check(open().products.findById(made.getId()).orElseThrow().getStockQuantity() == stockBefore + 10,
                "a restock and its stock increase are saved");

        DeliverySettings s = app.settings.get();
        s.setBaseFee(55);
        app.settings.update(s);
        check(open().settings.get().getBaseFee() == 55, "fee settings are saved");

        Customer applicant = app.customers.findAll().stream()
                .filter(c -> c.getMembershipStatus() == MembershipStatus.NONE).findFirst().orElseThrow();
        app.customers.applyMembership(applicant.getId(), "DTI permit no. 123");
        app.customers.approveMembership(applicant.getId(), admin);
        Customer member = open().customers.findById(applicant.getId()).orElseThrow();
        check(member.isMember() && member.getMembershipReviewedBy().equals(admin.getFullName()),
                "a membership approval is saved with its reviewer");

        app.orders.delete(order.getId());
        try (Connection c = db.connect()) {
            check(count(c, "SELECT COUNT(*) FROM orders WHERE order_id = " + order.getId()) == 0
                            && count(c, "SELECT COUNT(*) FROM order_items WHERE order_id = " + order.getId()) == 0
                            && count(c, "SELECT COUNT(*) FROM deliveries WHERE order_id = " + order.getId()) == 0,
                    "DELETE: the order, its lines and its delivery are gone from the database");
        }
        check(Persistence.sameRecords(app.store, open().store), "after all of that, memory and database still match");
    }

    private static void rollbacks() throws Exception {
        db.dropDatabase();
        db.prepare();
        Services app = open();
        int areasBefore = app.areas.findAll().size();

        // a barangay added straight in the database, unknown to the running app
        try (Connection c = db.connect(); Statement st = c.createStatement()) {
            st.execute("INSERT INTO service_areas (barangay, district, distance_km) VALUES ('Zz Test Barangay', 'North District', 18.00)");
        }
        // 1st try: that row took the id the app was about to use
        try {
            app.areas.create(area("Zz Test Barangay"));
            check(false, "an id taken outside Grovia is reported (was accepted)");
        } catch (ValidationException e) {
            check(e.getMessage().contains("save again") && e.getMessage().contains("Nothing was saved"),
                    "an id taken outside Grovia is reported -> \"" + e.getMessage() + "\"");
        }
        check(app.areas.findAll().size() == areasBefore && app.areas.findAll().stream().noneMatch(x -> x.getBarangay().equals("Zz Test Barangay")),
                "the failed create is undone in memory too");
        // 2nd try: the id is fine now, but the name is taken in the database
        try {
            app.areas.create(area("Zz Test Barangay"));
            check(false, "a database UNIQUE violation is reported (was accepted)");
        } catch (ValidationException e) {
            check(e.getMessage().contains("already used") && e.getMessage().contains("Nothing was saved"),
                    "a database UNIQUE violation becomes a clear message -> \"" + e.getMessage() + "\"");
        }
        // 3rd try with another name: saved
        ServiceArea ok = app.areas.create(area("Zz Other Barangay"));
        try (Connection c = db.connect()) {
            check(count(c, "SELECT COUNT(*) FROM service_areas WHERE area_id = " + ok.getId()
                    + " AND barangay = 'Zz Other Barangay'") == 1, "after the clash, the next save works");
        }

        // a product deleted in phpMyAdmin while the app was open
        Product victim = app.products.findAll().stream()
                .filter(p -> app.orders.findAll().stream().noneMatch(o -> o.getItems().stream().anyMatch(i -> i.getProduct() == p))
                        && app.restocks.findAll().stream().noneMatch(r -> r.getProduct() == p))
                .findFirst().orElseThrow();
        try (Connection c = db.connect(); Statement st = c.createStatement()) {
            st.execute("DELETE FROM products WHERE product_id = " + victim.getId());
        }
        Product draft = copy(victim);
        draft.setStockQuantity(victim.getStockQuantity() + 1);
        int stock = victim.getStockQuantity();
        try {
            app.products.update(victim.getId(), draft);
            check(false, "an update of a row deleted outside Grovia is reported (was accepted)");
        } catch (ValidationException e) {
            check(e.getMessage().contains("outside") || e.getMessage().contains("directly in the database"),
                    "an update of a row deleted outside Grovia is reported -> \"" + e.getMessage() + "\"");
        }
        check(victim.getStockQuantity() == stock, "the failed update is undone in memory, on the same object");

        // a validation failure after a change in memory leaves nothing behind either
        int ordersBefore = app.orders.findAll().size();
        Customer c0 = app.customers.findAll().get(0);
        OrderDraft d = new OrderDraft();
        d.setCustomer(c0);
        d.setFulfillment(FulfillmentType.PICKUP);
        d.setStatus(OrderStatus.PENDING);
        d.addLine(app.products.findAll().get(0), 999_999);
        try {
            app.orders.create(d);
            check(false, "an order beyond the stock is refused (was accepted)");
        } catch (ValidationException e) {
            check(app.orders.findAll().size() == ordersBefore, "a refused order leaves no order behind -> \"" + e.getMessage() + "\"");
        }
    }

    private static void passwords() throws Exception {
        Services app = open();
        try (Connection c = db.connect()) {
            String hash = text(c, "SELECT password_hash FROM users WHERE username = '" + AuthService.DEMO_USERNAME + "'");
            check(hash.startsWith("pbkdf2_sha256$600000$") && !hash.contains(AuthService.DEMO_PASSWORD),
                    "passwords are stored as salted PBKDF2 hashes, never as text");
            String other = text(c, "SELECT password_hash FROM users WHERE username = '" + AuthService.DEMO_CLIENT + "'");
            check(!hash.split("\\$")[2].equals(other.split("\\$")[2]), "every password has its own salt");
            check(count(c, "SELECT COUNT(*) FROM users WHERE username IS NOT NULL") == 4, "the four demo accounts can sign in");
        }
        String[][] accounts = {
            {AuthService.DEMO_USERNAME, AuthService.DEMO_PASSWORD}, {AuthService.DEMO_CLIENT, AuthService.DEMO_CLIENT_PASSWORD},
            {AuthService.DEMO_SUPPLIER, AuthService.DEMO_SUPPLIER_PASSWORD}, {AuthService.DEMO_RIDER, AuthService.DEMO_RIDER_PASSWORD}};
        for (String[] acc : accounts) {
            check(app.auth.signIn(acc[0], acc[1]) != null, "after loading from MySQL, " + acc[0] + " signs in");
            app.auth.signOut();
        }
        try {
            app.auth.signIn(AuthService.DEMO_USERNAME, "wrong");
            check(false, "a wrong password is refused (was accepted)");
        } catch (ValidationException e) {
            check(true, "a wrong password is refused");
        }
    }

    // ------------------------------------------------------------------ helpers

    /** Opens the test database the way the app does: load, attach, seed when empty. */
    private static Services open() throws SQLException, ValidationException {
        Persistence p = new Persistence(db);
        DataStore store = new DataStore();
        Services s = new Services(store);
        boolean fresh = p.isEmpty();
        p.load(store);
        store.attach(p);
        if (fresh) {
            s.seedSampleData();
        } else {
            p.commit(store);
        }
        return s;
    }

    private static ServiceArea area(String barangay) {
        ServiceArea a = new ServiceArea();
        a.setBarangay(barangay);
        a.setDistrict(ServiceArea.DISTRICTS[0]);
        a.setDistanceKm(17.5);
        return a;
    }

    private static Customer customer(String name, String email, ServiceArea area) {
        Customer c = new Customer();
        c.setFullName(name);
        c.setEmail(email);
        c.setContactNumber("09171234567");
        c.setDeliveryAddress("1 Test St.");
        c.setBarangay(area);
        return c;
    }

    private static Product copy(Product p) {
        Product d = new Product();
        d.setName(p.getName());
        d.setCategory(p.getCategory());
        d.setUnit(p.getUnit());
        d.setDescription(p.getDescription());
        d.setRetailPrice(p.getRetailPrice());
        d.setWholesalePrice(p.getWholesalePrice());
        d.setWholesaleMinQty(p.getWholesaleMinQty());
        d.setStockQuantity(p.getStockQuantity());
        d.setReorderLevel(p.getReorderLevel());
        d.setMemberDiscountPercent(p.getMemberDiscountPercent());
        d.setSupplier(p.getSupplier());
        return d;
    }

    private static void refused(Statement st, String sql, String what) {
        try {
            st.execute(sql);
            check(false, "the database refuses " + what + " (was accepted)");
        } catch (SQLException e) {
            check(true, "the database refuses " + what + " -> " + e.getErrorCode() + " " + e.getMessage());
        }
    }

    private static long count(Connection c, String sql) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private static String text(Connection c, String sql) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getString(1);
        }
    }

    private static void section(String name, Action a) {
        System.out.println("== " + name);
        try {
            a.run();
        } catch (Exception e) {
            FAILURES.add(name + ": unexpected " + e);
            e.printStackTrace(System.out);
        }
    }

    private static void check(boolean cond, String what) {
        if (cond) {
            passed++;
            System.out.println("  ok   " + what);
        } else {
            FAILURES.add(what);
            System.out.println("  FAIL " + what);
        }
    }
}
