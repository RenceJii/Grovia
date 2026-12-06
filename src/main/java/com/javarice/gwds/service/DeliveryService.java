package com.javarice.gwds.service;

import com.javarice.gwds.data.DataStore;
import com.javarice.gwds.model.Administrator;
import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.Delivery;
import com.javarice.gwds.model.DeliverySettings;
import com.javarice.gwds.model.DeliveryStatus;
import com.javarice.gwds.model.FulfillmentType;
import com.javarice.gwds.model.Order;
import com.javarice.gwds.model.OrderItem;
import com.javarice.gwds.model.OrderStatus;
import com.javarice.gwds.model.Rider;
import com.javarice.gwds.model.ServiceArea;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.model.User;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * C.R.U.D. for delivery records plus Cebu City service-area validation and
 * distance-based fee computation (Use case 3).
 */
public class DeliveryService implements CrudService<Delivery, DeliveryDraft> {

    private final DataStore store;
    private final RoleGuard guard = new RoleGuard();

    public DeliveryService(DataStore store) {
        this.store = store;
    }

    void configureGuard(java.util.function.Supplier<User> user, java.util.function.BooleanSupplier strict) {
        guard.configure(user, strict);
    }

    /** Administrators oversee deliveries; suppliers assign riders and riders update them. */
    private void requireNotAdmin() throws ValidationException {
        Validators.require(!(guard.current() instanceof Administrator),
                "Administrators cannot schedule, change, or delete deliveries. Suppliers assign riders and riders update deliveries.");
    }

    private static boolean hasSupplierProduct(Order o, Supplier supplier) {
        if (o == null || supplier == null) {
            return false;
        }
        for (OrderItem it : o.getItems()) {
            if (it.getProduct() != null && it.getProduct().getSupplier() == supplier) {
                return true;
            }
        }
        return false;
    }

    private DeliverySettings settings() {
        return store.deliverySettings();
    }

    // ------------------------------------------------------------------ quoting / validation

    public DeliveryQuote quote(ServiceArea area, boolean member) {
        return quote(area, member, 0.0);
    }

    public DeliveryQuote quote(ServiceArea area, Customer customer) {
        boolean member = customer != null && customer.isMember();
        double extra = member && customer.getMembershipTier() != null
                ? customer.getMembershipTier().getExtraDeliveryDiscountPercent() : 0.0;
        return quote(area, member, extra);
    }

    public DeliveryQuote quote(ServiceArea area, boolean member, double extraTierDiscountPercent) {
        if (area == null) {
            return new DeliveryQuote(false, "Select a barangay to compute the delivery fee.", 0, 0, 0, 0);
        }
        Delivery probe = new Delivery();
        probe.setServiceArea(area);
        double fee = probe.computeDeliveryFee(settings(), member, extraTierDiscountPercent);
        boolean within = probe.isWithinCebuCity(settings().getMaxDistanceKm());
        String msg;
        if (!area.isActive()) {
            msg = area.getBarangay() + " is currently not served.";
        } else if (!within) {
            msg = String.format("%.1f km exceeds the %.1f km delivery limit.", area.getDistanceKm(), settings().getMaxDistanceKm());
        } else {
            msg = String.format("%.1f km from hub", area.getDistanceKm());
        }
        return new DeliveryQuote(within, msg, probe.getDistanceKm(), probe.getFeeBeforeDiscount(),
                probe.getMemberDiscountAmount(), fee);
    }

    /** Rejects destinations outside the designated Cebu City service area. */
    public void validateDestination(ServiceArea area, String address) throws ValidationException {
        Validators.requireSelected(area, "the delivery barangay");
        Validators.require(store.serviceAreas().exists(area.getId()), "The selected barangay no longer exists.");
        Validators.require(area.isActive(), "Barangay " + area.getBarangay()
                + " is currently not in the active service area. Delivery cannot be accepted.");
        Delivery probe = new Delivery();
        probe.setServiceArea(area);
        Validators.require(probe.isWithinCebuCity(settings().getMaxDistanceKm()), String.format(
                "%s is %.1f km from the hub, beyond the %.1f km delivery limit. The delivery request cannot be accepted.",
                area.getBarangay(), area.getDistanceKm(), settings().getMaxDistanceKm()));
        Validators.requireText(address, "Delivery address", 150);
    }

