package com.javarice.gwds.model;

public enum FulfillmentType {
    DELIVERY("Delivery"),
    PICKUP("Store Pickup");

    private final String label;

    FulfillmentType(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
