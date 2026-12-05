package com.javarice.gwds.model;

/**
 * A grocery item with retail and wholesale pricing (class diagram: Product).
 */
public class Product implements Identifiable {

    private int productId;
    private String name = "";
    private String category = "";
    private String unit = "";
    private String description = "";
    private double retailPrice;
    private double wholesalePrice;
    private int wholesaleMinQty;
    private int stockQuantity;
    private int reorderLevel;
    private double memberDiscountPercent;
    private boolean registered = true;
    private Supplier supplier;

    public Product() {
    }

    /** True when the purchase quantity reaches this item's wholesale threshold. */
    public boolean isWholesaleApplicable(int quantity) {
        return wholesaleMinQty > 0 && quantity >= wholesaleMinQty;
    }

    /**
     * Unit price for a given quantity. Wholesale price applies only once the minimum
     * quantity is reached; the member discount applies only to approved members.
     */
    public double calculateUnitPrice(int quantity, boolean member) {
        double price = isWholesaleApplicable(quantity) ? wholesalePrice : retailPrice;
        if (member && memberDiscountPercent > 0) {
            price = price * (1 - memberDiscountPercent / 100.0);
        }
        return Math.round(price * 100.0) / 100.0;
    }

    public boolean isLowStock() {
        return stockQuantity <= reorderLevel;
    }

    public String getStockStatus() {
        if (stockQuantity == 0) {
            return "Out of Stock";
        }
        return isLowStock() ? "Low Stock" : "In Stock";
    }

    @Override
    public int getId() {
        return productId;
    }

    @Override
    public void setId(int id) {
        this.productId = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public double getRetailPrice() {
        return retailPrice;
    }

    public void setRetailPrice(double retailPrice) {
        this.retailPrice = retailPrice;
    }

    public double getWholesalePrice() {
        return wholesalePrice;
    }

    public void setWholesalePrice(double wholesalePrice) {
        this.wholesalePrice = wholesalePrice;
    }

    public int getWholesaleMinQty() {
        return wholesaleMinQty;
    }

    public void setWholesaleMinQty(int wholesaleMinQty) {
        this.wholesaleMinQty = wholesaleMinQty;
    }

    public int getStockQuantity() {
        return stockQuantity;
    }

    public void setStockQuantity(int stockQuantity) {
        this.stockQuantity = stockQuantity;
    }

    public int getReorderLevel() {
        return reorderLevel;
    }

    public void setReorderLevel(int reorderLevel) {
        this.reorderLevel = reorderLevel;
    }

    public double getMemberDiscountPercent() {
        return memberDiscountPercent;
    }

    public void setMemberDiscountPercent(double memberDiscountPercent) {
        this.memberDiscountPercent = memberDiscountPercent;
    }

    public Supplier getSupplier() {
        return supplier;
    }

    public void setSupplier(Supplier supplier) {
        this.supplier = supplier;
    }

    public boolean isRegistered() {
        return registered;
    }

    public void setRegistered(boolean registered) {
        this.registered = registered;
    }

    @Override
    public String toString() {
        return name;
    }
}
