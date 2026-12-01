package com.javarice.gwds.model;

/**
 * Administrator (class diagram: Administrator extends User).
 */
public class Administrator extends User {

    public static final String SUPER_ADMIN = "Super Admin";
    public static final String MANAGER = "Operations Manager";
    public static final String CUSTOMER_SERVICE = "Customer Service";
    public static final String STAFF = "Staff";
    public static final String[] LEVELS = {SUPER_ADMIN, MANAGER, CUSTOMER_SERVICE, STAFF};

    private String adminLevel = STAFF;

    public Administrator() {
    }

    @Override
    public String getRole() {
        return "Administrator";
    }

    public void approveMembership(Customer customer) {
        customer.setMembershipStatus(MembershipStatus.APPROVED);
        customer.setMembershipReviewedBy(getFullName());
    }

    public void denyMembership(Customer customer) {
        customer.setMembershipStatus(MembershipStatus.DENIED);
        customer.setMembershipReviewedBy(getFullName());
    }

    public void verifySupplier(Supplier supplier) {
        supplier.setVerified(true);
    }

    /** Configures the wholesale pricing tier and member discount of a product. */
    public void setPricingTier(Product product, double retailPrice, double wholesalePrice,
                               int wholesaleMinQty, double memberDiscountPercent) {
        product.setRetailPrice(retailPrice);
        product.setWholesalePrice(wholesalePrice);
        product.setWholesaleMinQty(wholesaleMinQty);
        product.setMemberDiscountPercent(memberDiscountPercent);
    }

    public String getAdminLevel() {
        return adminLevel;
    }

    public void setAdminLevel(String adminLevel) {
        this.adminLevel = adminLevel;
    }

    @Override
    public String toString() {
        return getFullName() + " (" + adminLevel + ")";
    }
}
