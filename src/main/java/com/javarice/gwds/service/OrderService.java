package com.javarice.gwds.service;

import com.javarice.gwds.data.DataStore;
import com.javarice.gwds.model.Administrator;
import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.Delivery;
import com.javarice.gwds.model.DeliveryStatus;
import com.javarice.gwds.model.FulfillmentType;
import com.javarice.gwds.model.Order;
import com.javarice.gwds.model.OrderItem;
import com.javarice.gwds.model.OrderStatus;
import com.javarice.gwds.model.Product;
import com.javarice.gwds.model.Rider;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.model.User;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * C.R.U.D. for customer orders (Use case 2). Applies wholesale pricing and member
 * discounts, prevents orders that exceed available stock, keeps inventory and the
 * linked delivery record synchronized.
 */
public class OrderService implements CrudService<Order, OrderDraft> {

    private final DataStore store;
    private final DeliveryService deliveries;
    private final RoleGuard guard = new RoleGuard();

    public OrderService(DataStore store, DeliveryService deliveries) {
        this.store = store;
        this.deliveries = deliveries;
    }

    void configureGuard(java.util.function.Supplier<User> user, java.util.function.BooleanSupplier strict) {
        guard.configure(user, strict);
    }

    /** Administrators oversee orders; clients place them and suppliers fulfil them. */
    private void requireNotAdmin() throws ValidationException {
        Validators.require(!(guard.current() instanceof Administrator),
                "Administrators cannot create, change, or delete orders. Clients place orders and suppliers fulfil them.");
    }

    private void requireSupplierOnOrder(Order o, String nonSupplierMsg) throws ValidationException {
        requireNotAdmin();
        User u = guard.current();
        if (u == null) {
            Validators.require(!guard.isStrictSession(), "Sign in to update orders.");
            return;
        }
        if (u instanceof Rider) {
            throw new ValidationException("Riders cannot modify orders directly. Update delivery status through your queue.");
        }
        if (u instanceof Customer) {
            throw new ValidationException(nonSupplierMsg);
        }
        Validators.require(u instanceof Supplier && unitsFrom(o, (Supplier) u) > 0,
                o.getCode() + " has none of your products.");
    }

    // ------------------------------------------------------------------ pricing

    /** Prices one cart line for a customer without saving anything. */
    public OrderItem priceLine(Product product, int quantity, Customer customer) {
        boolean member = customer != null && customer.isMember();
        OrderItem item = new OrderItem();
        item.setProduct(product);
        item.setQuantity(quantity);
        double unitPrice = product.calculateUnitPrice(quantity, member);
        double extraTierDisc = member && customer.getMembershipTier() != null
                ? customer.getMembershipTier().getExtraProductDiscountPercent() : 0.0;
        if (extraTierDisc > 0) {
            unitPrice = Math.round(unitPrice * (1.0 - extraTierDisc / 100.0) * 100.0) / 100.0;
        }
        item.setAppliedUnitPrice(unitPrice);
        boolean wholesale = product.isWholesaleApplicable(quantity);
        boolean memberDisc = member && product.getMemberDiscountPercent() > 0;
        String label = wholesale ? "Wholesale" : "Retail";
        if (memberDisc) {
            label += " + Member " + trimPercent(product.getMemberDiscountPercent());
        }
        if (extraTierDisc > 0) {
            label += " + " + customer.getMembershipTier() + " " + trimPercent(extraTierDisc);
        }
        item.setPricingLabel(label);
        return item;
    }

    private static String trimPercent(double p) {
        return (p == Math.rint(p) ? String.valueOf((long) p) : String.valueOf(p)) + "%";
    }

    // ------------------------------------------------------------------ C.R.U.D.

    @Override
    public Order create(OrderDraft d) throws ValidationException {
        requireNotAdmin();
        User u = guard.current();
        if (u instanceof Rider || u instanceof Supplier) {
            throw new ValidationException("Only Client accounts can place purchase orders.");
        }
        if (u != null) {
            guard.requireCustomer(d == null ? null : d.getCustomer(),
                    "Only Client accounts can place purchase orders.",
                    "Clients can only place orders for their own account.");
        } else {
            Validators.require(!guard.isStrictSession(), "Sign in as a client to place an order.");
        }
        return createOrderInternal(d);
    }

