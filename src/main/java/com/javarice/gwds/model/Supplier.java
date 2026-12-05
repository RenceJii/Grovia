package com.javarice.gwds.model;

/**
 * Wholesaler / Supplier (class diagram: Supplier extends User).
 * The inherited fullName holds the supplier's contact person (optional).
 */
public class Supplier extends User {

    public static final String[] CATEGORIES = {"Meat", "Fruits & Vegetables", "Seafood", "Rice, Baking & Pantry", "Dairy"};

    private String companyName = "";
    private String businessPermitTin = "";
    private String warehouseAddress = "";
    private String category = CATEGORIES[0];
    private String productsOffered = "";
    private String serviceArea = "";
    private String contactNumber = "";
    private String alternateNumber = "";
    private String address = "";
    private String logo = "";
    private boolean verified;

    public Supplier() {
    }

    @Override
    public String getRole() {
        return "Supplier";
    }

    /** Links a product to this supplier (Supplier 1 to 0..* Product). */
    public void addProduct(Product product) {
        product.setSupplier(this);
    }

    /** Updates stock availability of one of this supplier's products. */
    public void updateStock(Product product, int newQuantity) {
        if (product.getSupplier() != this) {
            throw new IllegalArgumentException(product.getName() + " is not supplied by " + companyName);
        }
        product.setStockQuantity(newQuantity);
    }

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getProductsOffered() {
        return productsOffered;
    }

    public void setProductsOffered(String productsOffered) {
        this.productsOffered = productsOffered;
    }

    public String getServiceArea() {
        return serviceArea;
    }

    public void setServiceArea(String serviceArea) {
        this.serviceArea = serviceArea;
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public void setContactNumber(String contactNumber) {
        this.contactNumber = contactNumber;
    }

    public String getAlternateNumber() {
        return alternateNumber;
    }

    public void setAlternateNumber(String alternateNumber) {
        this.alternateNumber = alternateNumber;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getBusinessPermitTin() {
        return businessPermitTin;
    }

    public void setBusinessPermitTin(String businessPermitTin) {
        this.businessPermitTin = businessPermitTin == null ? "" : businessPermitTin.trim();
    }

    public String getWarehouseAddress() {
        return warehouseAddress;
    }

    public void setWarehouseAddress(String warehouseAddress) {
        this.warehouseAddress = warehouseAddress == null ? "" : warehouseAddress.trim();
    }

    /** File name of a bundled logo in /com/javarice/gwds/logos, or blank for an initials avatar. */
    public String getLogo() {
        return logo;
    }

    public void setLogo(String logo) {
        this.logo = logo;
    }

    public boolean isVerified() {
        return verified;
    }

    public void setVerified(boolean verified) {
        this.verified = verified;
    }

    @Override
    public String toString() {
        return companyName + (verified ? "" : "  (unverified)");
    }
}
