package com.javarice.gwds.service;

import com.javarice.gwds.model.Delivery;
import com.javarice.gwds.model.DeliveryStatus;
import com.javarice.gwds.model.Order;
import com.javarice.gwds.model.Rider;
import com.javarice.gwds.model.ServiceArea;

/**
 * Values collected by the delivery form.
 */
public class DeliveryDraft {

    private Order order;
    private ServiceArea area;
    private String address = "";
    private String dispatchDetails = "";
    private Rider rider;
    private DeliveryStatus status = DeliveryStatus.PENDING;

    public static DeliveryDraft from(Delivery d) {
        DeliveryDraft draft = new DeliveryDraft();
        draft.order = d.getOrder();
        draft.area = d.getServiceArea();
        draft.address = d.getAddress();
        draft.dispatchDetails = d.getDispatchDetails();
        draft.rider = d.getRider();
        draft.status = d.getStatus();
        return draft;
    }

    public Order getOrder() {
        return order;
    }

    public void setOrder(Order order) {
        this.order = order;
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

    public String getDispatchDetails() {
        return dispatchDetails;
    }

    public void setDispatchDetails(String dispatchDetails) {
        this.dispatchDetails = dispatchDetails;
    }

    public Rider getRider() {
        return rider;
    }

    public void setRider(Rider rider) {
        this.rider = rider;
    }

    public DeliveryStatus getStatus() {
        return status;
    }

    public void setStatus(DeliveryStatus status) {
        this.status = status;
    }
}
