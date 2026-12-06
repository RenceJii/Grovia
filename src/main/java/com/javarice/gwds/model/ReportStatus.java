package com.javarice.gwds.model;

/**
 * Where an issue report stands: the reporter files it Open, the administrator moves it along.
 */
public enum ReportStatus {
    OPEN("Open"),
    IN_PROGRESS("In Progress"),
    RESOLVED("Resolved");

    private final String label;

    ReportStatus(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
