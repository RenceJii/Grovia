package com.javarice.gwds.verify;

import com.javarice.gwds.model.Administrator;
import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.Delivery;
import com.javarice.gwds.model.DeliverySettings;
import com.javarice.gwds.model.DeliveryStatus;
import com.javarice.gwds.model.FulfillmentType;
import com.javarice.gwds.model.MembershipStatus;
import com.javarice.gwds.model.Order;
import com.javarice.gwds.model.OrderStatus;
import com.javarice.gwds.model.Product;
import com.javarice.gwds.model.RestockTransaction;
import com.javarice.gwds.model.ServiceArea;
import com.javarice.gwds.model.Rider;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.model.User;
import com.javarice.gwds.service.DeliveryDraft;
import com.javarice.gwds.service.OrderDraft;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Headless verification of Create, Read, Update and Delete for every module's service
 * layer, including invalid inputs and the business rules from the project document.
 * Run from NetBeans with "Run File" (no JUnit or other library required).
 */
public final class CrudVerification {

    interface Action {
        void run() throws Exception;
    }

    private static int passed;
    private static final List<String> FAILURES = new ArrayList<>();

    private CrudVerification() {
    }

    public static void main(String[] args) {
        section("Service areas", CrudVerification::serviceAreas);
        section("Delivery settings", CrudVerification::settings);
        section("Customers", CrudVerification::customers);
        section("Suppliers", CrudVerification::suppliers);
        section("Administrators", CrudVerification::administrators);
        section("Products", CrudVerification::products);
        section("Orders", CrudVerification::orders);
        section("Deliveries", CrudVerification::deliveries);
        section("Restocks", CrudVerification::restocks);
        section("Sign-in", CrudVerification::signIn);
        section("Roles and permissions", CrudVerification::roles);
        System.out.println();
        System.out.println("SERVICE C.R.U.D. VERIFICATION: " + passed + " passed, " + FAILURES.size() + " failed");
        for (String f : FAILURES) {
            System.out.println("  FAIL: " + f);
        }
        System.exit(FAILURES.isEmpty() ? 0 : 1);
    }

    // ------------------------------------------------------------------ helpers

