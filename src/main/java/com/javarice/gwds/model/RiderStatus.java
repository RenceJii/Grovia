package com.javarice.gwds.model;

/**
 * Availability status of a delivery rider.
 */
public enum RiderStatus {
    ACTIVE("Active"),
    OFF_DUTY("Off-Duty"),
    SICK_LEAVE("Sick Leave"),
    LEAVE("Leave");

    private final String label;

    RiderStatus(String label) {
        this.label = label;
    }

    public boolean isAvailable() {
        return this == ACTIVE;
    }

    @Override
    public String toString() {
        return label;
    }
}
