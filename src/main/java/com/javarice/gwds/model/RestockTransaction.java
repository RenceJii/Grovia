package com.javarice.gwds.model;

import java.time.LocalDate;

/**
 * Restock purchase from a supplier (class diagram: RestockTransaction).
 */
public class RestockTransaction implements Identifiable {

    private int restockId;
    private Product product;
    private Supplier supplier;
    private int quantityAdded;
    private double unitCost;
    private double restockCost;
    private LocalDate restockDate = LocalDate.now();
    private String remarks = "";

    public RestockTransaction() {
    }

    /** Adds the received quantity to the product's stock. */
    public void recordRestock() {
        product.setStockQuantity(product.getStockQuantity() + quantityAdded);
    }

    public double computeRestockCost() {
        restockCost = Math.round(quantityAdded * unitCost * 100.0) / 100.0;
        return restockCost;
    }

    @Override
    public int getId() {
        return restockId;
    }

    @Override
    public void setId(int id) {
        this.restockId = id;
    }

    public int getRestockId() {
        return restockId;
    }

    public String getCode() {
        return "RST-" + restockId;
    }

    public Product getProduct() {
        return product;
    }

    public void setProduct(Product product) {
        this.product = product;
    }

    public Supplier getSupplier() {
        return supplier;
    }

    public void setSupplier(Supplier supplier) {
        this.supplier = supplier;
    }

    public int getQuantityAdded() {
        return quantityAdded;
    }

    public void setQuantityAdded(int quantityAdded) {
        this.quantityAdded = quantityAdded;
    }

    public double getUnitCost() {
        return unitCost;
    }

    public void setUnitCost(double unitCost) {
        this.unitCost = unitCost;
    }

    /** Loading from the database: the cost as it was recorded. */
    public void restoreCost(double restockCost) {
        this.restockCost = restockCost;
    }

    public double getRestockCost() {
        return restockCost;
    }

    public LocalDate getRestockDate() {
        return restockDate;
    }

    public void setRestockDate(LocalDate restockDate) {
        this.restockDate = restockDate;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }
}
