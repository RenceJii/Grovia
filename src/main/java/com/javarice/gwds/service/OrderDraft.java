package com.javarice.gwds.service;

import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.FulfillmentType;
import com.javarice.gwds.model.Order;
import com.javarice.gwds.model.OrderItem;
import com.javarice.gwds.model.OrderStatus;
import com.javarice.gwds.model.Product;
import com.javarice.gwds.model.ServiceArea;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Values collected by the order form: the customer, the cart and the fulfillment choice.
 */
public class OrderDraft {

    private Customer customer;
    private final Map<Product, Integer> lines = new LinkedHashMap<>();
    private FulfillmentType fulfillment = FulfillmentType.DELIVERY;
    private ServiceArea area;
    private String address = "";
    private OrderStatus status = OrderStatus.PENDING;
    private String notes = "";

    public static OrderDraft from(Order o) {
        OrderDraft d = new OrderDraft();
        d.customer = o.getCustomer();
        for (OrderItem i : o.getItems()) {
            d.addLine(i.getProduct(), i.getQuantity());
        }
        d.fulfillment = o.getFulfillment();
        if (o.getDelivery() != null) {
            d.area = o.getDelivery().getServiceArea();
            d.address = o.getDelivery().getAddress();
        }
        d.status = o.getStatus();
        d.notes = o.getNotes();
        return d;
    }

    public void addLine(Product p, int quantity) {
        lines.merge(p, quantity, Integer::sum);
    }

    public Map<Product, Integer> getLines() {
        return lines;
    }

    public Customer getCustomer() {
        return customer;
    }

    public void setCustomer(Customer customer) {
        this.customer = customer;
    }

    public FulfillmentType getFulfillment() {
        return fulfillment;
    }

    public void setFulfillment(FulfillmentType fulfillment) {
        this.fulfillment = fulfillment;
    }

    public ServiceArea getArea() {
        return area;
    }

    public void setArea(ServiceArea area) {
        this.area = area;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}
