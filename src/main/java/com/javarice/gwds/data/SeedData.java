package com.javarice.gwds.data;

import com.javarice.gwds.model.Administrator;
import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.DeliveryStatus;
import com.javarice.gwds.model.FulfillmentType;
import com.javarice.gwds.model.MembershipStatus;
import com.javarice.gwds.model.MembershipTier;
import com.javarice.gwds.model.Order;
import com.javarice.gwds.model.OrderStatus;
import com.javarice.gwds.model.Product;
import com.javarice.gwds.model.RestockTransaction;
import com.javarice.gwds.model.Rider;
import com.javarice.gwds.model.RiderStatus;
import com.javarice.gwds.model.ServiceArea;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.service.AuthService;
import com.javarice.gwds.service.DeliveryDraft;
import com.javarice.gwds.service.OrderDraft;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Simulated sample records so the application is usable immediately. All records are
 * created through the service layer, so they pass the same validation as user input.
 * All names, numbers and addresses are fictional.
 */
public final class SeedData {

    private SeedData() {
    }

    public static void load(Services s) {
        try {
            Map<String, ServiceArea> areas = loadAreas(s);
            Administrator admin = loadAdmins(s);
            Map<String, Supplier> sup = loadSuppliers(s);
            Map<String, Product> p = loadProducts(s, sup);
            Map<String, Customer> c = loadCustomers(s, areas, admin);
            Map<String, Rider> r = loadRiders(s);
            demoLogins(sup, c, r);
            loadOrders(s, p, c, areas, r);
            loadRestocks(s, p);
            loadChatMessages(s, admin, sup.get("ongkinking"), c.get("carmela"), r.get("ben"));
            loadReports(s, admin, c.get("carmela"), r.get("ben"));
        } catch (ValidationException e) {
            throw new IllegalStateException("Sample data is invalid: " + e.getMessage(), e);
        }
    }

    private static Map<String, ServiceArea> loadAreas(Services s) throws ValidationException {
        Object[][] rows = {
            {"Ermita", 1, 0.8, true}, {"Pahina Central", 1, 1.6, true}, {"Sambag I", 1, 2.1, true},
            {"Sambag II", 1, 2.4, true}, {"Capitol Site", 0, 2.6, true}, {"Kamputhaw", 0, 3.0, true},
            {"Guadalupe", 1, 3.4, true}, {"Labangon", 1, 3.9, true}, {"Mabolo", 0, 4.1, true},
            {"Lahug", 0, 4.5, true}, {"Punta Princesa", 1, 4.6, true}, {"Tisa", 1, 4.8, true},
            {"Kasambagan", 0, 5.0, true}, {"Apas", 0, 5.8, true}, {"Banilad", 0, 6.2, true},
            {"Pardo", 1, 7.2, true}, {"Inayawan", 1, 8.1, true}, {"Talamban", 0, 8.9, true},
            {"Busay", 0, 12.5, true}, {"Budlaan", 0, 14.0, false}, {"Guba", 0, 16.0, true},
            {"Sirao", 0, 18.5, true}, {"Taptap", 0, 21.5, true}, {"Bonbon", 1, 22.0, true},
            {"Adlaon", 0, 24.0, true}
        };
        Map<String, ServiceArea> map = new HashMap<>();
        for (Object[] r : rows) {
            ServiceArea a = new ServiceArea();
            a.setBarangay((String) r[0]);
            a.setDistrict(ServiceArea.DISTRICTS[(Integer) r[1]]);
            a.setDistanceKm((Double) r[2]);
            a.setActive((Boolean) r[3]);
            map.put(a.getBarangay(), s.areas.create(a));
        }
        return map;
    }

    private static Administrator loadAdmins(Services s) throws ValidationException {
        Administrator first = admin(s, "RenceJii", "rencejii@grovia.ph", Administrator.SUPER_ADMIN);
        // the demo sign-in shown on the login screen belongs to the Super Admin
        if (seedDemoLoginsEnabled()) {
            first.setCredentials(AuthService.DEMO_USERNAME, AuthService.DEMO_PASSWORD);
        }
        admin(s, "Jose Reyes", "jose.reyes@grovia.ph", Administrator.MANAGER);
        admin(s, "Ana Villanueva", "ana.villanueva@grovia.ph", Administrator.STAFF);
        admin(s, "Philippe Polancos", "philippe.polancos@grovia.ph", Administrator.MANAGER);
        admin(s, "Wjencel James V. Tupas", "wjencel.tupas@grovia.ph", Administrator.CUSTOMER_SERVICE);
        return first;
    }

