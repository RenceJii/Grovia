package com.javarice.gwds.model;

public enum DeliveryStatus {
    PENDING("Pending Dispatch"),
    OUT_FOR_DELIVERY("Out for Delivery"),
    DELIVERED("Delivered"),
    FAILED("Failed / Returned");

    private final String label;

    DeliveryStatus(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
