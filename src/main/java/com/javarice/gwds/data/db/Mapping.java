package com.javarice.gwds.data.db;

import static com.javarice.gwds.data.db.Table.Type.BOOL;
import static com.javarice.gwds.data.db.Table.Type.DATE;
import static com.javarice.gwds.data.db.Table.Type.DATETIME;
import static com.javarice.gwds.data.db.Table.Type.DECIMAL;
import static com.javarice.gwds.data.db.Table.Type.INT;
import static com.javarice.gwds.data.db.Table.Type.TEXT;

import com.javarice.gwds.data.DataStore;
import com.javarice.gwds.data.Repository;
import com.javarice.gwds.model.Administrator;
import com.javarice.gwds.model.ChatMessage;
import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.Delivery;
import com.javarice.gwds.model.DeliverySettings;
import com.javarice.gwds.model.DeliveryStatus;
import com.javarice.gwds.model.FulfillmentType;
import com.javarice.gwds.model.IssueReport;
import com.javarice.gwds.model.MembershipStatus;
import com.javarice.gwds.model.MembershipTier;
import com.javarice.gwds.model.Order;
import com.javarice.gwds.model.OrderItem;
import com.javarice.gwds.model.OrderStatus;
import com.javarice.gwds.model.Product;
import com.javarice.gwds.model.ReportStatus;
import com.javarice.gwds.model.RestockTransaction;
import com.javarice.gwds.model.Rider;
import com.javarice.gwds.model.RiderStatus;
import com.javarice.gwds.model.ServiceArea;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.model.SupplierExpense;
import com.javarice.gwds.model.User;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiConsumer;

/**
 * Object-relational mapping between the in-memory records and the database tables, both ways:
 * {@link #capture} turns the store into rows, {@link #apply} puts rows back into the store.
 * Applying keeps the existing objects (found by id) and only changes their fields, so every
 * reference the rest of the app holds stays valid.
 */
final class Mapping {

    /** Parents before children: inserts and updates run in this order, deletes in reverse. */
    static final List<Table> TABLES = List.of(
            new Table("service_areas", "area_id",
                    "barangay", TEXT, "district", TEXT, "distance_km", DECIMAL, "is_active", BOOL),
            new Table("users", "user_id",
                    "role", TEXT, "full_name", TEXT, "email", TEXT, "gmail_address", TEXT, "username", TEXT, "password_hash", TEXT),
            new Table("customers", "user_id",
                    "business_name", TEXT, "contact_number", TEXT, "delivery_address", TEXT, "service_area_id", INT,
                    "membership_status", TEXT, "membership_tier", TEXT, "membership_documents", TEXT, "membership_reviewed_by", TEXT,
                    "registered_on", DATE, "consecutive_cancellations", INT, "warning_notice", TEXT, "warning_sent_at", DATETIME),
            new Table("suppliers", "user_id",
                    "company_name", TEXT, "business_permit_tin", TEXT, "category", TEXT, "products_offered", TEXT, "service_area", TEXT,
                    "contact_number", TEXT, "alternate_number", TEXT, "address", TEXT, "warehouse_address", TEXT, "logo", TEXT, "is_verified", BOOL),
            new Table("administrators", "user_id",
                    "admin_level", TEXT),
            new Table("riders", "user_id",
                    "contact_number", TEXT, "vehicle_type", TEXT, "plate_number", TEXT, "vehicle", TEXT,
                    "is_active", BOOL, "rider_status", TEXT, "status_updated_at", DATETIME),
            new Table("products", "product_id",
                    "supplier_id", INT, "name", TEXT, "category", TEXT, "unit", TEXT, "description", TEXT,
                    "retail_price", DECIMAL, "wholesale_price", DECIMAL, "wholesale_min_qty", INT,
                    "member_discount_percent", DECIMAL, "stock_quantity", INT, "reorder_level", INT, "is_registered", BOOL),
            new Table("orders", "order_id",
                    "customer_id", INT, "order_date", DATETIME, "customer_tag", TEXT, "status", TEXT,
                    "fulfillment", TEXT, "notes", TEXT, "total_amount", DECIMAL),
            new Table("order_items", "order_item_id",
                    "order_id", INT, "product_id", INT, "quantity", INT, "applied_unit_price", DECIMAL,
                    "pricing_label", TEXT),
            new Table("deliveries", "delivery_id",
                    "order_id", INT, "service_area_id", INT, "rider_id", INT, "address", TEXT, "distance_km", DECIMAL,
                    "fee_before_discount", DECIMAL, "member_discount_amount", DECIMAL, "delivery_fee", DECIMAL,
                    "status", TEXT, "dispatch_details", TEXT, "last_updated", DATETIME),
            new Table("restock_transactions", "restock_id",
                    "product_id", INT, "supplier_id", INT, "quantity_added", INT, "unit_cost", DECIMAL,
                    "restock_cost", DECIMAL, "restock_date", DATE, "remarks", TEXT),
            new Table("supplier_expenses", "expense_id",
                    "supplier_id", INT, "category", TEXT, "description", TEXT, "amount", DECIMAL, "expense_date", DATE),
            new Table("chat_messages", "message_id",
                    "sender_id", INT, "recipient_id", INT, "body", TEXT, "sent_at", DATETIME, "is_read", BOOL),
            new Table("issue_reports", "report_id",
                    "reporter_id", INT, "category", TEXT, "subject", TEXT, "description", TEXT, "status", TEXT,
                    "submitted_at", DATETIME, "admin_feedback", TEXT, "responded_by", INT, "responded_at", DATETIME),
            new Table("delivery_settings", "settings_id",
                    "base_fee", DECIMAL, "rate_per_km", DECIMAL, "max_distance_km", DECIMAL,
                    "member_delivery_discount_percent", DECIMAL));

