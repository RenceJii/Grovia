package com.javarice.gwds.model;

/**
 * Delivery rider (class diagram: Rider extends User). The administrator assigns deliveries to a
 * rider; the rider signs in to see them and mark them Out for Delivery and Delivered.
 */
public class Rider extends User {

    private String contactNumber = "";
    /** Vehicle and plate, for example "Motorcycle ABC-1234". */
    private String vehicle = "";
    private boolean active = true;

    @Override
    public String getRole() {
        return "Rider";
    }

    /** Dispatch line recorded on a delivery when this rider takes it. */
    public String dispatchLabel() {
        return "Rider: " + getFullName() + (vehicle.isBlank() ? "" : "  |  " + vehicle);
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public void setContactNumber(String contactNumber) {
        this.contactNumber = contactNumber;
    }

    public String getVehicle() {
        return vehicle;
    }

    public void setVehicle(String vehicle) {
        this.vehicle = vehicle;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    @Override
    public String toString() {
        return getFullName() + (vehicle.isBlank() ? "" : "  •  " + vehicle);
    }
}