    // ------------------------------------------------------------------ helpers used by OrderService

    Delivery attach(Order order, ServiceArea area, String address) {
        Delivery d = new Delivery();
        d.setOrder(order);
        d.setServiceArea(area);
        d.setAddress(address.trim());
        d.setStatus(DeliveryStatus.PENDING);
        double extraTier = order.getCustomer().getMembershipTier() == null ? 0.0
                : order.getCustomer().getMembershipTier().getExtraDeliveryDiscountPercent();
        d.computeDeliveryFee(settings(), order.getCustomer().isMember(), extraTier);
        store.deliveries().insert(d);
        order.setDelivery(d);
        order.setFulfillment(FulfillmentType.DELIVERY);
        return d;
    }

    void reroute(Delivery d, ServiceArea area, String address) {
        d.setServiceArea(area);
        d.setAddress(address.trim());
        recomputeFee(d);
    }

    void recomputeFee(Delivery d) {
        double extraTier = d.getOrder().getCustomer().getMembershipTier() == null ? 0.0
                : d.getOrder().getCustomer().getMembershipTier().getExtraDeliveryDiscountPercent();
        d.computeDeliveryFee(settings(), d.getOrder().getCustomer().isMember(), extraTier);
        d.setLastUpdated(LocalDateTime.now());
    }

    void detach(Order order) {
        if (order.getDelivery() != null) {
            store.deliveries().delete(order.getDelivery().getId());
            order.setDelivery(null);
        }
    }

    /** Keeps the delivery status in step with an order status change. */
    void syncFromOrder(Order o) {
        Delivery d = o.getDelivery();
        if (d == null) {
            return;
        }
        DeliveryStatus target;
        switch (o.getStatus()) {
            case OUT_FOR_DELIVERY:
                target = DeliveryStatus.OUT_FOR_DELIVERY;
                break;
            case DELIVERED:
            case COMPLETED:
                target = DeliveryStatus.DELIVERED;
                break;
            case CANCELLED:
                target = DeliveryStatus.FAILED;
                break;
            default:
                target = DeliveryStatus.PENDING;
        }
        if (d.getStatus() != target) {
            d.setStatus(target);
            d.setLastUpdated(LocalDateTime.now());
        }
    }

    /** Keeps the order status in step with a delivery status change. */
    private void syncToOrder(Delivery d) {
        Order o = d.getOrder();
        switch (d.getStatus()) {
            case OUT_FOR_DELIVERY:
                o.setStatus(OrderStatus.OUT_FOR_DELIVERY);
                break;
            case DELIVERED:
                o.setStatus(OrderStatus.COMPLETED);
                if (o.getCustomer() != null) {
                    o.getCustomer().resetConsecutiveCancellations();
                }
                break;
            case PENDING:
            case FAILED:
                if (o.getStatus() == OrderStatus.OUT_FOR_DELIVERY || o.getStatus() == OrderStatus.DELIVERED
                        || o.getStatus() == OrderStatus.COMPLETED) {
                    o.setStatus(OrderStatus.PREPARING);
                }
                break;
            default:
                break;
        }
    }

    // ------------------------------------------------------------------ C.R.U.D.

    /** Orders that can receive a new delivery record (no delivery yet and not closed). */
    public List<Order> ordersWithoutDelivery() {
        List<Order> list = store.orders().findAll();
        list.removeIf(o -> o.getDelivery() != null || !o.getStatus().isEditable());
        return list;
    }