    /** Rows of every table: table name, then key, then the row. */
    static final class Rows extends LinkedHashMap<String, Map<Integer, List<Object>>> {
        private static final long serialVersionUID = 1L;

        Rows() {
            for (Table t : TABLES) {
                put(t.name, new TreeMap<>());
            }
        }

        Map<Integer, List<Object>> of(String table) {
            return get(table);
        }
    }

    private Mapping() {
    }

    // ================================================================== memory -> rows

    static Rows capture(DataStore s) {
        Rows rows = new Rows();
        for (ServiceArea a : s.serviceAreas().findAll()) {
            rows.of("service_areas").put(a.getId(), row(a.getBarangay(), a.getDistrict(), money(a.getDistanceKm()), a.isActive()));
        }
        for (User u : s.allUsers()) {
            rows.of("users").put(u.getId(), row(role(u), text(u.getFullName()), orNull(u.getEmail()),
                    orNull(u.getGmailAddress()), orNull(u.getUsername()), orNull(u.getPasswordHash())));
        }
        for (Customer c : s.customers().findAll()) {
            rows.of("customers").put(c.getId(), row(text(c.getBusinessName()), text(c.getContactNumber()),
                    text(c.getDeliveryAddress()), idOf(c.getBarangay()), name(c.getMembershipStatus()),
                    name(c.getMembershipTier()), text(c.getMembershipDocuments()), text(c.getMembershipReviewedBy()),
                    c.getRegisteredOn(), c.getConsecutiveCancellations(), text(c.getWarningNotice()),
                    seconds(c.getWarningSentAt())));
        }
        for (Supplier sp : s.suppliers().findAll()) {
            rows.of("suppliers").put(sp.getId(), row(text(sp.getCompanyName()), text(sp.getBusinessPermitTin()),
                    sp.getCategory(), text(sp.getProductsOffered()), text(sp.getServiceArea()), text(sp.getContactNumber()),
                    text(sp.getAlternateNumber()), text(sp.getAddress()), text(sp.getWarehouseAddress()),
                    text(sp.getLogo()), sp.isVerified()));
        }
        for (Administrator a : s.administrators().findAll()) {
            rows.of("administrators").put(a.getId(), row(a.getAdminLevel()));
        }
        for (Rider r : s.riders().findAll()) {
            rows.of("riders").put(r.getId(), row(text(r.getContactNumber()), text(r.getVehicleType()),
                    text(r.getPlateNumber()), text(r.getVehicle()), r.isActive(),
                    name(r.getStatus()), seconds(r.getStatusUpdatedAt())));
        }
        for (Product p : s.products().findAll()) {
            rows.of("products").put(p.getId(), row(idOf(p.getSupplier()), text(p.getName()), text(p.getCategory()),
                    text(p.getUnit()), text(p.getDescription()), money(p.getRetailPrice()), money(p.getWholesalePrice()),
                    p.getWholesaleMinQty(), money(p.getMemberDiscountPercent()), p.getStockQuantity(), p.getReorderLevel(),
                    p.isRegistered()));
        }
        for (Order o : s.orders().findAll()) {
            rows.of("orders").put(o.getId(), row(idOf(o.getCustomer()), seconds(o.getOrderDate()), o.getCustomerTag(),
                    name(o.getStatus()), name(o.getFulfillment()), text(o.getNotes()), money(o.getTotalAmount())));
            for (OrderItem i : o.getItems()) {
                rows.of("order_items").put(i.getOrderItemId(), row(o.getId(), idOf(i.getProduct()), i.getQuantity(),
                        money(i.getAppliedUnitPrice()), text(i.getPricingLabel())));
            }
        }
        for (Delivery d : s.deliveries().findAll()) {
            rows.of("deliveries").put(d.getId(), row(idOf(d.getOrder()), idOf(d.getServiceArea()), idOf(d.getRider()),
                    text(d.getAddress()), money(d.getDistanceKm()), money(d.getFeeBeforeDiscount()),
                    money(d.getMemberDiscountAmount()), money(d.getDeliveryFee()), name(d.getStatus()),
                    text(d.getDispatchDetails()), seconds(d.getLastUpdated())));
        }
        for (RestockTransaction r : s.restocks().findAll()) {
            rows.of("restock_transactions").put(r.getId(), row(idOf(r.getProduct()), idOf(r.getSupplier()),
                    r.getQuantityAdded(), money(r.getUnitCost()), money(r.getRestockCost()), r.getRestockDate(),
                    text(r.getRemarks())));
        }
        for (SupplierExpense ex : s.supplierExpenses().findAll()) {
            rows.of("supplier_expenses").put(ex.getId(), row(idOf(ex.getSupplier()), text(ex.getCategory()),
                    text(ex.getDescription()), money(ex.getAmount()), ex.getExpenseDate()));
        }
        for (ChatMessage cm : s.chatMessages().findAll()) {
            rows.of("chat_messages").put(cm.getId(), row(idOf(cm.getSender()), idOf(cm.getRecipient()),
                    text(cm.getBody()), seconds(cm.getSentAt()), cm.isRead()));
        }
        for (IssueReport ir : s.issueReports().findAll()) {
            rows.of("issue_reports").put(ir.getId(), row(idOf(ir.getReporter()), text(ir.getCategory()),
                    text(ir.getSubject()), text(ir.getDescription()), name(ir.getStatus()), seconds(ir.getSubmittedAt()),
                    text(ir.getFeedback()), idOf(ir.getRespondedBy()), seconds(ir.getRespondedAt())));
        }
        DeliverySettings st = s.deliverySettings();
        rows.of("delivery_settings").put(1, row(money(st.getBaseFee()), money(st.getRatePerKm()),
                money(st.getMaxDistanceKm()), money(st.getMemberDeliveryDiscountPercent())));
        return rows;
    }

