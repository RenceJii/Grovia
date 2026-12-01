package com.javarice.gwds.model;

import java.time.LocalDate;

/**
 * Customer / Buyer (class diagram: Customer extends User).
 */
public class Customer extends User {

    private String businessName = "";
    private String contactNumber = "";
    private String deliveryAddress = "";
    private ServiceArea barangay;
    private MembershipStatus membershipStatus = MembershipStatus.NONE;
    private String membershipDocuments = "";
    private String membershipReviewedBy = "";
    private LocalDate registeredOn = LocalDate.now();

    public Customer() {
    }

    @Override
    public String getRole() {
        return "Customer";
    }

    /** isMember attribute of the class diagram: only APPROVED memberships count. */
    public boolean isMember() {
        return membershipStatus == MembershipStatus.APPROVED;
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
        this.businessName = businessName;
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

    @Override
    public String toString() {
        return getFullName() + "  •  " + getCustomerTag();
    }
}