    private static Administrator admin(Services s, String name, String email, String level) throws ValidationException {
        Administrator a = new Administrator();
        a.setFullName(name);
        a.setEmail(email);
        a.setAdminLevel(level);
        return s.administrators.create(a);
    }

    /** Real Cebu suppliers from the group's supplier research (company, products, service area, contact). */
    private static Map<String, Supplier> loadSuppliers(Services s) throws ValidationException {
        Object[][] rows = {
            {"garcia", "Mrs. Garcia's Meats Cebu", 0, "Beef, pork, chicken, seasonal bundles, specialty cuts (e.g., sirloin, brisket, Japanese beef, Korean woo samgyeop)",
                "Cebu City, Mandaue, Lapu-Lapu, Cordova, Talisay, Consolacion, Liloan", "+63 956 9486 861", "", "mrs-garcias.png", true},
            {"laderas", "Laderas-Tenchavez Meat Supply", 0, "Fresh pork, beef, chicken (domestic and imported)",
                "Cebu City, Mandaue City, Lapu-Lapu City", "(032) 253 7496", "(032) 512 1051", "laderas-tenchavez.png", true},
            {"jedco", "JEDCO Meatshop & Deli", 0, "Imported meat, deli, poultry, frozen vegetables, dairy products",
                "Cebu City, Talisay City, Mandaue City, Mactan, Liloan", "+63 917 726 0149", "", "jedco.png", true},
            {"monster", "Meat Monster", 0, "Weekly portioned crates of beef, pork, chicken; custom or ready-made crates",
                "Metro Cebu delivery", "+63 967 189 8557", "", "meat-monster.png", false},
            {"cfv", "Cebu Fruits & Veggies Supplier", 1, "Seasonal fruits (cherry apples, grapes, oranges, lemons), vegetables (onions, garlic), and more",
                "Cebu Province, Visayas & Mindanao", "+63 995 039 6341", "", "cebu-fruits-veggies.png", true},
            {"sonia", "Sonia and Willy Store", 1, "Fresh fruits, vegetables and grocery items",
                "Cebu City", "+63 917 534 6793", "", "sonia-willy.png", true},
            {"fruitdel", "FruitDel", 1, "Mangosteen, broccoli, guava, and more",
                "Cebu City, Mandaue City, Lapu-Lapu City", "+63 922 2641 968", "", "fruitdel.png", true},
            {"fruitworld", "FruitWorld Cebu", 1, "Fresh imported fruits and vegetables, inspected on arrival",
                "Cebu City", "+63 32 256 2398", "", "fruitworld.png", true},
            {"vms", "Vegetables, Meats & Seafoods Delivery Cebu", 1, "Fresh quality local meats, fresh seafoods, fruits & vegetables",
                "Cebu City", "+63 933 957 7438", "", "vms-delivery.png", true},
            {"cebufresh", "Cebu Fresh Seafoods", 2, "Fresh fish, shrimp, crab",
                "Cebu City", "0999 044 3400", "", "cebu-fresh-seafoods.png", true},
            {"dmb", "DMB Seafood Supplier", 2, "Various species of fish, shrimp",
                "Cebu City", "+63 956 277 6015", "", "dmb-seafood.jpeg", true},
            {"jra", "JRA Bantayan Seafood Trading", 2, "Dried fish and squid, freshwater fish, and shellfish",
                "Cebu City", "+63 32 503 1563", "", "jra-bantayan.jpeg", true},
            {"asian", "Asian Wave Seafood Corp.", 2, "Freshwater fish (cobbler, cream dory, salmon, etc.)",
                "Lapu-Lapu City, Cebu City, Mandaue City, Talisay City", "+63 917 803 2782", "", "asian-wave.jpeg", true},
            {"atlas", "Atlas Milling", 3, "Rice, animal feeds, fertilizers, and baking ingredients",
                "Mandaue City, Cebu City, Lapu-Lapu City, Cebu Province", "(032) 345 1161", "", "atlas-milling.jpeg", true},
            {"nutriasia", "NutriAsia Foodservice - MDQ Foodservice Cebu", 3, "Soy sauce, vinegar, other spices and condiments",
                "Consolacion, Lapu-Lapu City, Cebu City, Talisay City, Mandaue City, Liloan, Minglanilla", "+63 919 067 8108", "", "nutriasia.jpeg", true},
            {"ongkinking", "Ong Kin King Baking and Kitchen Depot", 3, "Flour, sugar, baking powder, etc. and baking tools",
                "Cebu City", "+63 970 365 9169", "", "ong-kin-king.jpeg", true},
            {"dairybox", "Dairy Box Cebu", 4, "Fresh milk, flavored milk, ice cream",
                "Cebu City", "+63 912 3503 185", "", "dairy-box.png", true}
        };
        Map<String, Supplier> m = new HashMap<>();
        for (Object[] r : rows) {
            Supplier x = new Supplier();
            x.setCompanyName((String) r[1]);
            x.setCategory(Supplier.CATEGORIES[(Integer) r[2]]);
            x.setProductsOffered((String) r[3]);
            x.setServiceArea((String) r[4]);
            x.setContactNumber((String) r[5]);
            x.setAlternateNumber((String) r[6]);
            x.setLogo((String) r[7]);
            x.setVerified((Boolean) r[8]);
            m.put((String) r[0], s.suppliers.create(x));
        }
        return m;
    }