    // ================================================================== rows -> memory

    /**
     * Makes the store hold exactly these rows: existing objects are updated in place, missing
     * ones created, and objects without a row removed. Parents are applied before children.
     *
     * @throws IllegalStateException when a row refers to a record that is not there
     */
    static void apply(DataStore s, Rows rows) {
        List<Object> st = rows.of("delivery_settings").get(1);
        if (st != null) {
            DeliverySettings ds = s.deliverySettings();
            ds.setBaseFee(dbl(st.get(0)));
            ds.setRatePerKm(dbl(st.get(1)));
            ds.setMaxDistanceKm(dbl(st.get(2)));
            ds.setMemberDeliveryDiscountPercent(dbl(st.get(3)));
        }

        sync(s.serviceAreas(), rows.of("service_areas"), ServiceArea::new, (a, r) -> {
            a.setBarangay(str(r.get(0)));
            a.setDistrict(str(r.get(1)));
            a.setDistanceKm(dbl(r.get(2)));
            a.setActive((Boolean) r.get(3));
        });

        Map<Integer, List<Object>> users = rows.of("users");
        syncUsers(s.customers(), rows.of("customers"), users, Customer::new, (c, r) -> {
            c.setBusinessName(str(r.get(0)));
            c.setContactNumber(str(r.get(1)));
            c.setDeliveryAddress(str(r.get(2)));
            c.setBarangay(find(s.serviceAreas(), r.get(3), "service area"));
            c.setMembershipStatus(MembershipStatus.valueOf(str(r.get(4))));
            c.setMembershipTier(r.get(5) == null ? MembershipTier.STANDARD : MembershipTier.valueOf(str(r.get(5))));
            c.setMembershipDocuments(str(r.get(6)));
            c.setMembershipReviewedBy(str(r.get(7)));
            c.setRegisteredOn((LocalDate) r.get(8));
            c.setConsecutiveCancellations(r.get(9) == null ? 0 : (Integer) r.get(9));
            c.setWarningNotice(str(r.get(10)));
            c.setWarningSentAt((LocalDateTime) r.get(11));
        });
        syncUsers(s.suppliers(), rows.of("suppliers"), users, Supplier::new, (sp, r) -> {
            sp.setCompanyName(str(r.get(0)));
            sp.setBusinessPermitTin(str(r.get(1)));
            sp.setCategory(str(r.get(2)));
            sp.setProductsOffered(str(r.get(3)));
            sp.setServiceArea(str(r.get(4)));
            sp.setContactNumber(str(r.get(5)));
            sp.setAlternateNumber(str(r.get(6)));
            sp.setAddress(str(r.get(7)));
            sp.setWarehouseAddress(str(r.get(8)));
            sp.setLogo(str(r.get(9)));
            sp.setVerified((Boolean) r.get(10));
        });
        syncUsers(s.administrators(), rows.of("administrators"), users, Administrator::new,
                (a, r) -> a.setAdminLevel(str(r.get(0))));
        syncUsers(s.riders(), rows.of("riders"), users, Rider::new, (rd, r) -> {
            rd.setContactNumber(str(r.get(0)));
            rd.setVehicleType(str(r.get(1)));
            rd.setPlateNumber(str(r.get(2)));
            rd.setVehicle(str(r.get(3)));
            RiderStatus stEnum = r.get(5) != null ? RiderStatus.valueOf(str(r.get(5)))
                    : ((Boolean) r.get(4) ? RiderStatus.ACTIVE : RiderStatus.OFF_DUTY);
            rd.restoreStatus(stEnum, (LocalDateTime) r.get(6));
        });

        sync(s.products(), rows.of("products"), Product::new, (p, r) -> {
            p.setSupplier(find(s.suppliers(), r.get(0), "supplier"));
            p.setName(str(r.get(1)));
            p.setCategory(str(r.get(2)));
            p.setUnit(str(r.get(3)));
            p.setDescription(str(r.get(4)));
            p.setRetailPrice(dbl(r.get(5)));
            p.setWholesalePrice(dbl(r.get(6)));
            p.setWholesaleMinQty((Integer) r.get(7));
            p.setMemberDiscountPercent(dbl(r.get(8)));
            p.setStockQuantity((Integer) r.get(9));
            p.setReorderLevel((Integer) r.get(10));
            p.setRegistered(r.get(11) == null || (Boolean) r.get(11));
        });

        // order items are rebuilt below; keep the existing item objects to reuse them by id
        Map<Integer, OrderItem> knownItems = new HashMap<>();
        for (Order o : s.orders().findAll()) {
            for (OrderItem i : o.getItems()) {
                knownItems.put(i.getOrderItemId(), i);
            }
        }
        sync(s.orders(), rows.of("orders"), Order::new, (o, r) -> {
            o.setCustomer(find(s.customers(), r.get(0), "customer"));
            o.setOrderDate((LocalDateTime) r.get(1));
            o.setCustomerTag(str(r.get(2)));
            o.setStatus(OrderStatus.valueOf(str(r.get(3))));
            o.setFulfillment(FulfillmentType.valueOf(str(r.get(4))));
            o.setNotes(str(r.get(5)));
            o.restoreTotal(dbl(r.get(6)));
            o.setDelivery(null); // linked again from the deliveries rows
        });
        Map<Integer, List<OrderItem>> itemsByOrder = new HashMap<>();
        for (Map.Entry<Integer, List<Object>> e : rows.of("order_items").entrySet()) {
            List<Object> r = e.getValue();
            OrderItem i = knownItems.getOrDefault(e.getKey(), new OrderItem());
            i.setOrderItemId(e.getKey());
            i.setProduct(find(s.products(), r.get(1), "product"));
            i.setQuantity((Integer) r.get(2));
            i.setAppliedUnitPrice(dbl(r.get(3)));
            i.setPricingLabel(str(r.get(4)));
            Order owner = find(s.orders(), r.get(0), "order");
            itemsByOrder.computeIfAbsent(owner.getId(), k -> new ArrayList<>()).add(i);
            s.orderItemIds().advancePast(e.getKey());
        }
        for (Order o : s.orders().findAll()) {
            o.setItems(itemsByOrder.getOrDefault(o.getId(), List.of()));
        }

        sync(s.deliveries(), rows.of("deliveries"), Delivery::new, (d, r) -> {
            Order o = find(s.orders(), r.get(0), "order");
            d.setOrder(o);
            d.setServiceArea(find(s.serviceAreas(), r.get(1), "service area"));
            d.setRider(r.get(2) == null ? null : find(s.riders(), r.get(2), "rider"));
            d.setAddress(str(r.get(3)));
            d.restoreFee(dbl(r.get(4)), dbl(r.get(5)), dbl(r.get(6)), dbl(r.get(7)));
            d.setStatus(DeliveryStatus.valueOf(str(r.get(8))));
            d.setDispatchDetails(str(r.get(9)));
            d.setLastUpdated((LocalDateTime) r.get(10));
            o.setDelivery(d);
        });

        sync(s.restocks(), rows.of("restock_transactions"), RestockTransaction::new, (rt, r) -> {
            rt.setProduct(find(s.products(), r.get(0), "product"));
            rt.setSupplier(find(s.suppliers(), r.get(1), "supplier"));
            rt.setQuantityAdded((Integer) r.get(2));
            rt.setUnitCost(dbl(r.get(3)));
            rt.restoreCost(dbl(r.get(4)));
            rt.setRestockDate((LocalDate) r.get(5));
            rt.setRemarks(str(r.get(6)));
        });

        sync(s.supplierExpenses(), rows.of("supplier_expenses"), SupplierExpense::new, (ex, r) -> {
            ex.setSupplier(find(s.suppliers(), r.get(0), "supplier"));
            ex.setCategory(str(r.get(1)));
            ex.setDescription(str(r.get(2)));
            ex.setAmount(dbl(r.get(3)));
            ex.setExpenseDate((LocalDate) r.get(4));
        });

        sync(s.chatMessages(), rows.of("chat_messages"), ChatMessage::new, (cm, r) -> {
            cm.setSender(findUser(s, r.get(0), "sender"));
            cm.setRecipient(findUser(s, r.get(1), "recipient"));
            cm.setBody(str(r.get(2)));
            cm.setSentAt((LocalDateTime) r.get(3));
            cm.setRead(Boolean.TRUE.equals(r.get(4)));
        });

        sync(s.issueReports(), rows.of("issue_reports"), IssueReport::new, (ir, r) -> {
            ir.setReporter(findUser(s, r.get(0), "reporter"));
            ir.setCategory(str(r.get(1)));
            ir.setSubject(str(r.get(2)));
            ir.setDescription(str(r.get(3)));
            ir.setStatus(ReportStatus.valueOf(str(r.get(4))));
            ir.setSubmittedAt((LocalDateTime) r.get(5));
            ir.setFeedback(str(r.get(6)));
            ir.setRespondedBy(r.get(7) == null ? null : findUser(s, r.get(7), "responder"));
            ir.setRespondedAt((LocalDateTime) r.get(8));
        });
    }

