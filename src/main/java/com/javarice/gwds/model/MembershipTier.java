package com.javarice.gwds.model;

/**
 * Wholesale membership tier for client accounts.
 * Base member pricing and delivery discounts apply once MembershipStatus is APPROVED;
 * Silver and Gold tiers add extra product and delivery perks on top.
 */
public enum MembershipTier {
    STANDARD("Standard", 0.0, 0.0, "Standard retail and wholesale pricing tiers."),
    SILVER("Silver", 2.0, 5.0, "Extra 2% product discount and 5% extra delivery discount when approved."),
    GOLD("Gold", 5.0, 10.0, "Extra 5% product discount, 10% extra delivery discount, and priority dispatch.");

    private final String label;
    private final double extraProductDiscountPercent;
    private final double extraDeliveryDiscountPercent;
    private final String perksSummary;

    MembershipTier(String label, double extraProductDiscountPercent, double extraDeliveryDiscountPercent, String perksSummary) {
        this.label = label;
        this.extraProductDiscountPercent = extraProductDiscountPercent;
        this.extraDeliveryDiscountPercent = extraDeliveryDiscountPercent;
        this.perksSummary = perksSummary;
    }

    public double getExtraProductDiscountPercent() {
        return extraProductDiscountPercent;
    }

    public double getExtraDeliveryDiscountPercent() {
        return extraDeliveryDiscountPercent;
    }

    public String getPerksSummary() {
        return perksSummary;
    }

    @Override
    public String toString() {
        return label;
    }
}
