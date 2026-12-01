package com.javarice.gwds.model;

/**
 * One line of an order (class diagram: OrderItem). The applied unit price is
 * frozen at the moment the line is priced so later price changes do not alter history.
 */
public class OrderItem {

    private int orderItemId;
    private Product product;
    private int quantity;
    private double appliedUnitPrice;
    private String pricingLabel = "Retail";

    public OrderItem() {
    }

    public double getLineTotal() {
        return Math.round(quantity * appliedUnitPrice * 100.0) / 100.0;
    }

    public int getOrderItemId() {
        return orderItemId;
    }

    public void setOrderItemId(int orderItemId) {
        this.orderItemId = orderItemId;
    }

    public Product getProduct() {
        return product;
    }

    public void setProduct(Product product) {
        this.product = product;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public double getAppliedUnitPrice() {
        return appliedUnitPrice;
    }

    public void setAppliedUnitPrice(double appliedUnitPrice) {
        this.appliedUnitPrice = appliedUnitPrice;
    }

    public String getPricingLabel() {
        return pricingLabel;
    }

    public void setPricingLabel(String pricingLabel) {
        this.pricingLabel = pricingLabel;
    }
}