    private static Map<String, Product> loadProducts(Services s, Map<String, Supplier> sup) throws ValidationException {
        Object[][] rows = {
            {"dinorado", "Dinorado Rice", "Rice", "sack (25 kg)", 1450.0, 1350.0, 10, 120, 30, 3.0, "atlas"},
            {"jasmine", "Jasmine Rice", "Rice", "sack (25 kg)", 1380.0, 1290.0, 10, 85, 30, 3.0, "atlas"},
            {"sinandomeng", "Sinandomeng Rice", "Rice", "sack (50 kg)", 2450.0, 2300.0, 5, 40, 15, 2.0, "atlas"},
            {"brown", "Brown Rice", "Rice", "bag (5 kg)", 420.0, 385.0, 12, 18, 20, 0.0, "atlas"},
            {"onion", "Red Onion", "Vegetables", "kg", 140.0, 118.0, 20, 260, 50, 5.0, "cfv"},
            {"garlic", "Native Garlic", "Vegetables", "kg", 180.0, 155.0, 20, 95, 40, 5.0, "cfv"},
            {"tomato", "Tomato", "Vegetables", "kg", 70.0, 58.0, 25, 0, 30, 0.0, "sonia"},
            {"mangosteen", "Mangosteen", "Fruits", "kg", 160.0, 135.0, 20, 45, 15, 0.0, "fruitdel"},
            {"apples", "Imported Red Apples", "Fruits", "box (72 pcs)", 1650.0, 1520.0, 3, 20, 8, 2.0, "fruitworld"},
            {"eggs", "Fresh Eggs (Large)", "Poultry & Eggs", "tray (30 pcs)", 285.0, 260.0, 10, 60, 20, 4.0, "jedco"},
            {"liempo", "Pork Liempo", "Meat", "kg", 380.0, 345.0, 20, 140, 40, 3.0, "garcia"},
            {"brisket", "Beef Brisket", "Meat", "kg", 520.0, 480.0, 15, 60, 20, 3.0, "garcia"},
            {"kasim", "Pork Kasim", "Meat", "kg", 320.0, 295.0, 20, 90, 30, 2.0, "laderas"},
            {"chicken", "Whole Dressed Chicken", "Meat", "kg", 210.0, 188.0, 30, 150, 40, 0.0, "monster"},
            {"dory", "Cream Dory Fillet", "Seafood", "kg", 260.0, 235.0, 20, 70, 20, 2.0, "asian"},
            {"shrimp", "Fresh Shrimp (Suahe)", "Seafood", "kg", 480.0, 440.0, 10, 35, 15, 0.0, "cebufresh"},
            {"galunggong", "Galunggong", "Seafood", "kg", 220.0, 195.0, 20, 80, 25, 0.0, "dmb"},
            {"squid", "Dried Squid", "Seafood", "pack (500 g)", 390.0, 355.0, 10, 40, 10, 0.0, "jra"},
            {"bangus", "Fresh Bangus", "Seafood", "kg", 240.0, 215.0, 20, 55, 20, 0.0, "vms"},
            {"sugar", "Refined Sugar", "Sugar & Baking", "sack (50 kg)", 3900.0, 3650.0, 5, 30, 10, 2.0, "ongkinking"},
            {"flour", "All-Purpose Flour", "Sugar & Baking", "sack (25 kg)", 1150.0, 1060.0, 5, 48, 12, 0.0, "ongkinking"},
            {"soy", "Soy Sauce 1L", "Condiments", "case (12 bottles)", 620.0, 560.0, 6, 35, 10, 0.0, "nutriasia"},
            {"vinegar", "Cane Vinegar 1L", "Condiments", "case (12 bottles)", 540.0, 495.0, 6, 30, 10, 0.0, "nutriasia"},
            {"milk", "Fresh Milk 1L", "Dairy", "case (12 bottles)", 1080.0, 990.0, 5, 24, 8, 2.0, "dairybox"}
        };
        Map<String, Product> m = new HashMap<>();
        for (Object[] r : rows) {
            Product p = new Product();
            p.setName((String) r[1]);
            p.setCategory((String) r[2]);
            p.setUnit((String) r[3]);
            p.setRetailPrice((Double) r[4]);
            p.setWholesalePrice((Double) r[5]);
            p.setWholesaleMinQty((Integer) r[6]);
            p.setStockQuantity((Integer) r[7]);
            p.setReorderLevel((Integer) r[8]);
            p.setMemberDiscountPercent((Double) r[9]);
            p.setSupplier(sup.get((String) r[10]));
            p.setDescription("Sourced from " + sup.get((String) r[10]).getCompanyName() + ".");
            m.put((String) r[0], s.products.create(p));
        }
        return m;
    }

