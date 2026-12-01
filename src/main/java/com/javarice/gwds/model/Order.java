package com.javarice.gwds.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * A customer order (class diagram: Order). An Order is composed of 1..* OrderItems
 * and may have 0..1 Delivery.
 */
public class Order implements Identifiable {

    private int orderId;
    private LocalDateTime orderDate = LocalDateTime.now();
    private Customer customer;
    private String customerTag = "Non-member";
    private final List<OrderItem> items = new ArrayList<>();
    private OrderStatus status = OrderStatus.PENDING;
    private FulfillmentType fulfillment = FulfillmentType.DELIVERY;
    private Delivery delivery;
    private String notes = "";
    private double totalAmount;

    public Order() {
    }

    public double getSubtotal() {
        double sum = 0;
        for (OrderItem item : items) {
            sum += item.getLineTotal();
        }
        return Math.round(sum * 100.0) / 100.0;
    }

    public double getDeliveryFee() {
        return delivery == null ? 0 : delivery.getDeliveryFee();
    }

    /** Recomputes and stores the total amount: item subtotal plus delivery fee. */
    public double calculateTotal() {
        totalAmount = Math.round((getSubtotal() + getDeliveryFee()) * 100.0) / 100.0;
        return totalAmount;
    }

    public int getTotalQuantity() {
        int q = 0;
        for (OrderItem item : items) {
            q += item.getQuantity();
        }
        return q;
    }

    @Override
    public int getId() {
        return orderId;
    }

    @Override
    public void setId(int id) {
        this.orderId = id;
    }

    public int getOrderId() {
        return orderId;
    }

    public LocalDateTime getOrderDate() {
        return orderDate;
    }

    public void setOrderDate(LocalDateTime orderDate) {
        this.orderDate = orderDate;
    }

    public Customer getCustomer() {
        return customer;
    }

    public void setCustomer(Customer customer) {
        this.customer = customer;
    }

    public String getCustomerTag() {
        return customerTag;
    }

    public void setCustomerTag(String customerTag) {
        this.customerTag = customerTag;
    }

    public List<OrderItem> getItems() {
        return items;
    }

    public void setItems(List<OrderItem> newItems) {
        items.clear();
        items.addAll(newItems);
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    public FulfillmentType getFulfillment() {
        return fulfillment;
    }

    public void setFulfillment(FulfillmentType fulfillment) {
        this.fulfillment = fulfillment;
    }

    public Delivery getDelivery() {
        return delivery;
    }

    public void setDelivery(Delivery delivery) {
        this.delivery = delivery;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    /** Loading from the database: the total as it was recorded. */
    public void restoreTotal(double totalAmount) {
        this.totalAmount = totalAmount;
    }

    public double getTotalAmount() {
        return totalAmount;
    }

    public String getCode() {
        return "ORD-" + orderId;
    }

    @Override
    public String toString() {
        return getCode() + "  •  " + (customer == null ? "?" : customer.getFullName());
    }
}
