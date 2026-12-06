package com.javarice.gwds.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Customer / Buyer (class diagram: Customer extends User).
 */
public class Customer extends User {

    public static final String UPGRADE_PREFIX = "[Upgrade -> ";

    private String businessName = "";
    private String contactNumber = "";
    private String deliveryAddress = "";
    private ServiceArea barangay;
    private MembershipStatus membershipStatus = MembershipStatus.NONE;
    private MembershipTier membershipTier = MembershipTier.STANDARD;
    private String membershipDocuments = "";
    private String membershipReviewedBy = "";
    private LocalDate registeredOn = LocalDate.now();
    private int consecutiveCancellations;
    private String warningNotice = "";
    private LocalDateTime warningSentAt;

    public Customer() {
    }

    @Override
    public String getRole() {
        return "Customer";
    }

    /** True when an already-approved member is waiting for an administrator to review a tier upgrade. */
    public boolean isPendingUpgrade() {
        return membershipStatus == MembershipStatus.PENDING
                && membershipDocuments != null && membershipDocuments.startsWith(UPGRADE_PREFIX);
    }

    /** Requested upgrade tier parsed from pending upgrade documents, or null if none. */
    public MembershipTier getPendingUpgradeTier() {
        if (!isPendingUpgrade()) {
            return null;
        }
        int end = membershipDocuments.indexOf(']');
        if (end <= UPGRADE_PREFIX.length()) {
            return null;
        }
        try {
            return MembershipTier.valueOf(membershipDocuments.substring(UPGRADE_PREFIX.length(), end).trim());
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    /** Supporting documents with any internal upgrade marker stripped for clean display. */
    public String getDisplayMembershipDocuments() {
        if (membershipDocuments == null) {
            return "";
        }
        if (membershipDocuments.startsWith(UPGRADE_PREFIX)) {
            int end = membershipDocuments.indexOf(']');
            if (end > UPGRADE_PREFIX.length()) {
                return membershipDocuments.substring(end + 1).trim();
            }
        }
        return membershipDocuments;
    }

    /** isMember attribute: approved members keep active benefits while a tier upgrade is pending review. */
    public boolean isMember() {
        return membershipStatus == MembershipStatus.APPROVED || isPendingUpgrade();
    }

    /** Submits a membership application; it waits for an administrator's review. */
    public void applyMembership(String documents) {
        this.membershipDocuments = documents == null ? "" : documents.trim();
        this.membershipStatus = MembershipStatus.PENDING;
        this.membershipReviewedBy = "";
    }

    /** An order belongs to this customer and has at least one item. */
    public boolean placeOrder(Order order) {
        return order != null && order.getCustomer() == this && !order.getItems().isEmpty();
    }

    /** Tag stored on transactions so non-member purchases are identifiable. */
    public String getCustomerTag() {
        return isMember() ? "Member" : "Non-member";
    }

    public String getBusinessName() {
        return businessName;
    }

    public void setBusinessName(String businessName) {
        this.businessName = businessName == null ? "" : businessName;
    }

    /** Alias for businessName used in Client storefront registration. */
    public String getStoreName() {
        return businessName;
    }

    public void setStoreName(String storeName) {
        this.businessName = storeName == null ? "" : storeName;
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public void setContactNumber(String contactNumber) {
        this.contactNumber = contactNumber;
    }

    public String getDeliveryAddress() {
        return deliveryAddress;
    }

    public void setDeliveryAddress(String deliveryAddress) {
        this.deliveryAddress = deliveryAddress;
    }

    public ServiceArea getBarangay() {
        return barangay;
    }

    public void setBarangay(ServiceArea barangay) {
        this.barangay = barangay;
    }

    public MembershipStatus getMembershipStatus() {
        return membershipStatus;
    }

    public void setMembershipStatus(MembershipStatus membershipStatus) {
        this.membershipStatus = membershipStatus;
    }

    public String getMembershipDocuments() {
        return membershipDocuments;
    }

    public void setMembershipDocuments(String membershipDocuments) {
        this.membershipDocuments = membershipDocuments;
    }

    public String getMembershipReviewedBy() {
        return membershipReviewedBy;
    }

    public void setMembershipReviewedBy(String membershipReviewedBy) {
        this.membershipReviewedBy = membershipReviewedBy;
    }

    public LocalDate getRegisteredOn() {
        return registeredOn;
    }

    public void setRegisteredOn(LocalDate registeredOn) {
        this.registeredOn = registeredOn;
    }

    public MembershipTier getMembershipTier() {
        return membershipTier;
    }

    public void setMembershipTier(MembershipTier membershipTier) {
        this.membershipTier = membershipTier == null ? MembershipTier.STANDARD : membershipTier;
    }

    public int getConsecutiveCancellations() {
        return consecutiveCancellations;
    }

    public void setConsecutiveCancellations(int consecutiveCancellations) {
        this.consecutiveCancellations = Math.max(0, consecutiveCancellations);
    }

    public void incrementConsecutiveCancellations() {
        this.consecutiveCancellations++;
    }

    public void resetConsecutiveCancellations() {
        this.consecutiveCancellations = 0;
        this.warningNotice = "";
        this.warningSentAt = null;
    }

    public boolean isFlaggedForCancellations() {
        return consecutiveCancellations >= 3;
    }

    public String getWarningNotice() {
        return warningNotice;
    }

    public void setWarningNotice(String warningNotice) {
        this.warningNotice = warningNotice == null ? "" : warningNotice;
    }

    public LocalDateTime getWarningSentAt() {
        return warningSentAt;
    }

    public void setWarningSentAt(LocalDateTime warningSentAt) {
        this.warningSentAt = warningSentAt;
    }

    @Override
    public String toString() {
        return getFullName() + "  •  " + getCustomerTag();
    }
}