    private Order createOrderInternal(OrderDraft d) throws ValidationException {
        return Tx.run(store, () -> {
            validateCommon(d, true);
            Validators.require(d.getStatus() == OrderStatus.PENDING || d.getStatus() == OrderStatus.PREPARING,
                    "A new order can only start as Pending or Preparing.");
            checkStock(Collections.emptyMap(), d.getLines());
            if (d.getFulfillment() == FulfillmentType.DELIVERY) {
                deliveries.validateDestination(d.getArea(), d.getAddress());
            }
            Order o = new Order();
            o.setOrderDate(LocalDateTime.now());
            o.setCustomer(d.getCustomer());
            o.setCustomerTag(d.getCustomer().getCustomerTag());
            o.setItems(buildItems(d));
            Validators.require(d.getCustomer().placeOrder(o), "The order could not be placed for this customer.");
            o.setStatus(d.getStatus());
            o.setFulfillment(d.getFulfillment());
            o.setNotes(d.getNotes().trim());
            applyStock(Collections.emptyMap(), d.getLines());
            store.orders().insert(o);
            if (d.getFulfillment() == FulfillmentType.DELIVERY) {
                deliveries.attach(o, d.getArea(), d.getAddress());
            }
            o.calculateTotal();
            return o;
        });
    }

    @Override
    public List<Order> findAll() {
        return store.orders().findAll();
    }

    @Override
    public Optional<Order> findById(int id) {
        return store.orders().findById(id);
    }

    @Override
    public Order update(int id, OrderDraft d) throws ValidationException {
        requireNotAdmin();
        return Tx.run(store, () -> {
            Order o = require(id);
            requireSupplierOnOrder(o, "Clients cannot edit orders directly. Cancel a Pending order and place a new one.");
            return updateInternal(o, d, false);
        });
    }

    private Order updateInternal(Order o, OrderDraft d, boolean clientInitiatedCancel) throws ValidationException {
        return Tx.run(store, () -> {
            int id = o.getId();
            boolean itemsChanged = !sameLines(o, d.getLines()) || o.getCustomer() != d.getCustomer();
            validateCommon(d, itemsChanged);
            Validators.require(!itemsChanged || o.getStatus().isEditable(),
                    "Items and customer can only be changed while the order is Pending or Preparing.");

            Map<Product, Integer> oldCommitted = o.getStatus() == OrderStatus.CANCELLED ? Collections.emptyMap() : linesOf(o);
            Map<Product, Integer> newCommitted = d.getStatus() == OrderStatus.CANCELLED ? Collections.emptyMap() : d.getLines();
            checkStock(oldCommitted, newCommitted);

            Delivery existing = o.getDelivery();
            boolean destChanged = false;
            if (d.getFulfillment() == FulfillmentType.DELIVERY) {
                destChanged = existing == null || existing.getServiceArea() != d.getArea()
                        || !existing.getAddress().equals(d.getAddress().trim());
                if (destChanged) {
                    Validators.require(existing == null || existing.getStatus() != DeliveryStatus.OUT_FOR_DELIVERY,
                            "The destination cannot change while the order is out for delivery.");
                    deliveries.validateDestination(d.getArea(), d.getAddress());
                }
            } else if (existing != null) {
                Validators.require(existing.getStatus() != DeliveryStatus.OUT_FOR_DELIVERY,
                        "The order is out for delivery and cannot be switched to store pickup.");
            }
            // same rule as the Deliveries screen: nothing goes out without a rider / vehicle on record
            if (d.getStatus() == OrderStatus.OUT_FOR_DELIVERY && o.getStatus() != OrderStatus.OUT_FOR_DELIVERY) {
                Validators.require(existing != null && existing.hasDispatch(),
                        "Assign a rider or enter the dispatch details (rider / vehicle) on the delivery before marking "
                        + o.getCode() + " Out for Delivery.");
            }

            // all checks passed: apply the changes
            OrderStatus previousStatus = o.getStatus();
            applyStock(oldCommitted, newCommitted);
            if (itemsChanged) {
                o.setCustomer(d.getCustomer());
                o.setCustomerTag(d.getCustomer().getCustomerTag());
                o.setItems(buildItems(d));
            }
            o.setStatus(d.getStatus());
            if (clientInitiatedCancel && previousStatus != OrderStatus.CANCELLED && d.getStatus() == OrderStatus.CANCELLED) {
                o.getCustomer().incrementConsecutiveCancellations();
            } else if (previousStatus != OrderStatus.COMPLETED && d.getStatus() == OrderStatus.COMPLETED) {
                o.getCustomer().resetConsecutiveCancellations();
            }
            o.setFulfillment(d.getFulfillment());
            o.setNotes(d.getNotes().trim());
            if (d.getFulfillment() == FulfillmentType.DELIVERY) {
                if (existing == null) {
                    deliveries.attach(o, d.getArea(), d.getAddress());
                } else if (destChanged) {
                    deliveries.reroute(existing, d.getArea(), d.getAddress());
                } else if (itemsChanged) {
                    deliveries.recomputeFee(existing);
                }
            } else {
                deliveries.detach(o);
            }
            deliveries.syncFromOrder(o);
            o.calculateTotal();
            return o;
        });
    }

