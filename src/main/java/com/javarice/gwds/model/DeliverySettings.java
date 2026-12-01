package com.javarice.gwds.model;

/**
 * Configuration of the distance-based delivery fee and the service distance limit.
 */
public class DeliverySettings {

    private double baseFee;
    private double ratePerKm;
    private double maxDistanceKm;
    private double memberDeliveryDiscountPercent;

    public DeliverySettings(double baseFee, double ratePerKm, double maxDistanceKm, double memberDeliveryDiscountPercent) {
        this.baseFee = baseFee;
        this.ratePerKm = ratePerKm;
        this.maxDistanceKm = maxDistanceKm;
        this.memberDeliveryDiscountPercent = memberDeliveryDiscountPercent;
    }

    public DeliverySettings copy() {
        return new DeliverySettings(baseFee, ratePerKm, maxDistanceKm, memberDeliveryDiscountPercent);
    }

    public double getBaseFee() {
        return baseFee;
    }

    public void setBaseFee(double baseFee) {
        this.baseFee = baseFee;
    }

    public double getRatePerKm() {
        return ratePerKm;
    }

    public void setRatePerKm(double ratePerKm) {
        this.ratePerKm = ratePerKm;
    }

    public double getMaxDistanceKm() {
        return maxDistanceKm;
    }

    public void setMaxDistanceKm(double maxDistanceKm) {
        this.maxDistanceKm = maxDistanceKm;
    }

    public double getMemberDeliveryDiscountPercent() {
        return memberDeliveryDiscountPercent;
    }

    public void setMemberDeliveryDiscountPercent(double memberDeliveryDiscountPercent) {
        this.memberDeliveryDiscountPercent = memberDeliveryDiscountPercent;
    }
}
