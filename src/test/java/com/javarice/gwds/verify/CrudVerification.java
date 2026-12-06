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
        section("Handoff RBAC & new features", CrudVerification::handoffFeatures);
        section("Strict RBAC isolation & concurrency", CrudVerification::rbacAndConcurrency);
        section("Role-scoped chat", CrudVerification::roleScopedChat);
        section("Issue reports and account oversight", CrudVerification::reportsAndAccounts);
        section("Option A lifecycle & financial integrity", CrudVerification::optionAIntegrity);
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

    // ------------------------------------------------------------------ reports and accounts

    private static void reportsAndAccounts() throws Exception {
        Services s = Services.withSampleData();
        Customer client = (Customer) s.auth.signIn("client", "client123");
        Supplier sup = (Supplier) s.auth.signIn("supplier", "supplier123");
        Rider rider = (Rider) s.auth.signIn("rider", "rider123");
        Administrator admin = (Administrator) s.auth.signIn("admin", "admin123");
        s.auth.signOut();
        int before = s.reports.findAll().size();

        // filing
        rejects(() -> s.reports.submit(client, "Order problem", " ", "details"), "subject", "report without subject rejected");
        rejects(() -> s.reports.submit(client, "Order problem", "Subject", ""), "description", "report without description rejected");
        rejects(() -> s.reports.submit(client, "Made-up", "Subject", "details"), "category", "unknown category rejected");
        rejects(() -> s.reports.submit(admin, "Other", "Subject", "details"), "only clients, suppliers and riders",
                "administrator cannot file a report");
        com.javarice.gwds.model.IssueReport fromClient = s.reports.submit(client, "Order problem", "Wrong total", "The total was off.");
        com.javarice.gwds.model.IssueReport fromSupplier = s.reports.submit(sup, "Account", "Logo upload", "Logo does not save.");
        com.javarice.gwds.model.IssueReport fromRider = s.reports.submit(rider, "Delivery problem", "Map pin", "Pin is in the sea.");
        check(fromClient.getStatus() == com.javarice.gwds.model.ReportStatus.OPEN && !fromClient.hasFeedback(),
                "new report starts Open with no feedback");
        check(s.reports.findAll().size() == before + 3, "admin sees reports from clients, suppliers and riders");
        check(s.reports.reportsOf(client).contains(fromClient) && !s.reports.reportsOf(client).contains(fromSupplier)
                && !s.reports.reportsOf(client).contains(fromRider), "a reporter sees only their own reports");

        // feedback
        rejects(() -> s.reports.respond(client, fromClient.getId(), "fixed", com.javarice.gwds.model.ReportStatus.RESOLVED),
                "only administrators", "client cannot reply to a report");
        rejects(() -> s.reports.respond(admin, fromClient.getId(), " ", com.javarice.gwds.model.ReportStatus.RESOLVED),
                "feedback", "blank feedback rejected");
        s.reports.respond(admin, fromClient.getId(), "We corrected the total.", com.javarice.gwds.model.ReportStatus.RESOLVED);
        check(fromClient.getStatus() == com.javarice.gwds.model.ReportStatus.RESOLVED
                && "We corrected the total.".equals(s.reports.reportsOf(client).get(0).getFeedback())
                && fromClient.getRespondedBy() == admin && fromClient.getRespondedAt() != null,
                "admin feedback and status reach the reporter");

        // accounts and password reset
        check(s.auth.allAccounts().containsAll(List.of(client, sup, rider, admin)), "admin sees every account");
        rejects(() -> s.auth.resetPassword(client, rider.getId(), "newpass1"), "only administrators", "client cannot reset passwords");
        rejects(() -> s.auth.resetPassword(admin, rider.getId(), "123"), "at least 6", "short temporary password rejected");
        s.auth.resetPassword(admin, rider.getId(), "rider-new1");
        rejects(() -> s.auth.signIn("rider", "rider123"), "incorrect", "old password stops working after reset");
        check(s.auth.signIn("rider", "rider-new1") == rider, "user signs in with the temporary password");
        Administrator staff = s.administrators.findAll().stream()
                .filter(a -> !Administrator.SUPER_ADMIN.equals(a.getAdminLevel())).findFirst().orElseThrow();
        staff.setCredentials("staff", "staff-pass1");
        s.auth.signIn("staff", "staff-pass1");
        rejects(() -> s.auth.resetPassword(staff, admin.getId(), "takeover1"), "only a super admin",
                "non-Super Admin cannot reset an administrator's password");
        check(s.auth.signIn("admin", "admin123") == admin, "administrator's password unchanged after the refused reset");
        s.auth.signOut();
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
        s.auth.signOut();
        s.customers.applyForMembership(mark, "DTI permit CEB-2026-0001");
        check(mark.getMembershipStatus() == com.javarice.gwds.model.MembershipStatus.PENDING, "Client: applies for membership (Pending Verification)");
        rejects(() -> s.customers.applyForMembership(mark, "again"), "already waiting", "Client: one application waits at a time");

        // supplier: own listings only, same pricing rules, prepares orders with its products
        Supplier ongkin = (Supplier) s.auth.signIn("supplier", "supplier123");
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
        s.auth.signOut();
        OrderDraft other = draft(mark, FulfillmentType.PICKUP, null);
        other.addLine(jasmine, 1);
        Order notTheirs = s.orders.create(other);
        s.auth.signIn("supplier", "supplier123");
        rejects(() -> s.orders.startPreparing(ongkin, notTheirs.getId()), "none of your products",
                "Supplier: cannot prepare an order without its products");

        // rider: assigned deliveries only, and only after the supplier prepares the order
        Delivery jd = jennyDelivery.getDelivery();
        Rider ben = (Rider) s.auth.signIn("rider", "rider123");
        check(jd.getRider() == ben, "Rider: the demo rider has Jenny's delivery assigned");
        rejects(() -> s.deliveries.riderUpdate(ben, jd.getId(), DeliveryStatus.OUT_FOR_DELIVERY), "must prepare it",
                "Rider: cannot go out before the supplier prepares the order");
        s.auth.signIn("supplier", "supplier123");
        s.orders.startPreparing(ongkin, jennyDelivery.getId());
        check(jennyDelivery.getStatus() == OrderStatus.PREPARING, "Supplier: starts preparing (Pending to Preparing)");
        s.auth.signIn("rider", "rider123");
        Rider jun = s.riders.findAll().stream().filter(r -> r.getFullName().equals("Jun Alcover")).findFirst().orElseThrow();
        rejects(() -> s.deliveries.riderUpdate(jun, jd.getId(), DeliveryStatus.OUT_FOR_DELIVERY), "assigned to you",
                "Rider: cannot update another rider's delivery");
        s.deliveries.riderUpdate(ben, jd.getId(), DeliveryStatus.OUT_FOR_DELIVERY);
        check(jd.getStatus() == DeliveryStatus.OUT_FOR_DELIVERY && jennyDelivery.getStatus() == OrderStatus.OUT_FOR_DELIVERY,
                "Rider: takes the delivery out and the order follows");
        rejects(() -> s.deliveries.riderUpdate(ben, jd.getId(), DeliveryStatus.OUT_FOR_DELIVERY), "cannot be marked",
                "Rider: cannot skip or repeat a step");
        s.deliveries.riderUpdate(ben, jd.getId(), DeliveryStatus.DELIVERED);
        check(jd.getStatus() == DeliveryStatus.DELIVERED && jennyDelivery.getStatus() == OrderStatus.COMPLETED,
                "Rider: marks the delivery Delivered and order goes directly to Completed");
        check(s.deliveries.assignedTo(ben).stream().allMatch(x -> x.getRider() == ben), "Rider: My Deliveries lists only assigned deliveries");
        s.auth.signIn("admin", "admin123");
        rejects(() -> s.riders.delete(ben.getId()), "deactivate", "Admin: a rider with deliveries cannot be deleted");
        s.auth.signOut();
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
        s.products.updatePricing(p.getId(), 1600, 1450, 12, 4, p.getSupplier());
        check(p.getWholesaleMinQty() == 12 && p.getMemberDiscountPercent() == 4, "supplier pricing tier update stored");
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
        check(pickup.getStatus() == OrderStatus.COMPLETED, "delivery Delivered moves order directly to Completed");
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

    private static void handoffFeatures() throws Exception {
        Services s = Services.withSampleData();

        // 1. Strict RBAC: Admin blocked from product & restock management
        s.auth.signIn("admin", "admin123");
        Supplier atlas = supplier(s, "Atlas Milling");
        Product adminAttempt = newProduct(s, "Admin Illegal Rice", 1500, 1400, 10);
        rejects(() -> s.products.create(adminAttempt), "administrators cannot", "Admin blocked from creating products");
        Product dinorado = product(s, "Dinorado Rice");
        rejects(() -> s.products.update(dinorado.getId(), adminAttempt), "administrators cannot", "Admin blocked from updating products");
        rejects(() -> s.products.delete(dinorado.getId()), "administrators cannot", "Admin blocked from deleting products");
        RestockTransaction adminRestock = new RestockTransaction();
        adminRestock.setProduct(dinorado);
        adminRestock.setQuantityAdded(5);
        adminRestock.setUnitCost(1000);
        rejects(() -> s.restocks.create(adminRestock), "administrators cannot", "Admin blocked from recording restocks");

        // Admin oversees orders and deliveries but cannot change them
        Order seededOrder = s.orders.findAll().stream().filter(o -> o.getDelivery() != null).findFirst().orElseThrow();
        Delivery seededDelivery = seededOrder.getDelivery();
        OrderStatus statusBefore = seededOrder.getStatus();
        rejects(() -> s.orders.create(OrderDraft.from(seededOrder)), "administrators cannot", "Admin blocked from placing orders");
        rejects(() -> s.orders.update(seededOrder.getId(), OrderDraft.from(seededOrder)), "administrators cannot", "Admin blocked from editing orders");
        rejects(() -> s.orders.advanceStatus(seededOrder.getId()), "administrators cannot", "Admin blocked from advancing orders");
        rejects(() -> s.orders.cancel(seededOrder.getId()), "administrators cannot", "Admin blocked from cancelling orders");
        rejects(() -> s.orders.delete(seededOrder.getId()), "administrators cannot", "Admin blocked from deleting orders");
        rejects(() -> s.deliveries.update(seededDelivery.getId(), DeliveryDraft.from(seededDelivery)), "administrators cannot",
                "Admin blocked from editing deliveries");
        rejects(() -> s.deliveries.updateStatus(seededDelivery.getId(), DeliveryStatus.DELIVERED), "administrators cannot",
                "Admin blocked from changing delivery status");
        rejects(() -> s.deliveries.delete(seededDelivery.getId()), "administrators cannot", "Admin blocked from deleting deliveries");
        check(seededOrder.getStatus() == statusBefore && s.orders.findById(seededOrder.getId()).isPresent()
                && s.deliveries.findById(seededDelivery.getId()).isPresent(), "Blocked admin attempts leave orders and deliveries unchanged");
        check(!s.orders.findAll().isEmpty() && !s.deliveries.findAll().isEmpty(), "Admin can still read every order and delivery");
        s.auth.signOut();

        // 2. Role-specific signup & optional Gmail linking
        Customer badGmail = newCustomer(s, "Bad Gmail", "bad.gmail@shop.ph");
        badGmail.setStoreName("Bad Store");
        badGmail.setGmailAddress("not@yahoo.com");
        rejects(() -> s.auth.registerClient(badGmail, "badgmail", "secret123"), "@gmail.com", "non-Gmail rejected in gmailAddress");

        Customer newClient = newCustomer(s, "Signup Client", "signup.client@shop.ph");
        newClient.setStoreName("Signup Sari-Sari");
        newClient.setMembershipTier(com.javarice.gwds.model.MembershipTier.GOLD);
        newClient.setGmailAddress("Signup.Client@gmail.com");
        Customer regClient = s.auth.registerClient(newClient, "signupclient", "secret123");
        check("Signup Sari-Sari".equals(regClient.getStoreName())
                && regClient.getMembershipTier() == com.javarice.gwds.model.MembershipTier.GOLD
                && "signup.client@gmail.com".equals(regClient.getGmailAddress()),
                "Client signup saves storeName, membershipTier, and normalized gmailAddress");

        Supplier newSup = newSupplier("Signup Wholesale Co", "signup.sup@wholesale.ph");
        newSup.setBusinessPermitTin("TIN-987-654-321");
        newSup.setWarehouseAddress("Mandaue Warehouse Hub");
        newSup.setGmailAddress("sup.hub@gmail.com");
        Supplier regSup = s.auth.registerSupplier(newSup, "signupsup", "secret123");
        check("TIN-987-654-321".equals(regSup.getBusinessPermitTin())
                && "Mandaue Warehouse Hub".equals(regSup.getWarehouseAddress())
                && "sup.hub@gmail.com".equals(regSup.getGmailAddress()),
                "Supplier signup saves companyName, businessPermitTin, warehouseAddress, and gmailAddress");

        Rider newRider = new Rider();
        newRider.setFullName("Signup Rider");
        newRider.setEmail("signup.rider@grovia.ph");
        newRider.setContactNumber("09171239999");
        newRider.setVehicleType("Van");
        newRider.setPlateNumber("CEB-9999");
        Rider regRider = s.auth.registerRider(newRider, "signuprider", "secret123");
        check("Van".equals(regRider.getVehicleType()) && "CEB-9999".equals(regRider.getPlateNumber())
                && regRider.getStatus() == com.javarice.gwds.model.RiderStatus.ACTIVE,
                "Rider signup saves vehicleType, plateNumber, and starts ACTIVE");

        // 3. Supplier exclusive product CRUD, register/deregister, financials, Direct Purchase, Rider assignment
        s.auth.signIn("supplier", "supplier123");
        Supplier ongkin = (Supplier) s.auth.signedIn();
        Product createdBySup = s.products.supplierCreate(ongkin, newProduct(s, "Supplier Exclusive Sugar", 120, 100, 10));
        check(createdBySup.getSupplier() == ongkin && createdBySup.isRegistered(), "Supplier creates and registers product");
        s.products.supplierSetRegistered(ongkin, createdBySup.getId(), false);
        check(!s.products.findOrderable().contains(createdBySup), "Deregistered item hidden from findOrderable()");
        s.products.supplierSetRegistered(ongkin, createdBySup.getId(), true);
        check(s.products.findOrderable().contains(createdBySup), "Re-registered item appears in findOrderable()");
        s.products.supplierDelete(ongkin, createdBySup.getId());
        check(s.products.findById(createdBySup.getId()).isEmpty(), "Supplier deletes unused product");

        // Supplier Financial Dashboard (Revenue - Expenses = Net Income)
        com.javarice.gwds.model.SupplierExpense exp = new com.javarice.gwds.model.SupplierExpense();
        exp.setCategory("Packaging");
        exp.setDescription("Sacks and tape");
        exp.setAmount(500.00);
        exp.setExpenseDate(LocalDate.now());
        s.expenses.create(ongkin, exp);
        var finMonth = s.expenses.financialSummary(ongkin, com.javarice.gwds.service.SupplierExpenseService.Period.MONTH, LocalDate.now());
        check(finMonth.operationalExpenses() >= 500.00
                && Math.abs(finMonth.netIncome() - (finMonth.grossRevenue() - finMonth.totalExpenses())) < 0.01,
                "Supplier Financial Dashboard computes Revenue, Expenses, and Net Income");

        // Direct Purchase + Supplier -> Rider assignment
        Product flour = product(s, "All-Purpose Flour");
        s.auth.signIn("signupclient", "secret123");
        OrderDraft dpDraft = draft(regClient, FulfillmentType.DELIVERY, area(s, "Guadalupe"));
        dpDraft.addLine(flour, 2);
        Order dpOrder = s.orders.placeForClient(regClient, dpDraft);
        s.auth.signIn("supplier", "supplier123");
        s.orders.markDirectPurchase(ongkin, dpOrder.getId());
        check(dpOrder.getStatus() == OrderStatus.DIRECT_PURCHASE && dpOrder.getFulfillment() == FulfillmentType.PICKUP
                && dpOrder.getDelivery() == null, "Direct Purchase sets status without requiring a rider");
        s.orders.completeDirectPurchase(ongkin, dpOrder.getId());
        check(dpOrder.getStatus() == OrderStatus.COMPLETED, "Direct Purchase completes cleanly");

        s.auth.signIn("signupclient", "secret123");
        OrderDraft delDraft = draft(regClient, FulfillmentType.DELIVERY, area(s, "Guadalupe"));
        delDraft.addLine(flour, 2);
        Order delOrder = s.orders.placeForClient(regClient, delDraft);
        Rider juan = s.riders.findAll().stream().filter(r -> r.getFullName().equals("Juan")).findFirst().orElseThrow();
        s.auth.signIn("supplier", "supplier123");
        rejects(() -> s.deliveries.assignRider(ongkin, delOrder.getDelivery().getId(), juan), "inactive",
                "Supplier cannot assign an inactive rider on Sick Leave");
        s.deliveries.assignRider(ongkin, delOrder.getDelivery().getId(), regRider);
        check(delOrder.getDelivery().getRider() == regRider, "Supplier -> Rider assignment assigns active rider");

        // 4. Rider status dropdown + statusUpdatedAt
        s.auth.signIn("signuprider", "secret123");
        rejects(() -> s.riders.updateStatus(regRider, com.javarice.gwds.model.RiderStatus.OFF_DUTY), "unfinished deliveries",
                "Rider with open delivery blocked from going Off-Duty");
        Rider rico = s.riders.findAll().stream().filter(r -> r.getFullName().equals("Rico Ybañez")).findFirst().orElseThrow();
        s.auth.signOut();
        java.time.LocalDateTime ricoBefore = rico.getStatusUpdatedAt();
        Thread.sleep(15);
        s.riders.updateStatus(rico, com.javarice.gwds.model.RiderStatus.LEAVE);
        check(rico.getStatus() == com.javarice.gwds.model.RiderStatus.LEAVE
                && !rico.getStatusUpdatedAt().isBefore(ricoBefore),
                "Rider status dropdown updates status and statusUpdatedAt");

        // 5. Client consecutiveCancellations tracking + Admin warning notice
        s.auth.signIn("signupclient", "secret123");
        int startCancels = regClient.getConsecutiveCancellations();
        for (int i = 0; i < 3; i++) {
            OrderDraft cd = draft(regClient, FulfillmentType.PICKUP, null);
            cd.addLine(flour, 1);
            Order co = s.orders.placeForClient(regClient, cd);
            s.orders.cancelOwn(regClient, co.getId());
        }
        check(regClient.getConsecutiveCancellations() == startCancels + 3 && regClient.isFlaggedForCancellations(),
                "3 consecutive cancellations increment counter and flag client");
        check(s.customers.flaggedForCancellations().contains(regClient), "Admin flaggedForCancellations() includes abusive client");
        Administrator admin = (Administrator) s.auth.signIn("admin", "admin123");
        s.customers.sendWarningNotice(regClient.getId(), admin, "Please avoid cancelling orders repeatedly.");
        check("Please avoid cancelling orders repeatedly.".equals(regClient.getWarningNotice())
                && regClient.getWarningSentAt() != null, "Admin warning notice saved on flagged client");

        // Reset consecutiveCancellations to 0 on completed order
        s.auth.signIn("signupclient", "secret123");
        OrderDraft resetDraft = draft(regClient, FulfillmentType.PICKUP, null);
        resetDraft.addLine(flour, 1);
        Order resetOrder = s.orders.placeForClient(regClient, resetDraft);
        s.auth.signIn("supplier", "supplier123");
        s.orders.markDirectPurchase(ongkin, resetOrder.getId());
        s.orders.completeDirectPurchase(ongkin, resetOrder.getId());
        check(regClient.getConsecutiveCancellations() == 0, "Completed order resets consecutiveCancellations to 0");
        s.auth.signOut();
    }

    private static void rbacAndConcurrency() throws Exception {
        Services s = Services.withSampleData();
        Supplier atlas = supplier(s, "Atlas Milling");
        Product jasmine = product(s, "Jasmine Rice");
        Product flour = product(s, "All-Purpose Flour");
        Administrator admin = s.administrators.findAll().get(0);
        Rider ben = s.riders.findAll().stream().filter(r -> r.getFullName().equals("Ben Tumulak")).findFirst().orElseThrow();
        Delivery benDelivery = s.deliveries.assignedTo(ben).get(0);

        // Signed-in Client cannot invoke Supplier or Admin mutations
        Customer client = (Customer) s.auth.signIn("client", "client123");
        rejects(() -> s.products.create(newProduct(s, "Hack Rice", 100, 90, 5)), "only suppliers",
                "RBAC: Client blocked from ProductService.create");
        rejects(() -> s.products.supplierCreate(atlas, newProduct(s, "Hack Rice 2", 100, 90, 5)), "only suppliers",
                "RBAC: Client blocked from ProductService.supplierCreate");
        rejects(() -> s.products.update(jasmine.getId(), newProduct(s, "Jasmine Rice", 100, 90, 5)), "only suppliers",
                "RBAC: Client blocked from ProductService.update");
        rejects(() -> s.products.delete(jasmine.getId()), "only suppliers",
                "RBAC: Client blocked from ProductService.delete");
        rejects(() -> s.settings.update(new DeliverySettings(1, 1, 50, 90)), "only administrators",
                "RBAC: Client blocked from SettingsService.update");
        rejects(() -> s.suppliers.verify(atlas.getId(), admin), "only administrators",
                "RBAC: Client blocked from SupplierService.verify (spoofing admin arg)");
        rejects(() -> s.customers.sendWarningNotice(client.getId(), admin, "x"), "only administrators",
                "RBAC: Client blocked from CustomerService.sendWarningNotice");
        rejects(() -> s.deliveries.riderUpdate(ben, benDelivery.getId(), DeliveryStatus.DELIVERED), "only riders",
                "RBAC: Client blocked from DeliveryService.riderUpdate");
        rejects(() -> s.orders.advanceStatus(benDelivery.getOrder().getId()), "suppliers",
                "RBAC: Client blocked from OrderService.advanceStatus");

        // Signed-in Rider cannot invoke Client, Supplier, or Admin mutations
        s.auth.signIn("rider", "rider123");
        rejects(() -> s.orders.placeForClient(client, draft(client, FulfillmentType.PICKUP, null)), "only client",
                "RBAC: Rider blocked from OrderService.placeForClient");
        rejects(() -> s.orders.advanceStatus(benDelivery.getOrder().getId()), "riders cannot",
                "RBAC: Rider blocked from OrderService.advanceStatus");
        rejects(() -> s.products.create(newProduct(s, "Rider Hack", 100, 90, 5)), "only suppliers",
                "RBAC: Rider blocked from ProductService.create");
        rejects(() -> s.areas.delete(area(s, "Lahug").getId()), "only administrators",
                "RBAC: Rider blocked from ServiceAreaService.delete");

        // Multi-supplier order cannot be converted to Direct Purchase pickup by a single supplier
        s.auth.signIn("client", "client123");
        OrderDraft mixed = draft(client, FulfillmentType.DELIVERY, area(s, "Guadalupe"));
        mixed.addLine(jasmine, 1); // Atlas Milling
        mixed.addLine(flour, 1);   // Ong Kin King
        Order mixedOrder = s.orders.placeForClient(client, mixed);
        Supplier ongkin = (Supplier) s.auth.signIn("supplier", "supplier123");
        rejects(() -> s.orders.markDirectPurchase(ongkin, mixedOrder.getId()), "multi-supplier",
                "Business rule: single supplier cannot switch a multi-supplier delivery order to Direct Purchase");

        // Tier upgrade keeps existing tier intact until Admin approves
        s.auth.signIn("client", "client123");
        com.javarice.gwds.model.MembershipTier tierBefore = client.getMembershipTier();
        s.customers.applyForMembership(client, com.javarice.gwds.model.MembershipTier.GOLD, "Upgrade docs 2026");
        check(client.getMembershipTier() == tierBefore && client.getMembershipStatus() == MembershipStatus.PENDING,
                "Membership upgrade preserves current tier until Admin approves");
        s.auth.signIn("admin", "admin123");
        s.customers.approveMembership(client.getId(), admin);
        check(client.getMembershipTier() == com.javarice.gwds.model.MembershipTier.GOLD && client.isMember(),
                "Admin approval activates requested GOLD membership tier");

        // Weak password rejected
        s.auth.signOut();
        Customer weak = newCustomer(s, "Weak Pass", "weak.pass@shop.ph");
        weak.setStoreName("Weak Store");
        rejects(() -> s.auth.registerClient(weak, "weakuser", "123456"), "weak or predictable",
                "Security: common weak password (123456) rejected");

        // Strict session blocks unauthenticated mutations
        Services strictSvc = Services.withSampleData();
        strictSvc.enableStrictSession();
        rejects(() -> strictSvc.settings.update(new DeliverySettings(10, 5, 20, 10)), "sign in",
                "Security: strict session rejects unauthenticated SettingsService mutation");

        // Concurrency race test: two clients buying the last unit simultaneously
        Services raceSvc = Services.withSampleData();
        Product scarce = product(raceSvc, "All-Purpose Flour");
        Customer buyerA = customer(raceSvc, "Philippe Polancos");
        Customer buyerB = customer(raceSvc, "Jenny Uy");
        raceSvc.auth.signIn("supplier", "supplier123");
        raceSvc.products.supplierUpdate((Supplier) raceSvc.auth.signedIn(), scarce.getId(), 1, 1150, 1050, "Last unit");
        raceSvc.auth.signOut();

        java.util.concurrent.CountDownLatch ready = new java.util.concurrent.CountDownLatch(2);
        java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.atomic.AtomicInteger successes = new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.atomic.AtomicInteger rejections = new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        for (Customer b : new Customer[]{buyerA, buyerB}) {
            pool.submit(() -> {
                OrderDraft raceDraft = draft(b, FulfillmentType.PICKUP, null);
                raceDraft.addLine(scarce, 1);
                ready.countDown();
                try {
                    start.await();
                    raceSvc.orders.create(raceDraft);
                    successes.incrementAndGet();
                } catch (ValidationException ex) {
                    if (ex.getMessage().toLowerCase().contains("insufficient stock")) {
                        rejections.incrementAndGet();
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            });
        }
        ready.await();
        start.countDown();
        pool.shutdown();
        pool.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS);
        check(successes.get() == 1 && rejections.get() == 1 && scarce.getStockQuantity() == 0,
                "Concurrency: 2 threads racing for last stock unit -> 1 succeeds, 1 rejected, stock = 0");
    }

    private static void roleScopedChat() throws Exception {
        Services s = Services.withSampleData();
        Administrator admin = s.administrators.findAll().get(0);
        Supplier supplier = supplier(s, "Ong Kin King Baking and Kitchen Depot");
        Supplier otherSupplier = supplier(s, "Atlas Milling");
        Customer client = customer(s, "Philippe Polancos");
        Customer otherClient = customer(s, "Jenny Uy");
        Rider rider = s.riders.findAll().stream().filter(r -> r.getFullName().equals("Ben Tumulak")).findFirst().orElseThrow();
        Rider otherRider = s.riders.findAll().stream().filter(r -> r.getFullName().equals("Jun Alcover")).findFirst().orElseThrow();

        // Allowed pairs
        var mSupAdmin = s.chat.send(supplier, admin, "Issue with rice delivery truck delay.");
        check(mSupAdmin.getId() > 0 && s.chat.conversation(admin, supplier).stream().anyMatch(m -> m.getId() == mSupAdmin.getId()),
                "Chat: Supplier <-> Admin message sent and visible to Admin");
        check(s.chat.unreadCount(admin, supplier) >= 1, "Chat: unread count increments for recipient");
        s.chat.markConversationRead(admin, supplier);
        check(s.chat.unreadCount(admin, supplier) == 0, "Chat: markConversationRead clears unread count");

        var mSupClient = s.chat.send(supplier, client, "Your baking flour batch is packed.");
        check(s.chat.conversation(client, supplier).stream().anyMatch(m -> m.getId() == mSupClient.getId()),
                "Chat: Supplier <-> Client message sent and visible to Client");

        var mSupRider = s.chat.send(supplier, rider, "Bay 2 pickup ready.");
        check(s.chat.conversation(rider, supplier).stream().anyMatch(m -> m.getId() == mSupRider.getId()),
                "Chat: Supplier <-> Rider message sent and visible to Rider");

        var mClientRider = s.chat.send(client, rider, "Please call upon gate arrival.");
        check(s.chat.conversation(rider, client).stream().anyMatch(m -> m.getId() == mClientRider.getId()),
                "Chat: Client <-> Rider message sent and visible to Rider");

        // Disallowed pairs rejected
        rejects(() -> s.chat.send(client, admin, "Hello admin"), "cannot message",
                "Chat: Client -> Admin blocked");
        rejects(() -> s.chat.send(admin, client, "Hello client"), "cannot message",
                "Chat: Admin -> Client blocked");
        rejects(() -> s.chat.send(rider, admin, "Hello admin"), "cannot message",
                "Chat: Rider -> Admin blocked");
        rejects(() -> s.chat.send(admin, rider, "Hello rider"), "cannot message",
                "Chat: Admin -> Rider blocked");
        rejects(() -> s.chat.send(supplier, otherSupplier, "Hello peer"), "cannot message",
                "Chat: Supplier -> Supplier blocked");
        rejects(() -> s.chat.send(client, otherClient, "Hello peer"), "cannot message",
                "Chat: Client -> Client blocked");
        rejects(() -> s.chat.send(rider, otherRider, "Hello peer"), "cannot message",
                "Chat: Rider -> Rider blocked");
        rejects(() -> s.chat.send(supplier, admin, "   "), "required",
                "Chat: blank message rejected");

        // Contact scoping check
        check(s.chat.contactsFor(admin).stream().allMatch(u -> u instanceof Supplier),
                "Chat: Admin contacts contain Suppliers only");
        check(s.chat.contactsFor(client).stream().allMatch(u -> u instanceof Supplier || u instanceof Rider),
                "Chat: Client contacts contain Suppliers and Riders only");
        check(s.chat.contactsFor(rider).stream().allMatch(u -> u instanceof Supplier || u instanceof Customer),
                "Chat: Rider contacts contain Suppliers and Clients only");
        check(s.chat.contactsFor(supplier).stream().allMatch(u -> u instanceof Administrator || u instanceof Customer || u instanceof Rider),
                "Chat: Supplier contacts contain Administrators, Clients, and Riders only");
    }

    private static void optionAIntegrity() throws Exception {
        // 1. Format.peso negative sign placement
        check("-₱500.00".equals(com.javarice.gwds.util.Format.peso(-500.0)),
                "Format.peso formats negative currency as -₱500.00");
        check("₱0.00".equals(com.javarice.gwds.util.Format.peso(-0.0001)),
                "Format.peso formats near-zero as ₱0.00");

        Services s = Services.withSampleData();
        Administrator admin = (Administrator) s.auth.signIn("admin", "admin123");
        Supplier ongkin = supplier(s, "Ong Kin King Baking and Kitchen Depot");
        Product flour = product(s, "All-Purpose Flour");
        Customer client = customer(s, "Philippe Polancos");
        Rider rider = s.riders.findAll().stream().filter(r -> r.getFullName().equals("Ben Tumulak")).findFirst().orElseThrow();

        // 2. Membership upgrade retains active isMember() while PENDING, and denial preserves APPROVED
        s.auth.signIn("client", "client123");
        com.javarice.gwds.model.MembershipTier initialTier = client.getMembershipTier();
        s.customers.applyForMembership(client, com.javarice.gwds.model.MembershipTier.GOLD, "Gold Upgrade Permit");
        check(client.isPendingUpgrade() && client.isMember() && client.getMembershipTier() == initialTier,
                "Pending membership upgrade keeps active isMember() benefits & current tier");
        check("Gold Upgrade Permit".equals(client.getDisplayMembershipDocuments()),
                "Display membership documents strips internal upgrade marker");
        s.auth.signIn("admin", "admin123");
        s.customers.denyMembership(client.getId(), admin);
        check(client.getMembershipStatus() == MembershipStatus.APPROVED && client.isMember()
                && client.getMembershipTier() == initialTier && !client.isPendingUpgrade(),
                "Denying pending upgrade preserves active APPROVED membership and tier");

        // 3. Combined prepareAndAssignRider + FAILED delivery recovery + revenue exclusion + supplierCancel stock restore
        s.auth.signIn("client", "client123");
        int stockBefore = flour.getStockQuantity();
        OrderDraft od = draft(client, FulfillmentType.DELIVERY, area(s, "Lahug"));
        od.addLine(flour, 3);
        Order o = s.orders.placeForClient(client, od);
        double revWithOrder = s.expenses.financialSummary(ongkin,
                com.javarice.gwds.service.SupplierExpenseService.Period.MONTH, LocalDate.now()).grossRevenue();

        s.auth.signIn("supplier", "supplier123");
        s.orders.prepareAndAssignRider(ongkin, o.getId(), rider);
        check(o.getStatus() == OrderStatus.PREPARING && o.getDelivery().getRider().getId() == rider.getId(),
                "prepareAndAssignRider transitions PENDING -> PREPARING and assigns rider atomically");

        s.auth.signIn("rider", "rider123");
        s.deliveries.riderUpdate(rider, o.getDelivery().getId(), DeliveryStatus.OUT_FOR_DELIVERY, "Picked up at dock");
        s.deliveries.riderUpdate(rider, o.getDelivery().getId(), DeliveryStatus.FAILED, "Store shuttered");
        check(o.getDelivery().getStatus() == DeliveryStatus.FAILED
                && o.getDelivery().getDispatchDetails().contains("Store shuttered"),
                "Rider FAILED update records failure reason in dispatchDetails");
        double revWhenFailed = s.expenses.financialSummary(ongkin,
                com.javarice.gwds.service.SupplierExpenseService.Period.MONTH, LocalDate.now()).grossRevenue();
        check(revWhenFailed < revWithOrder, "FAILED delivery order is excluded from Supplier grossRevenue");

        // Re-dispatch FAILED delivery to active rider
        s.auth.signIn("supplier", "supplier123");
        s.deliveries.assignRider(ongkin, o.getDelivery().getId(), rider);
        check(o.getDelivery().getStatus() == DeliveryStatus.PENDING,
                "Supplier can re-dispatch a FAILED delivery back to PENDING");

        // Fail again and cancel via supplierCancel -> restores stock
        s.auth.signIn("rider", "rider123");
        s.deliveries.riderUpdate(rider, o.getDelivery().getId(), DeliveryStatus.OUT_FOR_DELIVERY);
        s.deliveries.riderUpdate(rider, o.getDelivery().getId(), DeliveryStatus.FAILED, "No receiver");
        s.auth.signIn("supplier", "supplier123");
        s.orders.supplierCancel(ongkin, o.getId());
        check(o.getStatus() == OrderStatus.CANCELLED && flour.getStockQuantity() == stockBefore,
                "supplierCancel on FAILED delivery cancels order and restores stock");

        // 4. DELIVERED resets customer consecutiveCancellations
        client.incrementConsecutiveCancellations();
        client.incrementConsecutiveCancellations();
        client.incrementConsecutiveCancellations();
        check(client.isFlaggedForCancellations(), "Client flagged after 3 consecutive cancellations");
        s.auth.signIn("client", "client123");
        OrderDraft od2 = draft(client, FulfillmentType.DELIVERY, area(s, "Lahug"));
        od2.addLine(flour, 1);
        Order o2 = s.orders.placeForClient(client, od2);
        s.auth.signIn("supplier", "supplier123");
        s.orders.prepareAndAssignRider(ongkin, o2.getId(), rider);
        s.auth.signIn("rider", "rider123");
        s.deliveries.riderUpdate(rider, o2.getDelivery().getId(), DeliveryStatus.OUT_FOR_DELIVERY);
        s.deliveries.riderUpdate(rider, o2.getDelivery().getId(), DeliveryStatus.DELIVERED);
        check(o2.getStatus() == OrderStatus.COMPLETED
                && o2.getDelivery().getStatus() == DeliveryStatus.DELIVERED
                && client.getConsecutiveCancellations() == 0 && !client.isFlaggedForCancellations(),
                "DELIVERED delivery moves order directly to Completed and resets customer consecutiveCancellations flag");

        // 5. Deregistered product rejected on checkout, but existing pending order can still be cancelled
        s.auth.signIn("client", "client123");
        OrderDraft od3 = draft(client, FulfillmentType.PICKUP, null);
        od3.addLine(flour, 2);
        Order o3 = s.orders.placeForClient(client, od3);
        s.auth.signIn("supplier", "supplier123");
        s.products.supplierSetRegistered(ongkin, flour.getId(), false);
        s.auth.signIn("client", "client123");
        OrderDraft blockedDraft = draft(client, FulfillmentType.PICKUP, null);
        blockedDraft.addLine(flour, 1);
        rejects(() -> s.orders.placeForClient(client, blockedDraft), "deregistered",
                "Deregistered product rejected during checkout");
        s.orders.cancel(o3.getId());
        check(o3.getStatus() == OrderStatus.CANCELLED,
                "Existing pending order with deregistered product can still be cancelled by client");
        s.auth.signIn("supplier", "supplier123");
        s.products.supplierSetRegistered(ongkin, flour.getId(), true);

        // 6. Supplier operational expense edit
        com.javarice.gwds.model.SupplierExpense expDraft = new com.javarice.gwds.model.SupplierExpense();
        expDraft.setCategory("Fuel");
        expDraft.setDescription("Truck gas");
        expDraft.setAmount(1200);
        expDraft.setExpenseDate(LocalDate.now());
        com.javarice.gwds.model.SupplierExpense exp = s.expenses.create(ongkin, expDraft);
        com.javarice.gwds.model.SupplierExpense expEdit = new com.javarice.gwds.model.SupplierExpense();
        expEdit.setCategory("Fuel");
        expEdit.setDescription("Diesel refill");
        expEdit.setAmount(1450);
        expEdit.setExpenseDate(LocalDate.now());
        s.expenses.update(ongkin, exp.getId(), expEdit);
        check(exp.getAmount() == 1450 && "Diesel refill".equals(exp.getDescription()),
                "SupplierExpenseService.update edits operational expense cleanly");

        // 7. Chat contacts exclude Walk-in Customer
        check(s.chat.contactsFor(ongkin).stream().noneMatch(u -> "Walk-in Customer".equalsIgnoreCase(u.getFullName())),
                "Chat contacts exclude Walk-in Customer account");
    }
}