    private static Map<String, Rider> loadRiders(Services s) throws ValidationException {
        Map<String, Rider> m = new HashMap<>();
        m.put("jun", rider(s, "Jun Alcover", "jun.alcover@grovia.ph", "09171230001", "Van", "GAB-4521"));
        m.put("ben", rider(s, "Ben Tumulak", "ben.tumulak@grovia.ph", "09181230002", "Truck", "GKP-7730"));
        m.put("rico", rider(s, "Rico Ybañez", "rico.ybanez@grovia.ph", "09191230003", "Motorcycle", "XRM-1188"));
        Rider juan = rider(s, "Juan", "juan@grovia.ph", "09171230004", "Motorcycle", "CEB-4040");
        juan.restoreStatus(RiderStatus.SICK_LEAVE, LocalDateTime.now().minusDays(2));
        m.put("juan", juan);
        return m;
    }

    private static Rider rider(Services s, String name, String email, String phone, String type, String plate)
            throws ValidationException {
        Rider r = new Rider();
        r.setFullName(name);
        r.setEmail(email);
        r.setContactNumber(phone);
        r.setVehicleType(type);
        r.setPlateNumber(plate);
        return s.riders.create(r);
    }

    private static boolean seedDemoLoginsEnabled() {
        return !"false".equalsIgnoreCase(System.getProperty("grovia.seed.demo.logins", "true"));
    }

    /** One demo sign-in per role, shown on the login screen (disabled via -Dgrovia.seed.demo.logins=false). */
    private static void demoLogins(Map<String, Supplier> sup, Map<String, Customer> c, Map<String, Rider> r) {
        if (!seedDemoLoginsEnabled()) {
            return;
        }
        c.get("carmela").setCredentials(AuthService.DEMO_CLIENT, AuthService.DEMO_CLIENT_PASSWORD);
        sup.get("ongkinking").setCredentials(AuthService.DEMO_SUPPLIER, AuthService.DEMO_SUPPLIER_PASSWORD);
        r.get("ben").setCredentials(AuthService.DEMO_RIDER, AuthService.DEMO_RIDER_PASSWORD);
    }