    @Override
    public Delivery create(DeliveryDraft draft) throws ValidationException {
        requireNotAdmin();
        return Tx.run(store, () -> {
            Validators.require(draft != null, "No delivery data was provided.");
            Order o = Validators.requireSelected(draft.getOrder(), "the order to deliver");
            User u = guard.current();
            if (u != null) {
                Validators.require(u instanceof Supplier, "Only Suppliers can schedule deliveries.");
                Validators.require(hasSupplierProduct(o, (Supplier) u), o.getCode() + " has none of your products.");
            } else {
                Validators.require(!guard.isStrictSession(), "Sign in as a supplier to schedule deliveries.");
            }
            Validators.require(store.orders().exists(o.getId()), "The selected order no longer exists.");
            Validators.require(o.getDelivery() == null, o.getCode() + " already has a delivery record ("
                    + (o.getDelivery() == null ? "" : o.getDelivery().getCode()) + ").");
            Validators.require(o.getStatus().isEditable(), "Deliveries can only be scheduled for Pending or Preparing orders.");
            validateDestination(draft.getArea(), draft.getAddress());
            Validators.requireSelected(draft.getStatus(), "a delivery status");
            Validators.require(draft.getStatus() == DeliveryStatus.PENDING || draft.getStatus() == DeliveryStatus.OUT_FOR_DELIVERY,
                    "A new delivery can only start as Pending Dispatch or Out for Delivery.");
            String dispatch = Validators.optionalText(draft.getDispatchDetails(), "Dispatch details", 120);
            Rider rider = checkRider(draft.getRider());
            if (draft.getStatus() == DeliveryStatus.OUT_FOR_DELIVERY) {
                Validators.require(rider != null || !dispatch.isEmpty(),
                        "Assign a rider or enter the dispatch details (rider / vehicle) before marking Out for Delivery.");
            }
            Delivery d = attach(o, draft.getArea(), draft.getAddress());
            d.setDispatchDetails(dispatch);
            d.setRider(rider);
            d.setStatus(draft.getStatus());
            syncToOrder(d);
            o.calculateTotal();
            return d;
        });
    }

    @Override
    public List<Delivery> findAll() {
        return store.deliveries().findAll();
    }

    @Override
    public Optional<Delivery> findById(int id) {
        return store.deliveries().findById(id);
    }

    @Override
    public Delivery update(int id, DeliveryDraft draft) throws ValidationException {
        requireNotAdmin();
        return Tx.run(store, () -> {
            Delivery d = require(id);
            User u = guard.current();
            if (u instanceof com.javarice.gwds.model.Customer) {
                throw new ValidationException("Clients cannot update deliveries.");
            } else if (u instanceof Rider) {
                Validators.require(d.getRider() != null && d.getRider().getId() == u.getId(),
                        d.getCode() + " is not assigned to you.");
                Validators.require(draft != null && draft.getRider() != null && draft.getRider().getId() == u.getId(),
                        "Riders cannot reassign deliveries.");
                return riderUpdateInternal((Rider) u, d, draft.getStatus(), null);
            } else if (u instanceof Supplier) {
                Validators.require(hasSupplierProduct(d.getOrder(), (Supplier) u),
                        d.getOrder().getCode() + " has none of your products.");
            } else {
                Validators.require(!guard.isStrictSession(), "Sign in to update deliveries.");
            }
            return updateInternal(d, draft);
        });
    }

