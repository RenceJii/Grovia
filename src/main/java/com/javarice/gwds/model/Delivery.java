package com.javarice.gwds.model;

import java.time.LocalDateTime;

/**
 * Delivery record of an order (class diagram: Delivery; Order 1 to 0..1 Delivery).
 */
public class Delivery implements Identifiable {

    private int deliveryId;
    private Order order;
    private ServiceArea serviceArea;
    private String address = "";
    private double distanceKm;
    private double feeBeforeDiscount;
    private double memberDiscountAmount;
    private double deliveryFee;
    private DeliveryStatus status = DeliveryStatus.PENDING;
    private String dispatchDetails = "";
    private Rider rider;
    private LocalDateTime lastUpdated = LocalDateTime.now();

    public Delivery() {
    }

    /** The destination is an active Cebu City barangay within the maximum distance. */
    public boolean isWithinCebuCity(double maxDistanceKm) {
        return serviceArea != null && serviceArea.isActive() && serviceArea.getDistanceKm() <= maxDistanceKm;
    }

    /**
     * Distance-based fee: base fee + (rate per km x distance). Members receive the
     * configured delivery discount; non-members never do.
     */
    public double computeDeliveryFee(DeliverySettings settings, boolean member) {
        return computeDeliveryFee(settings, member, 0.0);
    }

    /**
     * Distance-based fee with optional membership tier bonus delivery discount (for Silver / Gold members).
     */
    public double computeDeliveryFee(DeliverySettings settings, boolean member, double extraTierDiscountPercent) {
        distanceKm = serviceArea == null ? 0 : serviceArea.getDistanceKm();
        feeBeforeDiscount = round(settings.getBaseFee() + settings.getRatePerKm() * distanceKm);
        double pct = member ? Math.min(100.0, settings.getMemberDeliveryDiscountPercent() + Math.max(0.0, extraTierDiscountPercent)) : 0.0;
        memberDiscountAmount = member ? round(feeBeforeDiscount * pct / 100.0) : 0;
        deliveryFee = round(feeBeforeDiscount - memberDiscountAmount);
        return deliveryFee;
    }

    private static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    @Override
    public int getId() {
        return deliveryId;
    }

    @Override
    public void setId(int id) {
        this.deliveryId = id;
    }

    public String getCode() {
        return "DLV-" + deliveryId;
    }

    public String getBarangay() {
        return serviceArea == null ? "" : serviceArea.getBarangay();
    }

    public Order getOrder() {
        return order;
    }

    public void setOrder(Order order) {
        this.order = order;
    }

    public ServiceArea getServiceArea() {
        return serviceArea;
    }

    public void setServiceArea(ServiceArea serviceArea) {
        this.serviceArea = serviceArea;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public double getDistanceKm() {
        return distanceKm;
    }

    public double getFeeBeforeDiscount() {
        return feeBeforeDiscount;
    }

    public double getMemberDiscountAmount() {
        return memberDiscountAmount;
    }

    public double getDeliveryFee() {
        return deliveryFee;
    }

    public DeliveryStatus getStatus() {
        return status;
    }

    public void setStatus(DeliveryStatus status) {
        this.status = status;
    }

    public String getDispatchDetails() {
        return dispatchDetails;
    }

    public void setDispatchDetails(String dispatchDetails) {
        this.dispatchDetails = dispatchDetails;
    }

    /** Rider assigned to this delivery (class diagram: Rider 1 to 0..* Delivery); null if none yet. */
    public Rider getRider() {
        return rider;
    }

    public void setRider(Rider rider) {
        this.rider = rider;
    }

    /** True when a rider is assigned or dispatch details were entered: required to go out. */
    public boolean hasDispatch() {
        return rider != null || !dispatchDetails.isBlank();
    }

    /**
     * Loading from the database: the fee as it was recorded. Recorded fees keep their amounts
     * when the fee settings change later, so they are restored, not recomputed.
     */
    public void restoreFee(double distanceKm, double feeBeforeDiscount, double memberDiscountAmount, double deliveryFee) {
        this.distanceKm = distanceKm;
        this.feeBeforeDiscount = feeBeforeDiscount;
        this.memberDiscountAmount = memberDiscountAmount;
        this.deliveryFee = deliveryFee;
    }

    public LocalDateTime getLastUpdated() {
        return lastUpdated;
    }

    public void setLastUpdated(LocalDateTime lastUpdated) {
        this.lastUpdated = lastUpdated;
    }
}