    private static Map<String, Customer> loadCustomers(Services s, Map<String, ServiceArea> a, Administrator admin)
            throws ValidationException {
        Map<String, Customer> m = new HashMap<>();
        m.put("carmela", customer(s, "Philippe Polancos", "philippe@polancosstore.ph", "09171112222",
                "Polancos Sari-Sari Store", a.get("Guadalupe"), "45 V. Rama Ave.", "Barangay clearance; DTI permit CEB-2024-1187"));
        m.put("rodel", customer(s, "Wjencel James V. Tupas", "wjencel@tupascarinderia.ph", "09185553344",
                "Tupas Carinderia", a.get("Lahug"), "12 Gorordo Ave.", "DTI permit; Mayor's permit 2026"));
        m.put("jenny", customer(s, "Jenny Uy", "jenny@uyminimart.ph", "09224445566",
                "Uy Mini Mart", a.get("Mabolo"), "88 Juan Luna Ave.", "DTI permit CEB-2025-0456; proof of retail operation"));
        m.put("mark", customer(s, "Mark Villarin", "mark.villarin@mail.ph", "09159998877",
                "", a.get("Tisa"), "7 Katipunan St.", null));
        m.put("liezel", customer(s, "Liezel Pacana", "liezel@pacanabakery.ph", "09276667788",
                "Pacana Bakery", a.get("Talamban"), "Gov. M. Cuenco Ave.", "Barangay clearance (expired)"));
        m.put("walkin", customer(s, "Walk-in Customer", "walkin@grovia.ph", "0322550000",
                "", a.get("Ermita"), "Grovia hub counter", null));
        s.customers.approveMembership(m.get("carmela").getId(), admin);
        m.get("carmela").setMembershipTier(MembershipTier.STANDARD);
        s.customers.approveMembership(m.get("rodel").getId(), admin);
        m.get("rodel").setMembershipTier(MembershipTier.STANDARD);
        s.customers.denyMembership(m.get("liezel").getId(), admin);
        m.get("liezel").setConsecutiveCancellations(3);
        m.get("carmela").setRegisteredOn(LocalDate.now().minusMonths(7));
        m.get("rodel").setRegisteredOn(LocalDate.now().minusMonths(4));
        m.get("jenny").setRegisteredOn(LocalDate.now().minusDays(3));
        m.get("mark").setRegisteredOn(LocalDate.now().minusWeeks(2));
        m.get("liezel").setRegisteredOn(LocalDate.now().minusMonths(1));
        m.get("walkin").setRegisteredOn(LocalDate.now().minusMonths(8));
        return m;
    }

    private static Customer customer(Services s, String name, String email, String phone, String business,
                                     ServiceArea area, String address, String docs) throws ValidationException {
        Customer c = new Customer();
        c.setFullName(name);
        c.setEmail(email);
        c.setContactNumber(phone);
        c.setBusinessName(business);
        c.setBarangay(area);
        c.setDeliveryAddress(address);
        if (docs != null) {
            c.applyMembership(docs);
        } else {
            c.setMembershipStatus(MembershipStatus.NONE);
        }
        return s.customers.create(c);
    }

    private static void loadOrders(Services s, Map<String, Product> p, Map<String, Customer> c,
                                   Map<String, ServiceArea> a, Map<String, Rider> r) throws ValidationException {
        Order o1 = order(s, c.get("carmela"), FulfillmentType.DELIVERY, a.get("Guadalupe"), "45 V. Rama Ave.",
                "Deliver before 10 AM.", 6, p.get("dinorado"), 12, p.get("onion"), 10);
        deliver(s, o1, r.get("jun"), true);

        Order o2 = order(s, c.get("rodel"), FulfillmentType.DELIVERY, a.get("Lahug"), "12 Gorordo Ave.",
                "", 1, p.get("liempo"), 20, p.get("eggs"), 10);
        deliver(s, o2, r.get("ben"), false);

        Order o3 = order(s, c.get("mark"), FulfillmentType.PICKUP, null, "", "Customer will pick up after 3 PM.", 0,
                p.get("jasmine"), 2, p.get("soy"), 1);
        s.orders.advanceStatus(o3.getId());

        Order o4 = order(s, c.get("jenny"), FulfillmentType.DELIVERY, a.get("Mabolo"), "88 Juan Luna Ave.", "", 0,
                p.get("flour"), 5, p.get("sugar"), 1);
        // waiting for its supplier to prepare it; the demo rider already has it assigned
        DeliveryDraft assign = DeliveryDraft.from(o4.getDelivery());
        assign.setRider(r.get("ben"));
        s.deliveries.update(o4.getDelivery().getId(), assign);

        Order o5 = order(s, c.get("walkin"), FulfillmentType.PICKUP, null, "", "Walk-in cash purchase.", 3,
                p.get("garlic"), 3, p.get("dory"), 2);
        s.orders.advanceStatus(o5.getId());
        s.orders.advanceStatus(o5.getId());

        Order o6 = order(s, c.get("rodel"), FulfillmentType.DELIVERY, a.get("Lahug"), "12 Gorordo Ave.",
                "Customer called to cancel.", 2, p.get("milk"), 4, null, 0);
        s.orders.cancel(o6.getId());

        Order o7 = order(s, c.get("carmela"), FulfillmentType.DELIVERY, a.get("Guadalupe"), "45 V. Rama Ave.",
                "", 4, p.get("shrimp"), 10, p.get("vinegar"), 6);
        deliver(s, o7, r.get("jun"), true);
    }

