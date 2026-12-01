package com.javarice.gwds.service;

/**
 * Read-only preview of a delivery fee, used by forms before a record is saved.
 */
public class DeliveryQuote {

    private final boolean withinServiceArea;
    private final String message;
    private final double distanceKm;
    private final double feeBeforeDiscount;
    private final double discountAmount;
    private final double fee;

    public DeliveryQuote(boolean withinServiceArea, String message, double distanceKm,
                         double feeBeforeDiscount, double discountAmount, double fee) {
        this.withinServiceArea = withinServiceArea;
        this.message = message;
        this.distanceKm = distanceKm;
        this.feeBeforeDiscount = feeBeforeDiscount;
        this.discountAmount = discountAmount;
        this.fee = fee;
    }

    public boolean isWithinServiceArea() {
        return withinServiceArea;
    }

    public String getMessage() {
        return message;
    }

    public double getDistanceKm() {
        return distanceKm;
    }

    public double getFeeBeforeDiscount() {
        return feeBeforeDiscount;
    }

    public double getDiscountAmount() {
        return discountAmount;
    }

    public double getFee() {
        return fee;
    }
}