    private Delivery updateInternal(Delivery d, DeliveryDraft draft) throws ValidationException {
        return Tx.run(store, () -> {
            Validators.require(draft != null, "No delivery data was provided.");
            Order o = d.getOrder();
            Validators.requireSelected(draft.getStatus(), "a delivery status");
            boolean destChanged = draft.getArea() != d.getServiceArea()
                    || !d.getAddress().equals(draft.getAddress() == null ? "" : draft.getAddress().trim());
            if (destChanged) {
                Validators.require(d.getStatus() != DeliveryStatus.DELIVERED, "The destination of a completed delivery cannot be changed.");
                validateDestination(draft.getArea(), draft.getAddress());
            }
            String dispatch = Validators.optionalText(draft.getDispatchDetails(), "Dispatch details", 120);
            Rider rider = checkRider(draft.getRider());
            if (draft.getStatus() == DeliveryStatus.OUT_FOR_DELIVERY) {
                Validators.require(rider != null || !dispatch.isEmpty(),
                        "Assign a rider or enter the dispatch details (rider / vehicle) before marking Out for Delivery.");
            }
            if (o.getStatus() == OrderStatus.CANCELLED) {
                Validators.require(draft.getStatus() == DeliveryStatus.FAILED,
                        o.getCode() + " is cancelled; its delivery can only be marked Failed / Returned.");
            }
            if (destChanged) {
                reroute(d, draft.getArea(), draft.getAddress());
            }
            d.setDispatchDetails(dispatch);
            d.setRider(rider);
            if (d.getStatus() != draft.getStatus()) {
                d.setStatus(draft.getStatus());
                d.setLastUpdated(LocalDateTime.now());
                syncToOrder(d);
            }
            o.calculateTotal();
            return d;
        });
    }

    public Delivery updateStatus(int id, DeliveryStatus status) throws ValidationException {
        requireNotAdmin();
        return Tx.run(store, () -> {
            Delivery d = require(id);
            User u = guard.current();
            if (u instanceof com.javarice.gwds.model.Customer) {
                throw new ValidationException("Clients cannot update delivery status.");
            } else if (u instanceof Rider) {
                return riderUpdateInternal((Rider) u, d, status, null);
            } else if (u instanceof Supplier) {
                Validators.require(hasSupplierProduct(d.getOrder(), (Supplier) u),
                        d.getOrder().getCode() + " has none of your products.");
            } else {
                Validators.require(!guard.isStrictSession(), "Sign in to update delivery status.");
            }
            DeliveryDraft draft = DeliveryDraft.from(d);
            draft.setStatus(status);
            return updateInternal(d, draft);
        });
    }

    @Override
    public void delete(int id) throws ValidationException {
        requireNotAdmin();
        if (guard.current() != null || guard.isStrictSession()) {
            throw new ValidationException("Deliveries cannot be deleted by user accounts.");
        }
        Tx.run(store, () -> {
            Delivery d = require(id);
            Validators.require(d.getStatus() != DeliveryStatus.OUT_FOR_DELIVERY,
                    d.getCode() + " is currently out for delivery and cannot be deleted. Mark it Delivered or Failed first.");
            Order o = d.getOrder();
            store.deliveries().delete(id);
            o.setDelivery(null);
            o.setFulfillment(FulfillmentType.PICKUP);
            if (o.getStatus() == OrderStatus.DELIVERED) {
                o.setStatus(OrderStatus.COMPLETED);
            }
            o.calculateTotal();
            return null;
        });
    }

    // ---------------------------------------------------------------- rider role

    /** Rider: the deliveries assigned to this rider, most recently updated first. */
    public List<Delivery> assignedTo(Rider rider) {
        List<Delivery> mine = new java.util.ArrayList<>();
        for (Delivery d : findAll()) {
            if (rider != null && d.getRider() == rider) {
                mine.add(d);
            }
        }
        mine.sort(java.util.Comparator.comparing(Delivery::getLastUpdated).reversed());
        return mine;
    }

    /**
     * Rider: moves one of their own deliveries along. Pending Dispatch can go Out for Delivery;
     * Out for Delivery can become Delivered or Failed / Returned. Anything else is refused, and a
     * rider can never touch a delivery assigned to someone else.
     */
    public Delivery riderUpdate(Rider rider, int deliveryId, DeliveryStatus target) throws ValidationException {
        return riderUpdate(rider, deliveryId, target, null);
    }