    /** Dispatches a delivery order; when {@code complete}, also delivers and completes it. */
    private static void deliver(Services s, Order o, Rider rider, boolean complete) throws ValidationException {
        s.orders.advanceStatus(o.getId());
        DeliveryDraft d = DeliveryDraft.from(o.getDelivery());
        d.setRider(rider);
        d.setDispatchDetails(rider.dispatchLabel());
        d.setStatus(DeliveryStatus.OUT_FOR_DELIVERY);
        s.deliveries.update(o.getDelivery().getId(), d);
        if (complete) {
            s.deliveries.updateStatus(o.getDelivery().getId(), DeliveryStatus.DELIVERED);
        }
    }

    private static Order order(Services s, Customer c, FulfillmentType f, ServiceArea area, String address,
                               String notes, int daysAgo, Product p1, int q1, Product p2, int q2) throws ValidationException {
        OrderDraft d = new OrderDraft();
        d.setCustomer(c);
        d.setFulfillment(f);
        d.setArea(area);
        d.setAddress(address);
        d.setNotes(notes);
        d.setStatus(OrderStatus.PENDING);
        d.addLine(p1, q1);
        if (p2 != null) {
            d.addLine(p2, q2);
        }
        Order o = s.orders.create(d);
        o.setOrderDate(LocalDateTime.now().minusDays(daysAgo).minusHours(daysAgo * 2L + 1));
        return o;
    }

    private static void loadRestocks(Services s, Map<String, Product> p) throws ValidationException {
        restock(s, p.get("dinorado"), 50, 1180, 10, "Monthly rice allocation");
        restock(s, p.get("onion"), 100, 95, 8, "Harvest from Dalaguete farms");
        restock(s, p.get("liempo"), 30, 300, 5, "Weekly pork delivery");
        restock(s, p.get("sugar"), 15, 3300, 4, "Milling season price");
        restock(s, p.get("eggs"), 30, 220, 2, "Weekly egg delivery");
    }

    private static void restock(Services s, Product p, int qty, double cost, int daysAgo, String remarks)
            throws ValidationException {
        RestockTransaction r = new RestockTransaction();
        r.setProduct(p);
        r.setQuantityAdded(qty);
        r.setUnitCost(cost);
        r.setRestockDate(LocalDate.now().minusDays(daysAgo));
        r.setRemarks(remarks);
        s.restocks.create(r);
    }

    private static void loadChatMessages(Services s, Administrator admin, Supplier supplier,
                                         Customer client, Rider rider) throws ValidationException {
        LocalDateTime now = LocalDateTime.now();
        s.chat.sendAt(supplier, admin,
                "Hi Admin, our All-Purpose Flour restock batch is logged and ORD-50004 is queued for dispatch.",
                now.minusHours(3));
        s.chat.sendAt(supplier, client,
                "Good day Philippe! Let us know if you need reserve sacks for Polancos Sari-Sari Store this week.",
                now.minusHours(2));
        s.chat.sendAt(supplier, rider,
                "Hi Ben, please pick up ORD-50004 from the Mabolo bay once preparation finishes.",
                now.minusMinutes(45));
        s.chat.sendAt(client, rider,
                "Hi Ben, feel free to call 0917-111-2222 when arriving at 45 V. Rama Ave.",
                now.minusMinutes(20));
    }

    /** Two sample reports: one still open, one the administrator already answered. */
    private static void loadReports(Services s, Administrator admin, Customer client, Rider rider) throws ValidationException {
        LocalDateTime now = LocalDateTime.now();
        s.reports.submitAt(client, "Order problem", "Cart total does not match the receipt",
                "The cart showed a lower total than the order details after I added two sacks of rice.", now.minusHours(5));
        com.javarice.gwds.model.IssueReport answered = s.reports.submitAt(rider, "Bug / App problem",
                "Delivery list does not refresh",
                "After marking a delivery as delivered, it stayed in my Active list until I signed out.", now.minusDays(1));
        s.reports.respond(admin, answered.getId(),
                "Thanks Ben. The list now refreshes after each status change. Tell us if it happens again.",
                com.javarice.gwds.model.ReportStatus.RESOLVED);
    }
}
