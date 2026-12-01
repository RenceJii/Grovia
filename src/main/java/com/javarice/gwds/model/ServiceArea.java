package com.javarice.gwds.model;

/**
 * A Cebu City barangay served by deliveries, with its distance from the fulfillment hub.
 */
public class ServiceArea implements Identifiable {

    public static final String[] DISTRICTS = {"North District", "South District"};

    private int areaId;
    private String barangay = "";
    private String district = DISTRICTS[0];
    private double distanceKm;
    private boolean active = true;

    public ServiceArea() {
    }

    @Override
    public int getId() {
        return areaId;
    }

    @Override
    public void setId(int id) {
        this.areaId = id;
    }

    public String getBarangay() {
        return barangay;
    }

    public void setBarangay(String barangay) {
        this.barangay = barangay;
    }

    public String getDistrict() {
        return district;
    }

    public void setDistrict(String district) {
        this.district = district;
    }

    public double getDistanceKm() {
        return distanceKm;
    }

    public void setDistanceKm(double distanceKm) {
        this.distanceKm = distanceKm;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    @Override
    public String toString() {
        return barangay + "  (" + String.format("%.1f", distanceKm) + " km)" + (active ? "" : "  - inactive");
    }
}