    /** Moves the order to the next step of its life cycle. */
    public Order advanceStatus(int id) throws ValidationException {
        requireNotAdmin(); // checked first so the admin gets the permission message, not a status one
        return Tx.run(store, () -> {
            Order o = require(id);
            requireSupplierOnOrder(o, "Only Suppliers can advance order preparation status.");
            return advanceStatusInternal(o);
        });
    }

    private Order advanceStatusInternal(Order o) throws ValidationException {
        OrderStatus next;
        switch (o.getStatus()) {
            case PENDING:
                next = OrderStatus.PREPARING;
                break;
            case PREPARING:
                next = o.getFulfillment() == FulfillmentType.DELIVERY ? OrderStatus.OUT_FOR_DELIVERY : OrderStatus.COMPLETED;
                break;
            case DIRECT_PURCHASE:
                next = OrderStatus.COMPLETED;
                break;
            case OUT_FOR_DELIVERY:
                next = OrderStatus.COMPLETED;
                break;
            case DELIVERED:
                next = OrderStatus.COMPLETED;
                break;
            default:
                throw new ValidationException(o.getCode() + " is " + o.getStatus() + " and has no further status.");
        }
        OrderDraft d = OrderDraft.from(o);
        d.setStatus(next);
        return updateInternal(o, d, false);
    }

    public Order cancel(int id) throws ValidationException {
        requireNotAdmin();
        return Tx.run(store, () -> {
            Order o = require(id);
            User u = guard.current();
            boolean clientInitiated = true;
            if (u instanceof Rider) {
                throw new ValidationException("Riders cannot cancel orders.");
            } else if (u instanceof Customer) {
                Validators.require(o.getCustomer() == u, o.getCode() + " is not one of your orders.");
                Validators.require(o.getStatus() == OrderStatus.PENDING, o.getCode() + " is " + o.getStatus()
                        + ". You can cancel only while it is Pending; contact Grovia to cancel it now.");
            } else if (u instanceof Supplier) {
                Validators.require(unitsFrom(o, (Supplier) u) > 0, o.getCode() + " has none of your products.");
                clientInitiated = false;
            } else {
                Validators.require(!guard.isStrictSession(), "Sign in to cancel orders.");
            }
            return cancelOrderInternal(o, clientInitiated);
        });
    }

    private Order cancelOrderInternal(Order o, boolean clientInitiated) throws ValidationException {
        Validators.require(o.getStatus() != OrderStatus.CANCELLED, o.getCode() + " is already cancelled.");
        Validators.require(o.getStatus() != OrderStatus.DELIVERED && o.getStatus() != OrderStatus.COMPLETED,
                "Delivered or completed orders cannot be cancelled.");
        OrderDraft d = OrderDraft.from(o);
        d.setStatus(OrderStatus.CANCELLED);
        return updateInternal(o, d, clientInitiated);
    }

    // ---------------------------------------------------------------- client role