    private static void section(String name, Action a) {
        System.out.println("== " + name);
        try {
            a.run();
        } catch (Exception e) {
            FAILURES.add(name + ": unexpected " + e);
            e.printStackTrace();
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

    /** The field named by the ValidationException the action throws, or null. */
    private static String fieldOf(Action a) {
        try {
            a.run();
            return null;
        } catch (ValidationException e) {
            return e.getField();
        } catch (Exception e) {
            return null;
        }
    }

    private static void rejects(Action a, String expectedFragment, String what) {
        try {
            a.run();
            check(false, what + " (was accepted)");
        } catch (ValidationException e) {
            check(e.getMessage().toLowerCase().contains(expectedFragment.toLowerCase()),
                    what + " -> \"" + e.getMessage() + "\"");
        } catch (Exception e) {
            check(false, what + " (threw " + e + ")");
        }
    }

    // ------------------------------------------------------------------ sign-in

    private static void signIn() throws Exception {
        Services s = Services.withSampleData();
        rejects(() -> s.auth.signIn("", "admin123"), "username is required", "blank username rejected");
        rejects(() -> s.auth.signIn("admin", ""), "password is required", "blank password rejected");
        rejects(() -> s.auth.signIn("admin", "admin12"), "incorrect", "wrong password rejected");
        rejects(() -> s.auth.signIn("root", "admin123"), "incorrect", "unknown username rejected with the same message");
        check("username".equals(fieldOf(() -> s.auth.signIn("", "admin123")))
                && "password".equals(fieldOf(() -> s.auth.signIn("admin", "")))
                && "password".equals(fieldOf(() -> s.auth.signIn("admin", "wrong"))),
                "sign-in errors name the field to fix (username or password)");
        User signed = s.auth.signIn("admin", "admin123");
        Administrator a = signed instanceof Administrator ? (Administrator) signed : null;
        check(a != null && Administrator.SUPER_ADMIN.equals(a.getAdminLevel()) && s.auth.signedIn() == a,
                "admin / admin123 signs in as the Super Admin");
        check(s.auth.signIn("  ADMIN ", "admin123") != null, "username ignores case and surrounding spaces");
        check(a.login("admin", "admin123") && !a.login("admin", "Admin123"), "User.login() checks the password exactly");
        Administrator other = s.administrators.findAll().stream().filter(x -> x != a).findFirst().orElseThrow();
        check(!other.login("admin", "admin123"), "User.login() is false for an administrator without credentials");
        Administrator edit = new Administrator();
        edit.setFullName(a.getFullName() + " Edited");
        edit.setEmail(a.getEmail());
        edit.setAdminLevel(a.getAdminLevel());
        s.administrators.update(a.getId(), edit);
        check(s.auth.signIn("admin", "admin123") == a, "editing the administrator keeps its sign-in");
        other.setCredentials("jose", "jose-pass");
        s.auth.signIn("jose", "jose-pass");
        check(s.administrators.currentAdministrator() == other, "the administrator who signed in is the one who acts");
        User client = s.auth.signIn("client", "client123");
        User sup = s.auth.signIn("supplier", "supplier123");
        User rider = s.auth.signIn("rider", "rider123");
        check(client instanceof Customer && sup instanceof Supplier && rider instanceof Rider,
                "client, supplier and rider demo sign-ins each open their own role");
        check(s.administrators.currentAdministrator() == a, "when no administrator is signed in, the Super Admin acts");
        s.auth.signOut();
        check(s.auth.signedIn() == null, "sign out clears the session");
        Services t = Services.withSampleData();
        for (int i = 0; i < 4; i++) {
            try {
                t.auth.signIn("admin", "nope");
            } catch (ValidationException ignored) {
                // counting failures
            }
        }
        rejects(() -> t.auth.signIn("admin", "nope"), "too many", "fifth wrong password locks the form");
        rejects(() -> t.auth.signIn("admin", "admin123"), "try again in", "even the right password waits out the lock");
    }

    // ------------------------------------------------------------------ roles and permissions

    private static void roles() throws Exception {
        Services s = Services.withSampleData();
        Customer client = (Customer) s.auth.signIn("client", "client123");
        Supplier ongkin = (Supplier) s.auth.signIn("supplier", "supplier123");
        Rider ben = (Rider) s.auth.signIn("rider", "rider123");
        Customer jenny = customer(s, "Jenny Uy");
        Customer mark = customer(s, "Mark Villarin");
        Product jasmine = product(s, "Jasmine Rice");
        Product flour = product(s, "All-Purpose Flour");
        Product liempo = product(s, "Pork Liempo");

        // client: own orders only, always Pending, cancel only while Pending
        OrderDraft d = draft(jenny, FulfillmentType.PICKUP, null);
        d.setStatus(OrderStatus.PREPARING);
        d.addLine(jasmine, 2);
        Order mine = s.orders.placeForClient(client, d);
        check(mine.getCustomer() == client && mine.getStatus() == OrderStatus.PENDING,
                "Client: an order is always the client's own and starts Pending");
        check(!s.orders.ordersOf(client).isEmpty() && s.orders.ordersOf(client).stream().allMatch(o -> o.getCustomer() == client),
                "Client: My Orders lists only the client's orders");
        Order jennys = s.orders.ordersOf(jenny).get(0);
        rejects(() -> s.orders.cancelOwn(client, jennys.getId()), "not one of your orders", "Client: cannot cancel another client's order");
        s.orders.cancelOwn(client, mine.getId());
        check(mine.getStatus() == OrderStatus.CANCELLED, "Client: cancels own order while Pending");
        Order completed = s.orders.ordersOf(client).stream().filter(o -> o.getStatus() == OrderStatus.COMPLETED).findFirst().orElseThrow();
        rejects(() -> s.orders.cancelOwn(client, completed.getId()), "only while it is pending", "Client: cannot cancel after Pending");
        rejects(() -> s.customers.applyForMembership(client, "DTI permit"), "already a member", "Client: a member cannot apply again");
        s.customers.applyForMembership(mark, "DTI permit CEB-2026-0001");
        check(mark.getMembershipStatus() == com.javarice.gwds.model.MembershipStatus.PENDING, "Client: applies for membership (Pending Verification)");
        rejects(() -> s.customers.applyForMembership(mark, "again"), "already waiting", "Client: one application waits at a time");

        // supplier: own listings only, same pricing rules, prepares orders with its products
        s.products.supplierUpdate(ongkin, flour.getId(), 60, 1150, 1050, "Fresh milling");
        check(flour.getStockQuantity() == 60 && flour.getWholesalePrice() == 1050, "Supplier: updates stock and prices of its own listing");
        rejects(() -> s.products.supplierUpdate(ongkin, liempo.getId(), 10, 400, 350, ""), "not one of your products",
                "Supplier: cannot change another supplier's product");
        rejects(() -> s.products.supplierUpdate(ongkin, flour.getId(), 60, 1000, 1100, ""), "lower than the retail",
                "Supplier: still bound by the pricing rules");
        check(s.products.productsOf(ongkin).stream().allMatch(p -> p.getSupplier() == ongkin), "Supplier: My Products lists only its own products");
        Order jennyDelivery = s.orders.ordersOf(jenny).stream().filter(o -> o.getDelivery() != null
                && o.getStatus() == OrderStatus.PENDING).findFirst().orElseThrow();
        check(s.orders.ordersForSupplier(ongkin).contains(jennyDelivery), "Supplier: sees orders that contain its products");
        OrderDraft other = draft(mark, FulfillmentType.PICKUP, null);
        other.addLine(jasmine, 1);
        Order notTheirs = s.orders.create(other);
        rejects(() -> s.orders.startPreparing(ongkin, notTheirs.getId()), "none of your products",
                "Supplier: cannot prepare an order without its products");

        // rider: assigned deliveries only, and only after the supplier prepares the order
        Delivery jd = jennyDelivery.getDelivery();
        check(jd.getRider() == ben, "Rider: the demo rider has Jenny's delivery assigned");
        rejects(() -> s.deliveries.riderUpdate(ben, jd.getId(), DeliveryStatus.OUT_FOR_DELIVERY), "must prepare it",
                "Rider: cannot go out before the supplier prepares the order");
        s.orders.startPreparing(ongkin, jennyDelivery.getId());
        check(jennyDelivery.getStatus() == OrderStatus.PREPARING, "Supplier: starts preparing (Pending to Preparing)");
        Rider jun = s.riders.findAll().stream().filter(r -> r.getFullName().equals("Jun Alcover")).findFirst().orElseThrow();
        rejects(() -> s.deliveries.riderUpdate(jun, jd.getId(), DeliveryStatus.OUT_FOR_DELIVERY), "not assigned to you",
                "Rider: cannot update another rider's delivery");
        s.deliveries.riderUpdate(ben, jd.getId(), DeliveryStatus.OUT_FOR_DELIVERY);
        check(jd.getStatus() == DeliveryStatus.OUT_FOR_DELIVERY && jennyDelivery.getStatus() == OrderStatus.OUT_FOR_DELIVERY,
                "Rider: takes the delivery out and the order follows");
        rejects(() -> s.deliveries.riderUpdate(ben, jd.getId(), DeliveryStatus.OUT_FOR_DELIVERY), "cannot be marked",
                "Rider: cannot skip or repeat a step");
        s.deliveries.riderUpdate(ben, jd.getId(), DeliveryStatus.DELIVERED);
        check(jd.getStatus() == DeliveryStatus.DELIVERED && jennyDelivery.getStatus() == OrderStatus.DELIVERED,
                "Rider: marks the delivery Delivered");
        check(s.deliveries.assignedTo(ben).stream().allMatch(x -> x.getRider() == ben), "Rider: My Deliveries lists only assigned deliveries");
        rejects(() -> s.riders.delete(ben.getId()), "deactivate", "Admin: a rider with deliveries cannot be deleted");
    }

    private static ServiceArea area(Services s, String name) {
        return s.areas.findAll().stream().filter(a -> a.getBarangay().equals(name)).findFirst().orElseThrow();
    }

    private static Product product(Services s, String name) {
        return s.products.findAll().stream().filter(p -> p.getName().equals(name)).findFirst().orElseThrow();
    }

    private static Customer customer(Services s, String name) {
        return s.customers.findAll().stream().filter(c -> c.getFullName().equals(name)).findFirst().orElseThrow();
    }

    private static Supplier supplier(Services s, String name) {
        return s.suppliers.findAll().stream().filter(x -> x.getCompanyName().equals(name)).findFirst().orElseThrow();
    }

    // ------------------------------------------------------------------ modules

    private static void serviceAreas() throws Exception {
        Services s = Services.withSampleData();
        int before = s.areas.findAll().size();
        ServiceArea a = new ServiceArea();
        a.setBarangay("Basak San Nicolas");
        a.setDistrict(ServiceArea.DISTRICTS[1]);
        a.setDistanceKm(3.7);
        ServiceArea created = s.areas.create(a);
        check(s.areas.findAll().size() == before + 1, "create adds a barangay to the collection");
        check(s.areas.findById(created.getId()).isPresent(), "read finds the new barangay by id");
        ServiceArea upd = new ServiceArea();
        upd.setBarangay("Basak San Nicolas");
        upd.setDistrict(ServiceArea.DISTRICTS[1]);
        upd.setDistanceKm(4.2);
        upd.setActive(false);
        s.areas.update(created.getId(), upd);
        check(s.areas.findById(created.getId()).get().getDistanceKm() == 4.2 && !created.isActive(), "update changes distance and status");
        s.areas.delete(created.getId());
        check(s.areas.findById(created.getId()).isEmpty() && s.areas.findAll().size() == before, "delete removes the barangay");
        ServiceArea bad = new ServiceArea();
        bad.setBarangay("");
        bad.setDistanceKm(2);
        rejects(() -> s.areas.create(bad), "required", "blank barangay name rejected");
        ServiceArea dup = new ServiceArea();
        dup.setBarangay("lahug");
        dup.setDistanceKm(2);
        rejects(() -> s.areas.create(dup), "already", "duplicate barangay rejected");
        ServiceArea far = new ServiceArea();
        far.setBarangay("Nowhere");
        far.setDistanceKm(150);
        rejects(() -> s.areas.create(far), "between", "distance over 100 km rejected");
        rejects(() -> s.areas.delete(area(s, "Lahug").getId()), "used by", "delete of barangay in use is blocked");
    }

    private static void settings() throws Exception {
        Services s = Services.withSampleData();
        s.settings.update(new DeliverySettings(60, 10, 18, 25));
        DeliverySettings d = s.settings.get();
        check(d.getBaseFee() == 60 && d.getMaxDistanceKm() == 18, "settings update is stored");
        rejects(() -> s.settings.update(new DeliverySettings(60, 10, 0, 25)), "between", "max distance 0 rejected");
        rejects(() -> s.settings.update(new DeliverySettings(-1, 10, 10, 25)), "between", "negative base fee rejected");
    }

    private static Customer newCustomer(Services s, String name, String email) {
        Customer c = new Customer();
        c.setFullName(name);
        c.setEmail(email);
        c.setContactNumber("0917 888 1234");
        c.setBarangay(area(s, "Apas"));
        c.setDeliveryAddress("3 Salinas Drive");
        c.setMembershipStatus(MembershipStatus.NONE);
        return c;
    }

    private static void customers() throws Exception {
        Services s = Services.withSampleData();
        int before = s.customers.findAll().size();
        Customer c = s.customers.create(newCustomer(s, "Test Buyer", "test.buyer@shop.ph"));
        check(s.customers.findAll().size() == before + 1, "create adds a customer");
        check(c.getContactNumber().equals("09178881234"), "contact number normalized (spaces removed)");
        check(s.customers.findById(c.getId()).get().getFullName().equals("Test Buyer"), "read returns the stored customer");
        Customer upd = newCustomer(s, "Test Buyer Updated", "test.buyer@shop.ph");
        upd.setBusinessName("Updated Store");
        s.customers.update(c.getId(), upd);
        check(c.getFullName().equals("Test Buyer Updated") && c.getBusinessName().equals("Updated Store"), "update changes name and business");
        s.customers.delete(c.getId());
        check(s.customers.findById(c.getId()).isEmpty() && s.customers.findAll().size() == before, "delete removes the customer");

        rejects(() -> s.customers.create(newCustomer(s, "", "x@y.ph")), "required", "blank name rejected");
        rejects(() -> s.customers.create(newCustomer(s, "Bad Mail", "not-an-email")), "not valid", "invalid e-mail rejected");
        rejects(() -> s.customers.create(newCustomer(s, "Dup Mail", "philippe@polancosstore.ph")), "already registered", "duplicate e-mail rejected");
        Customer badPhone = newCustomer(s, "Bad Phone", "bad.phone@x.ph");
        badPhone.setContactNumber("12345");
        rejects(() -> s.customers.create(badPhone), "mobile", "invalid phone rejected");
        Customer noArea = newCustomer(s, "No Area", "no.area@x.ph");
        noArea.setBarangay(null);
        rejects(() -> s.customers.create(noArea), "barangay", "missing barangay rejected");
        Customer noDocs = newCustomer(s, "No Docs", "no.docs@x.ph");
        noDocs.setMembershipStatus(MembershipStatus.PENDING);
        rejects(() -> s.customers.create(noDocs), "documents", "membership without documents rejected");
        rejects(() -> s.customers.update(999, newCustomer(s, "Ghost", "ghost@x.ph")), "no longer exists", "update of missing id rejected");
        rejects(() -> s.customers.delete(customer(s, "Philippe Polancos").getId()), "order", "delete of customer with orders blocked");

        // membership workflow (use case 1)
        Customer applicant = s.customers.create(newCustomer(s, "Applicant", "applicant@x.ph"));
        s.customers.applyMembership(applicant.getId(), "DTI permit 2026-1");
        check(applicant.getMembershipStatus() == MembershipStatus.PENDING, "apply sets Pending Verification");
        Administrator admin = s.administrators.currentAdministrator();
        s.customers.approveMembership(applicant.getId(), admin);
        check(applicant.isMember() && applicant.getMembershipReviewedBy().equals(admin.getFullName()), "admin approval grants membership");
        rejects(() -> s.customers.approveMembership(applicant.getId(), admin), "pending", "approving a non-pending application rejected");
    }

    private static Supplier newSupplier(String company, String email) {
        Supplier x = new Supplier();
        x.setCompanyName(company);
        x.setFullName("Contact Person");
        x.setEmail(email);
        x.setContactNumber("0322223333");
        x.setAddress("Subangdaku, Cebu City");
        x.setCategory(Supplier.CATEGORIES[2]);
        x.setProductsOffered("Fresh fish and shellfish");
        x.setServiceArea("Cebu City, Mandaue City");
        return x;
    }

    private static void suppliers() throws Exception {
        Services s = Services.withSampleData();
        check(s.suppliers.findAll().size() == 17, "17 Cebu suppliers from the supplier list are loaded");
        check(s.suppliers.findAll().stream().allMatch(x -> CrudVerification.class.getResource("/com/javarice/gwds/logos/" + x.getLogo()) != null),
                "every supplier logo is bundled as a resource");
        check(supplier(s, "FruitWorld Cebu").getContactNumber().equals("+63322562398")
                && supplier(s, "Laderas-Tenchavez Meat Supply").getAlternateNumber().equals("0325121051"),
                "landline and alternate numbers normalized");
        check(s.products.findAll().stream().map(p -> p.getSupplier()).distinct().count() == 17, "every supplier has at least one product");
        int before = s.suppliers.findAll().size();
        Supplier x = s.suppliers.create(newSupplier("Test Wholesale Inc.", "test@wholesale.ph"));
        check(s.suppliers.findAll().size() == before + 1 && !x.isVerified(), "create adds an unverified supplier");
        s.suppliers.verify(x.getId(), s.administrators.currentAdministrator());
        check(x.isVerified(), "administrator verifies supplier");
        Supplier upd = newSupplier("Test Wholesale Corp.", "test@wholesale.ph");
        upd.setVerified(true);
        s.suppliers.update(x.getId(), upd);
        check(s.suppliers.findById(x.getId()).get().getCompanyName().equals("Test Wholesale Corp."), "update renames supplier");
        s.suppliers.delete(x.getId());
        check(s.suppliers.findById(x.getId()).isEmpty(), "delete removes supplier");
        rejects(() -> s.suppliers.create(newSupplier("", "a@b.ph")), "required", "blank company rejected");
        rejects(() -> s.suppliers.create(newSupplier("atlas milling", "a@b.ph")), "already exists", "duplicate company rejected");
        rejects(() -> s.suppliers.delete(supplier(s, "Atlas Milling").getId()), "products", "delete of supplier with products blocked");
    }

    private static void administrators() throws Exception {
        Services s = Services.withSampleData();
        check(s.administrators.findAll().stream().anyMatch(a -> a.getFullName().equals("Philippe Polancos")
                && a.getAdminLevel().equals(Administrator.MANAGER)), "Philippe Polancos is an Operations Manager");
        check(s.administrators.findAll().stream().anyMatch(a -> a.getFullName().equals("Wjencel James V. Tupas")
                && a.getAdminLevel().equals(Administrator.CUSTOMER_SERVICE)), "Wjencel James V. Tupas is Customer Service");
        Administrator a = new Administrator();
        a.setFullName("New Staff");
        a.setEmail("new.staff@grovia.ph");
        a.setAdminLevel(Administrator.STAFF);
        int before = s.administrators.findAll().size();
        s.administrators.create(a);
        check(s.administrators.findAll().size() == before + 1, "create adds administrator");
        Administrator upd = new Administrator();
        upd.setFullName("New Manager");
        upd.setEmail("new.staff@grovia.ph");
        upd.setAdminLevel(Administrator.MANAGER);
        s.administrators.update(a.getId(), upd);
        check(a.getAdminLevel().equals(Administrator.MANAGER), "update changes admin level");
        s.administrators.delete(a.getId());
        check(s.administrators.findById(a.getId()).isEmpty(), "delete removes administrator");
        Administrator sup = s.administrators.currentAdministrator();
        rejects(() -> s.administrators.delete(sup.getId()), "super admin", "deleting the only Super Admin blocked");
        Administrator bad = new Administrator();
        bad.setFullName("Bad");
        bad.setEmail("bad");
        rejects(() -> s.administrators.create(bad), "not valid", "invalid admin e-mail rejected");
    }

    private static Product newProduct(Services s, String name, double retail, double wholesale, int minQty) {
        Product p = new Product();
        p.setName(name);
        p.setCategory("Rice");
        p.setUnit("sack (25 kg)");
        p.setSupplier(supplier(s, "Atlas Milling"));
        p.setRetailPrice(retail);
        p.setWholesalePrice(wholesale);
        p.setWholesaleMinQty(minQty);
        p.setStockQuantity(50);
        p.setReorderLevel(10);
        p.setMemberDiscountPercent(5);
        return p;
    }

    private static void products() throws Exception {
        Services s = Services.withSampleData();
        int before = s.products.findAll().size();
        Product p = s.products.create(newProduct(s, "Test Red Rice", 1500, 1400, 10));
        check(s.products.findAll().size() == before + 1, "create adds product");
        check(p.getSupplier().getCompanyName().equals("Atlas Milling"), "product linked to its supplier");
        Product upd = newProduct(s, "Test Red Rice", 1550, 1420, 8);
        upd.setStockQuantity(70);
        s.products.update(p.getId(), upd);
        check(p.getRetailPrice() == 1550 && p.getStockQuantity() == 70, "update changes price and stock availability");
        s.products.updatePricing(p.getId(), 1600, 1450, 12, 4, s.administrators.currentAdministrator());
        check(p.getWholesaleMinQty() == 12 && p.getMemberDiscountPercent() == 4, "pricing tier update stored");
        // pricing rules
        check(p.calculateUnitPrice(11, false) == 1600, "below threshold uses retail price");
        check(p.calculateUnitPrice(12, false) == 1450, "at threshold uses wholesale price");
        check(p.calculateUnitPrice(12, true) == 1392, "member discount applies on top for members only");
        s.products.delete(p.getId());
        check(s.products.findById(p.getId()).isEmpty(), "delete removes product");
        rejects(() -> s.products.create(newProduct(s, "Bad", 100, 120, 10)), "lower", "wholesale >= retail rejected");
        rejects(() -> s.products.create(newProduct(s, "Bad", 100, 90, 1)), "between", "wholesale minimum qty below 2 rejected");
        Product noSup = newProduct(s, "No Supplier", 100, 90, 5);
        noSup.setSupplier(null);
        rejects(() -> s.products.create(noSup), "supplier", "missing supplier rejected");
        rejects(() -> s.products.create(newProduct(s, "Dinorado Rice", 100, 90, 5)), "already lists", "duplicate product per supplier rejected");
        rejects(() -> s.products.delete(product(s, "Dinorado Rice").getId()), "order", "delete of product with sales history blocked");
    }

    private static OrderDraft draft(Customer c, FulfillmentType f, ServiceArea a) {
        OrderDraft d = new OrderDraft();
        d.setCustomer(c);
        d.setFulfillment(f);
        d.setArea(a);
        d.setAddress(c.getDeliveryAddress());
        d.setStatus(OrderStatus.PENDING);
        return d;
    }

    private static void orders() throws Exception {
        Services s = Services.withSampleData();
        Product jasmine = product(s, "Jasmine Rice");
        Product onion = product(s, "Red Onion");
        Customer member = customer(s, "Philippe Polancos");
        Customer nonMember = customer(s, "Mark Villarin");
        int stockJ = jasmine.getStockQuantity();
        int stockO = onion.getStockQuantity();
        int beforeOrders = s.orders.findAll().size();
        int beforeDeliveries = s.deliveries.findAll().size();

        OrderDraft d = draft(member, FulfillmentType.DELIVERY, area(s, "Guadalupe"));
        d.addLine(jasmine, 10);
        d.addLine(onion, 5);
        Order o = s.orders.create(d);
        check(s.orders.findAll().size() == beforeOrders + 1, "create adds order");
        check(jasmine.getStockQuantity() == stockJ - 10 && onion.getStockQuantity() == stockO - 5, "inventory deducted on order");
        check(o.getDelivery() != null && s.deliveries.findAll().size() == beforeDeliveries + 1, "delivery record created with order");
        check(o.getItems().get(0).getAppliedUnitPrice() == jasmine.calculateUnitPrice(10, true), "wholesale + member price applied");
        // fee: 50 + 12 * 3.4 = 90.80, member 20% off = 72.64
        check(Math.abs(o.getDelivery().getDeliveryFee() - 72.64) < 0.001, "distance-based fee with member discount = 72.64");
        check(Math.abs(o.getTotalAmount() - (o.getSubtotal() + 72.64)) < 0.001, "total = subtotal + delivery fee");
        check("Member".equals(o.getCustomerTag()), "member order tagged Member");

        OrderDraft nd = draft(nonMember, FulfillmentType.DELIVERY, area(s, "Tisa"));
        nd.addLine(jasmine, 2);
        Order no = s.orders.create(nd);
        check("Non-member".equals(no.getCustomerTag()), "non-member purchase tagged Non-member");
        check(no.getItems().get(0).getAppliedUnitPrice() == jasmine.getRetailPrice(), "non-member below threshold pays retail");
        check(no.getDelivery().getMemberDiscountAmount() == 0, "non-member gets no delivery discount");

        // invalid inputs
        int stockNow = jasmine.getStockQuantity();
        OrderDraft tooMuch = draft(member, FulfillmentType.PICKUP, null);
        tooMuch.addLine(jasmine, stockNow + 1);
        rejects(() -> s.orders.create(tooMuch), "insufficient stock", "order exceeding stock rejected");
        check(jasmine.getStockQuantity() == stockNow, "rejected order leaves stock unchanged");
        OrderDraft far = draft(member, FulfillmentType.DELIVERY, area(s, "Adlaon"));
        far.addLine(onion, 1);
        rejects(() -> s.orders.create(far), "beyond", "delivery beyond distance limit rejected");
        OrderDraft inactive = draft(member, FulfillmentType.DELIVERY, area(s, "Budlaan"));
        inactive.addLine(onion, 1);
        rejects(() -> s.orders.create(inactive), "not in the active service area", "inactive barangay rejected");
        OrderDraft empty = draft(member, FulfillmentType.PICKUP, null);
        rejects(() -> s.orders.create(empty), "at least one product", "empty cart rejected");
        OrderDraft unverified = draft(member, FulfillmentType.PICKUP, null);
        unverified.addLine(product(s, "Whole Dressed Chicken"), 1);
        rejects(() -> s.orders.create(unverified), "unverified", "product of unverified supplier rejected");
        OrderDraft noCustomer = draft(member, FulfillmentType.PICKUP, null);
        noCustomer.setCustomer(null);
        noCustomer.addLine(onion, 1);
        rejects(() -> s.orders.create(noCustomer), "customer", "order without customer rejected");

        // update
        OrderDraft ud = OrderDraft.from(o);
        ud.getLines().put(jasmine, 4);
        s.orders.update(o.getId(), ud);
        check(jasmine.getStockQuantity() == stockNow + 6, "reducing quantity returns the difference to stock");
        check(o.getItems().get(0).getAppliedUnitPrice() == jasmine.getRetailPrice() * 0.97, "re-priced to retail + member after edit");
        s.orders.advanceStatus(o.getId());
        check(o.getStatus() == OrderStatus.PREPARING, "advance: Pending -> Preparing");
        rejects(() -> s.orders.advanceStatus(o.getId()), "dispatch details",
                "advance to Out for Delivery needs dispatch details on the delivery");
        check(o.getStatus() == OrderStatus.PREPARING && o.getDelivery().getStatus() == DeliveryStatus.PENDING,
                "refused advance leaves order and delivery unchanged");
        o.getDelivery().setDispatchDetails("Rider: Test  |  Motorcycle ABC-123");
        s.orders.advanceStatus(o.getId());
        check(o.getStatus() == OrderStatus.OUT_FOR_DELIVERY && o.getDelivery().getStatus() == DeliveryStatus.OUT_FOR_DELIVERY,
                "advance: Preparing -> Out for Delivery (delivery synced)");
        OrderDraft locked = OrderDraft.from(o);
        locked.getLines().put(onion, 9);
        rejects(() -> s.orders.update(o.getId(), locked), "only be changed", "items locked after dispatch");
        rejects(() -> s.orders.delete(o.getId()), "out for delivery", "delete of in-transit order blocked");

        // cancel & delete
        int sJ = jasmine.getStockQuantity();
        s.orders.cancel(no.getId());
        check(no.getStatus() == OrderStatus.CANCELLED && jasmine.getStockQuantity() == sJ + 2, "cancel returns items to stock");
        check(no.getDelivery().getStatus() == DeliveryStatus.FAILED, "cancelled order's delivery marked Failed / Returned");
        OrderDraft p = draft(nonMember, FulfillmentType.PICKUP, null);
        p.addLine(onion, 3);
        Order pickup = s.orders.create(p);
        int sO = onion.getStockQuantity();
        rejects(() -> {
            OrderDraft bad = OrderDraft.from(pickup);
            bad.setStatus(OrderStatus.OUT_FOR_DELIVERY);
            s.orders.update(pickup.getId(), bad);
        }, "pickup", "pickup order cannot be Out for Delivery");
        s.orders.delete(pickup.getId());
        check(s.orders.findById(pickup.getId()).isEmpty() && onion.getStockQuantity() == sO + 3, "delete pending order restores stock");
        int dCount = s.deliveries.findAll().size();
        s.orders.delete(no.getId());
        check(s.deliveries.findAll().size() == dCount - 1, "deleting an order also deletes its delivery record");
    }

    private static void deliveries() throws Exception {
        Services s = Services.withSampleData();
        Customer mark = customer(s, "Mark Villarin");
        Order pickup = s.orders.findAll().stream()
                .filter(o -> o.getCustomer() == mark && o.getFulfillment() == FulfillmentType.PICKUP).findFirst().orElseThrow();
        double before = pickup.getTotalAmount();
        int count = s.deliveries.findAll().size();
        DeliveryDraft d = new DeliveryDraft();
        d.setOrder(pickup);
        d.setArea(area(s, "Tisa"));
        d.setAddress("7 Katipunan St.");
        Delivery del = s.deliveries.create(d);
        check(s.deliveries.findAll().size() == count + 1 && pickup.getDelivery() == del, "create schedules delivery for pickup order");
        check(pickup.getFulfillment() == FulfillmentType.DELIVERY, "order fulfillment switched to Delivery");
        // 50 + 12*4.8 = 107.60 (non-member)
        check(Math.abs(pickup.getTotalAmount() - (before + 107.60)) < 0.001, "order total includes the new delivery fee 107.60");
        rejects(() -> s.deliveries.create(d), "already has", "second delivery for same order rejected");

        DeliveryDraft ood = DeliveryDraft.from(del);
        ood.setStatus(DeliveryStatus.OUT_FOR_DELIVERY);
        rejects(() -> s.deliveries.update(del.getId(), ood), "dispatch details", "Out for Delivery requires dispatch details");
        ood.setDispatchDetails("Rider: Test  |  Motorcycle ABC-123");
        s.deliveries.update(del.getId(), ood);
        check(pickup.getStatus() == OrderStatus.OUT_FOR_DELIVERY, "delivery Out for Delivery updates order status");
        rejects(() -> s.deliveries.delete(del.getId()), "out for delivery", "delete of in-transit delivery blocked");
        DeliveryDraft far = DeliveryDraft.from(del);
        far.setArea(area(s, "Bonbon"));
        rejects(() -> s.deliveries.update(del.getId(), far), "beyond", "rerouting beyond distance limit rejected");
        s.deliveries.updateStatus(del.getId(), DeliveryStatus.DELIVERED);
        check(pickup.getStatus() == OrderStatus.DELIVERED, "delivery Delivered updates order status");
        double withFee = pickup.getTotalAmount();
        s.deliveries.delete(del.getId());
        check(s.deliveries.findById(del.getId()).isEmpty() && pickup.getDelivery() == null, "delete removes delivery");
        check(Math.abs(pickup.getTotalAmount() - (withFee - 107.60)) < 0.001 && pickup.getFulfillment() == FulfillmentType.PICKUP,
                "order reverts to pickup and fee removed from total");
        DeliveryDraft none = new DeliveryDraft();
        rejects(() -> s.deliveries.create(none), "order", "delivery without order rejected");
    }

    private static void restocks() throws Exception {
        Services s = Services.withSampleData();
        Product brown = product(s, "Brown Rice");
        int stock = brown.getStockQuantity();
        RestockTransaction r = new RestockTransaction();
        r.setProduct(brown);
        r.setQuantityAdded(40);
        r.setUnitCost(330);
        r.setRestockDate(LocalDate.now());
        int before = s.restocks.findAll().size();
        s.restocks.create(r);
        check(s.restocks.findAll().size() == before + 1 && brown.getStockQuantity() == stock + 40, "create records restock and adds stock");
        check(r.getRestockCost() == 13200 && r.getSupplier() == brown.getSupplier(), "restock cost computed and supplier linked");
        RestockTransaction upd = new RestockTransaction();
        upd.setQuantityAdded(25);
        upd.setUnitCost(330);
        upd.setRestockDate(LocalDate.now());
        s.restocks.update(r.getId(), upd);
        check(brown.getStockQuantity() == stock + 25 && r.getRestockCost() == 8250, "update adjusts stock by the difference");
        s.restocks.delete(r.getId());
        check(s.restocks.findById(r.getId()).isEmpty() && brown.getStockQuantity() == stock, "delete reverses the stock");
        RestockTransaction future = new RestockTransaction();
        future.setProduct(brown);
        future.setQuantityAdded(1);
        future.setUnitCost(1);
        future.setRestockDate(LocalDate.now().plusDays(3));
        rejects(() -> s.restocks.create(future), "future", "future restock date rejected");
        RestockTransaction zero = new RestockTransaction();
        zero.setProduct(brown);
        zero.setQuantityAdded(0);
        zero.setUnitCost(1);
        rejects(() -> s.restocks.create(zero), "between", "zero quantity rejected");
        RestockTransaction noProduct = new RestockTransaction();
        noProduct.setQuantityAdded(5);
        noProduct.setUnitCost(5);
        rejects(() -> s.restocks.create(noProduct), "product", "restock without product rejected");
        // a restock whose units were already sold cannot be deleted
        Product dinorado = product(s, "Dinorado Rice");
        RestockTransaction seeded = s.restocks.findAll().stream().filter(x -> x.getProduct() == dinorado).findFirst().orElseThrow();
        dinorado.setStockQuantity(10);
        rejects(() -> s.restocks.delete(seeded.getId()), "cannot delete", "delete blocked when restocked units were sold");
    }
}