    /** Moves the id sequence that feeds {@code table} past {@code maxId}. */
    static void advanceIds(DataStore s, String table, int maxId) {
        switch (table) {
            case "service_areas" -> s.serviceAreas().advanceIdsPast(maxId);
            case "users" -> s.customers().advanceIdsPast(maxId); // one sequence for every kind of user
            case "products" -> s.products().advanceIdsPast(maxId);
            case "orders" -> s.orders().advanceIdsPast(maxId);
            case "order_items" -> s.orderItemIds().advancePast(maxId);
            case "deliveries" -> s.deliveries().advanceIdsPast(maxId);
            case "restock_transactions" -> s.restocks().advanceIdsPast(maxId);
            case "supplier_expenses" -> s.supplierExpenses().advanceIdsPast(maxId);
            case "chat_messages" -> s.chatMessages().advanceIdsPast(maxId);
            case "issue_reports" -> s.issueReports().advanceIdsPast(maxId);
            default -> {
                // role tables share users' ids; delivery_settings is a single row
            }
        }
    }

    // ================================================================== helpers

    private static <T extends com.javarice.gwds.model.Identifiable> void sync(Repository<T> repo,
            Map<Integer, List<Object>> rows, java.util.function.Supplier<T> factory, BiConsumer<T, List<Object>> fill) {
        for (Map.Entry<Integer, List<Object>> e : rows.entrySet()) {
            T record = repo.findById(e.getKey()).orElseGet(factory);
            record.setId(e.getKey());
            fill.accept(record, e.getValue());
            repo.put(record);
        }
        repo.retainIdsInOrder(rows.keySet());
    }