    /** Client: their own orders, newest first. */
    public List<Order> ordersOf(Customer client) {
        List<Order> mine = new ArrayList<>();
        for (Order o : findAll()) {
            if (client != null && o.getCustomer() == client) {
                mine.add(o);
            }
        }
        mine.sort(java.util.Comparator.comparing(Order::getOrderDate).reversed());
        return mine;
    }

    /**
     * Client: places an order for themselves. Whatever the draft says, the order is theirs and
     * starts Pending; every other rule (stock, verified suppliers, wholesale and member pricing,
     * delivery distance) is the same as for the administrator.
     */
    public Order placeForClient(Customer client, OrderDraft d) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireCustomer(client,
                    "Only Client accounts can place purchase orders.",
                    "Clients can only place orders for their own account.");
            Validators.require(client != null && store.customers().exists(client.getId()), "Sign in as a client to place an order.");
            Validators.require(d != null, "No order data was provided.");
            d.setCustomer(client);
            d.setStatus(OrderStatus.PENDING);
            return createOrderInternal(d);
        });
    }

    /** Client: cancels one of their own orders, only while it is still Pending. */
    public Order cancelOwn(Customer client, int orderId) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireCustomer(client,
                    "Only Client accounts can cancel their own orders.",
                    "You can only cancel your own orders.");
            Order o = require(orderId);
            Validators.require(client != null && o.getCustomer() == client, o.getCode() + " is not one of your orders.");
            Validators.require(o.getStatus() == OrderStatus.PENDING, o.getCode() + " is " + o.getStatus()
                    + ". You can cancel only while it is Pending; contact Grovia to cancel it now.");
            return cancelOrderInternal(o, true);
        });
    }

    // ---------------------------------------------------------------- supplier role

    /** Supplier: orders that contain at least one of this supplier's products, newest first. */
    public List<Order> ordersForSupplier(Supplier supplier) {
        List<Order> list = new ArrayList<>();
        for (Order o : findAll()) {
            if (unitsFrom(o, supplier) > 0) {
                list.add(o);
            }
        }
        list.sort(java.util.Comparator.comparing(Order::getOrderDate).reversed());
        return list;
    }

    /** Units in this order that come from this supplier. */
    public int unitsFrom(Order o, Supplier supplier) {
        int units = 0;
        for (OrderItem it : o.getItems()) {
            if (supplier != null && it.getProduct() != null && it.getProduct().getSupplier() == supplier) {
                units += it.getQuantity();
            }
        }
        return units;
    }

    /** Supplier: starts preparing a Pending order that contains their products (Pending to Preparing). */
    public Order startPreparing(Supplier supplier, int orderId) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireSupplier(supplier,
                    "Only Suppliers can start preparing orders.",
                    "You can only prepare orders containing your products.");
            Order o = require(orderId);
            Validators.require(unitsFrom(o, supplier) > 0, o.getCode() + " has none of your products.");
            Validators.require(o.getStatus() == OrderStatus.PENDING, o.getCode() + " is " + o.getStatus()
                    + "; only Pending orders can start preparing.");
            return advanceStatusInternal(o);
        });
    }

    /** Supplier: prepares a Pending order (if needed) and assigns an active rider in one transaction. */
    public Order prepareAndAssignRider(Supplier supplier, int orderId, Rider rider) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireSupplier(supplier,
                    "Only Suppliers can prepare orders and assign riders.",
                    "You can only dispatch orders containing your products.");
            Order o = require(orderId);
            Validators.require(unitsFrom(o, supplier) > 0, o.getCode() + " has none of your products.");
            Validators.require(o.getFulfillment() == FulfillmentType.DELIVERY && o.getDelivery() != null,
                    o.getCode() + " is a Store Pickup order and does not need a rider.");
            if (o.getStatus() == OrderStatus.PENDING) {
                advanceStatusInternal(o);
            } else {
                Validators.require(o.getStatus() == OrderStatus.PREPARING,
                        o.getCode() + " is " + o.getStatus() + " and cannot be dispatched.");
            }
            deliveries.assignRider(supplier, o.getDelivery().getId(), rider);
            return o;
        });
    }

    /** Supplier: cancels a Pending or Preparing order (including after a Failed / Returned delivery) and restores stock. */
    public Order supplierCancel(Supplier supplier, int orderId) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireSupplier(supplier,
                    "Only Suppliers can cancel orders from their preparation queue.",
                    "You can only cancel orders containing your products.");
            Order o = require(orderId);
            Validators.require(unitsFrom(o, supplier) > 0, o.getCode() + " has none of your products.");
            Validators.require(o.getStatus() == OrderStatus.PENDING || o.getStatus() == OrderStatus.PREPARING,
                    o.getCode() + " is " + o.getStatus() + " and can no longer be cancelled.");
            Validators.require(o.getDelivery() == null || o.getDelivery().getStatus() != DeliveryStatus.OUT_FOR_DELIVERY,
                    o.getCode() + " is currently out for delivery and cannot be cancelled.");
            return cancelOrderInternal(o, false);
        });
    }

    /**
     * Supplier: marks an order containing their products as Direct Purchase (walk-in / direct pickup
     * without requiring a rider).
     */
    public Order markDirectPurchase(Supplier supplier, int orderId) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireSupplier(supplier,
                    "Only Suppliers can mark orders as Direct Purchase.",
                    "You can only update orders containing your products.");
            Order o = require(orderId);
            Validators.require(unitsFrom(o, supplier) > 0, o.getCode() + " has none of your products.");
            Validators.require(o.getFulfillment() == FulfillmentType.PICKUP || allItemsFrom(o, supplier),
                    "Multi-supplier delivery orders cannot be switched to Direct Purchase pickup by one supplier.");
            Validators.require(o.getStatus() == OrderStatus.PENDING || o.getStatus() == OrderStatus.PREPARING,
                    o.getCode() + " is " + o.getStatus() + "; only Pending or Preparing orders can become Direct Purchase.");
            Validators.require(o.getDelivery() == null || o.getDelivery().getStatus() != DeliveryStatus.OUT_FOR_DELIVERY,
                    o.getCode() + " is already out for delivery.");
            OrderDraft d = OrderDraft.from(o);
            d.setFulfillment(FulfillmentType.PICKUP);
            d.setStatus(OrderStatus.DIRECT_PURCHASE);
            return updateInternal(o, d, false);
        });
    }

    /** Supplier: completes a Direct Purchase or Pickup order (resets client consecutive cancellations). */
    public Order completeDirectPurchase(Supplier supplier, int orderId) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireSupplier(supplier,
                    "Only Suppliers can complete Direct Purchase orders.",
                    "You can only complete orders containing your products.");
            Order o = require(orderId);
            Validators.require(unitsFrom(o, supplier) > 0, o.getCode() + " has none of your products.");
            boolean eligible = o.getStatus() == OrderStatus.DIRECT_PURCHASE
                    || (o.getStatus() == OrderStatus.PREPARING && o.getFulfillment() == FulfillmentType.PICKUP);
            Validators.require(eligible, o.getCode() + " must be Direct Purchase or Preparing (Store Pickup) to complete.");
            OrderDraft d = OrderDraft.from(o);
            d.setStatus(OrderStatus.COMPLETED);
            return updateInternal(o, d, false);
        });
    }

    private boolean allItemsFrom(Order o, Supplier supplier) {
        if (supplier == null || o.getItems().isEmpty()) {
            return false;
        }
        for (OrderItem it : o.getItems()) {
            if (it.getProduct() == null || it.getProduct().getSupplier() != supplier) {
                return false;
            }
        }
        return true;
    }

    /** True if deleting this order returns its items to stock. */
    public boolean deleteRestoresStock(Order o) {
        return o.getStatus().isEditable();
    }

    @Override
    public void delete(int id) throws ValidationException {
        requireNotAdmin();
        if (guard.current() != null || guard.isStrictSession()) {
            throw new ValidationException("Orders cannot be deleted.");
        }
        Tx.run(store, () -> {
            Order o = require(id);
            Validators.require(o.getDelivery() == null || o.getDelivery().getStatus() != DeliveryStatus.OUT_FOR_DELIVERY,
                    o.getCode() + " is out for delivery and cannot be deleted.");
            if (deleteRestoresStock(o)) {
                applyStock(linesOf(o), Collections.emptyMap());
            }
            deliveries.detach(o);
            store.orders().delete(id);
            return null;
        });
    }

    // ------------------------------------------------------------------ internals

    private Order require(int id) throws ValidationException {
        return findById(id).orElseThrow(() -> new ValidationException("Order #" + id + " no longer exists."));
    }

    private void validateCommon(OrderDraft d, boolean checkOrderable) throws ValidationException {
        Validators.require(d != null, "No order data was provided.");
        Customer c = Validators.requireSelected(d.getCustomer(), "the customer placing the order");
        Validators.require(store.customers().exists(c.getId()), "The selected customer no longer exists.");
        Validators.require(!d.getLines().isEmpty(), "Add at least one product to the order.");
        for (Map.Entry<Product, Integer> e : d.getLines().entrySet()) {
            Product p = e.getKey();
            Validators.require(store.products().exists(p.getId()), "A product in the cart no longer exists.");
            Validators.requireRange(e.getValue(), 1, 100_000, "Quantity of " + p.getName());
            if (checkOrderable) {
                Validators.require(p.getSupplier() != null && p.getSupplier().isVerified(),
                        p.getName() + " is supplied by an unverified supplier and cannot be ordered.");
                Validators.require(p.isRegistered(),
                        p.getName() + " has been deregistered by its supplier and cannot be ordered.");
            }
        }
        Validators.requireSelected(d.getFulfillment(), "a fulfillment type");
        Validators.requireSelected(d.getStatus(), "an order status");
        if (d.getFulfillment() == FulfillmentType.PICKUP) {
            Validators.require(d.getStatus() != OrderStatus.OUT_FOR_DELIVERY && d.getStatus() != OrderStatus.DELIVERED,
                    "Store pickup orders cannot be Out for Delivery or Delivered. Use Completed instead.");
        }
        d.setNotes(Validators.optionalText(d.getNotes(), "Notes", 300));
        d.setAddress(d.getAddress() == null ? "" : d.getAddress().trim());
    }

    /** Insufficient stock blocks the order (scope: the system will NOT allow it). */
    private void checkStock(Map<Product, Integer> oldQty, Map<Product, Integer> newQty) throws ValidationException {
        Set<Product> all = new LinkedHashSet<>(oldQty.keySet());
        all.addAll(newQty.keySet());
        for (Product p : all) {
            int extra = newQty.getOrDefault(p, 0) - oldQty.getOrDefault(p, 0);
            if (extra > p.getStockQuantity()) {
                int available = p.getStockQuantity() + oldQty.getOrDefault(p, 0);
                throw new ValidationException("Insufficient stock for " + p.getName() + ": " + newQty.getOrDefault(p, 0)
                        + " requested but only " + available + " " + p.getUnit() + " available.");
            }
        }
    }

    private void applyStock(Map<Product, Integer> oldQty, Map<Product, Integer> newQty) {
        Set<Product> all = new LinkedHashSet<>(oldQty.keySet());
        all.addAll(newQty.keySet());
        for (Product p : all) {
            int delta = newQty.getOrDefault(p, 0) - oldQty.getOrDefault(p, 0);
            p.setStockQuantity(p.getStockQuantity() - delta);
        }
    }

    private List<OrderItem> buildItems(OrderDraft d) {
        List<OrderItem> items = new ArrayList<>();
        for (Map.Entry<Product, Integer> e : d.getLines().entrySet()) {
            OrderItem item = priceLine(e.getKey(), e.getValue(), d.getCustomer());
            item.setOrderItemId(store.nextOrderItemId());
            items.add(item);
        }
        return items;
    }

    private static Map<Product, Integer> linesOf(Order o) {
        Map<Product, Integer> m = new LinkedHashMap<>();
        for (OrderItem i : o.getItems()) {
            m.merge(i.getProduct(), i.getQuantity(), Integer::sum);
        }
        return m;
    }

    private static boolean sameLines(Order o, Map<Product, Integer> lines) {
        return linesOf(o).equals(lines);
    }
}
