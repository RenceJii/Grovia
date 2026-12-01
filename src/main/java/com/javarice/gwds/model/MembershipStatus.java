package com.javarice.gwds.model;

public enum MembershipStatus {
    NONE("Non-member"),
    PENDING("Pending Verification"),
    APPROVED("Member"),
    DENIED("Denied");

    private final String label;

    MembershipStatus(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
