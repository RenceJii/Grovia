package com.javarice.gwds.model;

import java.time.LocalDateTime;

/**
 * Delivery rider (class diagram: Rider extends User). Suppliers assign deliveries to a
 * rider; the rider signs in to update availability status and mark deliveries Out for Delivery and Delivered.
 */
public class Rider extends User {

    private String contactNumber = "";
    /** Vehicle type, for example "Motorcycle", "Van", "Truck". */
    private String vehicleType = "";
    /** Plate number, for example "XRM-1188". */
    private String plateNumber = "";
    /** Combined vehicle label kept in sync for display and backward compatibility. */
    private String vehicle = "";
    private RiderStatus status = RiderStatus.ACTIVE;
    private LocalDateTime statusUpdatedAt = LocalDateTime.now();

    @Override
    public String getRole() {
        return "Rider";
    }

    /** Dispatch line recorded on a delivery when this rider takes it. */
    public String dispatchLabel() {
        String v = getVehicle();
        return "Rider: " + getFullName() + (v.isBlank() ? "" : "  |  " + v);
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public void setContactNumber(String contactNumber) {
        this.contactNumber = contactNumber;
    }

    public String getVehicleType() {
        return vehicleType;
    }

    public void setVehicleType(String vehicleType) {
        this.vehicleType = vehicleType == null ? "" : vehicleType.trim();
        syncVehicleLabel();
    }

    public String getPlateNumber() {
        return plateNumber;
    }

    public void setPlateNumber(String plateNumber) {
        this.plateNumber = plateNumber == null ? "" : plateNumber.trim();
        syncVehicleLabel();
    }

    private void syncVehicleLabel() {
        if (!vehicleType.isBlank() || !plateNumber.isBlank()) {
            this.vehicle = (vehicleType + " " + plateNumber).trim();
        }
    }

    public String getVehicle() {
        if (!vehicle.isBlank()) {
            return vehicle;
        }
        return (vehicleType + " " + plateNumber).trim();
    }

    public void setVehicle(String vehicle) {
        this.vehicle = vehicle == null ? "" : vehicle.trim();
        if (!this.vehicle.isBlank() && vehicleType.isBlank() && plateNumber.isBlank()) {
            int space = this.vehicle.lastIndexOf(' ');
            if (space > 0) {
                this.vehicleType = this.vehicle.substring(0, space).trim();
                this.plateNumber = this.vehicle.substring(space + 1).trim();
            } else {
                this.vehicleType = this.vehicle;
            }
        }
    }

    public RiderStatus getStatus() {
        return status;
    }

    public void setStatus(RiderStatus status) {
        RiderStatus next = status == null ? RiderStatus.ACTIVE : status;
        if (this.status != next) {
            this.status = next;
            this.statusUpdatedAt = LocalDateTime.now();
        }
    }

    /** Loading from the database: restores status and timestamp without overwriting statusUpdatedAt. */
    public void restoreStatus(RiderStatus status, LocalDateTime statusUpdatedAt) {
        this.status = status == null ? RiderStatus.ACTIVE : status;
        this.statusUpdatedAt = statusUpdatedAt == null ? LocalDateTime.now() : statusUpdatedAt;
    }

    public LocalDateTime getStatusUpdatedAt() {
        return statusUpdatedAt;
    }

    public void setStatusUpdatedAt(LocalDateTime statusUpdatedAt) {
        this.statusUpdatedAt = statusUpdatedAt == null ? LocalDateTime.now() : statusUpdatedAt;
    }

    public boolean isActive() {
        return status == RiderStatus.ACTIVE;
    }

    public void setActive(boolean active) {
        setStatus(active ? RiderStatus.ACTIVE : RiderStatus.OFF_DUTY);
    }

    @Override
    public String toString() {
        String v = getVehicle();
        return getFullName() + (v.isBlank() ? "" : "  •  " + v);
    }
}