    /** A role table: the users row gives the shared fields, the role row the rest. */
    private static <T extends User> void syncUsers(Repository<T> repo, Map<Integer, List<Object>> roleRows,
            Map<Integer, List<Object>> users, java.util.function.Supplier<T> factory, BiConsumer<T, List<Object>> fill) {
        sync(repo, roleRows, factory, (u, r) -> {
            List<Object> shared = users.get(u.getId());
            if (shared == null) {
                throw new IllegalStateException("users row " + u.getId() + " is missing for a " + u.getRole());
            }
            u.setFullName(str(shared.get(1)));
            u.setEmail(str(shared.get(2)));
            u.setGmailAddress(str(shared.get(3)));
            u.restoreCredentials((String) shared.get(4), (String) shared.get(5));
            fill.accept(u, r);
        });
    }

    private static User findUser(DataStore store, Object id, String what) {
        if (id == null) {
            throw new IllegalStateException("a " + what + " reference is empty");
        }
        User u = store.findUserById((Integer) id);
        if (u == null) {
            throw new IllegalStateException(what + " user #" + id + " is referenced but missing");
        }
        return u;
    }

    private static <T extends com.javarice.gwds.model.Identifiable> T find(Repository<T> repo, Object id, String what) {
        if (id == null) {
            throw new IllegalStateException("a " + what + " reference is empty");
        }
        return repo.findById((Integer) id)
                .orElseThrow(() -> new IllegalStateException(what + " #" + id + " is referenced but missing"));
    }

