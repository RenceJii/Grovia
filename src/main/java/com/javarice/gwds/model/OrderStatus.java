package com.javarice.gwds.model;

public enum OrderStatus {
    PENDING("Pending"),
    PREPARING("Preparing"),
    DIRECT_PURCHASE("Direct Purchase"),
    OUT_FOR_DELIVERY("Out for Delivery"),
    DELIVERED("Delivered"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    /** Items, quantities and customer can only change before the order is dispatched. */
    public boolean isEditable() {
        return this == PENDING || this == PREPARING;
    }

    /** Delivered, Completed and Cancelled orders need no more work and go to Order History. */
    public boolean isFinished() {
        return this == DELIVERED || this == COMPLETED || this == CANCELLED;
    }

    @Override
    public String toString() {
        return label;
    }
}