    /**
     * Rider: moves one of their own deliveries along, optionally appending a Proof-of-Delivery
     * note or failure reason into dispatch details.
     */
    public Delivery riderUpdate(Rider rider, int deliveryId, DeliveryStatus target, String note) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireRider(rider,
                    "Only Riders can update delivery progress.",
                    "You can only update deliveries assigned to you.");
            return riderUpdateInternal(rider, require(deliveryId), target, note);
        });
    }

    private Delivery riderUpdateInternal(Rider rider, Delivery d, DeliveryStatus target, String note) throws ValidationException {
        Validators.require(rider != null && d.getRider() == rider, d.getCode() + " is not assigned to you.");
        boolean allowed = (d.getStatus() == DeliveryStatus.PENDING && target == DeliveryStatus.OUT_FOR_DELIVERY)
                || (d.getStatus() == DeliveryStatus.OUT_FOR_DELIVERY
                    && (target == DeliveryStatus.DELIVERED || target == DeliveryStatus.FAILED));
        Validators.require(allowed, d.getCode() + " is " + d.getStatus() + " and cannot be marked " + target + ".");
        if (target == DeliveryStatus.OUT_FOR_DELIVERY) {
            Order o = d.getOrder();
            Validators.require(o.getStatus() == OrderStatus.PREPARING,
                    o.getCode() + " is " + o.getStatus() + ". Its supplier must prepare it before it goes out.");
        }
        DeliveryDraft draft = DeliveryDraft.from(d);
        draft.setStatus(target);
        if (note != null && !note.isBlank()) {
            String base = d.getRider() != null ? d.getRider().dispatchLabel() : draft.getDispatchDetails();
            String tag = target == DeliveryStatus.FAILED ? "Failed: " : "POD: ";
            draft.setDispatchDetails(trimTo(base + " | " + tag + note.trim(), 120));
        }
        return updateInternal(d, draft);
    }

    /** Supplier: assigns an active rider to a pending or failed/returned delivery for re-dispatch. */
    public Delivery assignRider(Supplier supplier, int deliveryId, Rider rider) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireSupplier(supplier,
                    "Only Suppliers can assign riders to deliveries.",
                    "You can only assign riders to orders with your products.");
            Delivery d = require(deliveryId);
            Validators.require(supplier != null, "Sign in as a supplier to assign a rider.");
            Validators.require(hasSupplierProduct(d.getOrder(), supplier), d.getOrder().getCode() + " has none of your products.");
            Validators.require(d.getStatus() == DeliveryStatus.PENDING || d.getStatus() == DeliveryStatus.FAILED,
                    d.getCode() + " is " + d.getStatus() + "; riders can only be assigned while Pending Dispatch or Failed / Returned.");
            Rider chosen = Validators.requireSelected(rider, "an active rider");
            checkRider(chosen);
            d.setRider(chosen);
            d.setDispatchDetails(trimTo(chosen.dispatchLabel(), 120));
            if (d.getStatus() == DeliveryStatus.FAILED) {
                d.setStatus(DeliveryStatus.PENDING);
            }
            d.setLastUpdated(LocalDateTime.now());
            return d;
        });
    }

    private static String trimTo(String text, int max) {
        if (text == null) {
            return "";
        }
        String t = text.trim();
        return t.length() <= max ? t : t.substring(0, max - 1) + "…";
    }

    /** A rider on a delivery must still exist and be active; null means no rider yet. */
    private Rider checkRider(Rider rider) throws ValidationException {
        if (rider == null) {
            return null;
        }
        Validators.require(store.riders().exists(rider.getId()), "The selected rider no longer exists.");
        Validators.require(rider.isActive(), rider.getFullName() + " is inactive and cannot take deliveries.");
        return rider;
    }

    private Delivery require(int id) throws ValidationException {
        return findById(id).orElseThrow(() -> new ValidationException("Delivery #" + id + " no longer exists."));
    }
}