    private static List<Object> row(Object... values) {
        return Arrays.asList(values);
    }

    private static String role(User u) {
        if (u instanceof Customer) {
            return "CUSTOMER";
        }
        if (u instanceof Supplier) {
            return "SUPPLIER";
        }
        if (u instanceof Administrator) {
            return "ADMINISTRATOR";
        }
        if (u instanceof Rider) {
            return "RIDER";
        }
        throw new IllegalStateException("unknown user type " + u.getClass().getName());
    }

    private static Integer idOf(com.javarice.gwds.model.Identifiable record) {
        return record == null ? null : record.getId();
    }

    private static String name(Enum<?> e) {
        return e == null ? null : e.name();
    }

    /** NOT NULL text columns: null in memory is stored as ''. */
    private static String text(String s) {
        return s == null ? "" : s;
    }

    /** Optional, unique columns (e-mail, username, hash): '' in memory is stored as NULL. */
    private static String orNull(String s) {
        return s == null || s.isEmpty() ? null : s;
    }

    private static String str(Object v) {
        return v == null ? "" : (String) v;
    }

    private static BigDecimal money(double v) {
        return Table.money(v);
    }

    private static double dbl(Object v) {
        return ((BigDecimal) v).doubleValue();
    }

    /** DATETIME keeps whole seconds. */
    private static LocalDateTime seconds(LocalDateTime t) {
        return t == null ? null : t.truncatedTo(ChronoUnit.SECONDS);
    }
}
