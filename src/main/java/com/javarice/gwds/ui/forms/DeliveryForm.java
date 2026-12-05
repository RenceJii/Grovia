package com.javarice.gwds.ui.forms;

import com.javarice.gwds.model.Delivery;
import com.javarice.gwds.model.DeliveryStatus;
import com.javarice.gwds.model.Order;
import com.javarice.gwds.model.Rider;
import com.javarice.gwds.model.ServiceArea;
import com.javarice.gwds.service.DeliveryDraft;
import com.javarice.gwds.service.DeliveryQuote;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.FormPanel;
import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.util.Format;
import java.awt.Component;
import java.awt.Font;
import java.util.Arrays;
import java.util.List;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JTextField;

/**
 * Create / edit form for delivery records with a live fee preview.
 */
public class DeliveryForm extends FormPanel {

    private final Services services;
    private final Delivery existing;
    private JComboBox<Order> order;
    private final JComboBox<ServiceArea> area;
    private final JTextField address;
    private final JComboBox<Rider> rider;
    private final JTextField dispatch;
    private final JComboBox<DeliveryStatus> status;
    private final JLabel preview = new JLabel();

    public DeliveryForm(Services services, Delivery existing) {
        super(2);
        this.services = services;
        this.existing = existing;
        boolean edit = existing != null;
        addSection("Order");
        if (edit) {
            Order o = existing.getOrder();
            JLabel l = new JLabel(o.getCode() + "  •  " + o.getCustomer().getFullName() + " (" + o.getCustomerTag()
                    + ")  •  " + Format.peso(o.getSubtotal()) + " in items");
            l.setFont(Theme.font(Font.BOLD, 13));
            addFull(l);
        } else {
            List<Order> candidates = services.deliveries.ordersWithoutDelivery();
            order = addField("Order to Deliver", Fields.combo(candidates), true, 2,
                    candidates.isEmpty() ? "No open order without a delivery. Store-pickup orders that are Pending or Preparing appear here."
                            : "Pending or Preparing orders that do not have a delivery yet.");
            order.setRenderer(new DefaultListCellRenderer() {
                @Override
                public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean sel, boolean focus) {
                    super.getListCellRendererComponent(list, value, index, sel, focus);
                    if (value instanceof Order) {
                        Order o = (Order) value;
                        setText(o.getCode() + "   —   " + o.getCustomer().getFullName() + "   (" + Format.peso(o.getSubtotal()) + ")");
                    }
                    return this;
                }
            });
            order.setSelectedIndex(-1);
        }
        addSection("Destination (Cebu City)");
        area = addField("Barangay", Fields.combo(services.areas.findAll()), true);
        address = addField("Delivery Address", Fields.text(edit ? existing.getAddress() : ""), true);
        if (edit) {
            area.setSelectedItem(existing.getServiceArea());
        } else {
            area.setSelectedIndex(-1);
        }
        addSection("Dispatch");
        List<Rider> riders = new java.util.ArrayList<>();
        riders.add(null); // "No rider yet"
        riders.addAll(services.riders.active());
        if (edit && existing.getRider() != null && !riders.contains(existing.getRider())) {
            riders.add(existing.getRider()); // keep an inactive rider already on the record
        }
        rider = addField("Rider", Fields.combo(riders), false, 1, "The rider sees this delivery when signed in");
        rider.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean sel, boolean focus) {
                super.getListCellRendererComponent(list, value, index, sel, focus);
                setText(value == null ? "No rider yet" : value.toString());
                return this;
            }
        });
        rider.setSelectedItem(edit ? existing.getRider() : null);
        dispatch = addField("Dispatch Details", Fields.text(edit ? existing.getDispatchDetails() : ""), false, 1,
                "Rider or these details are required for Out for Delivery");
        rider.addActionListener(e -> {
            Rider r = (Rider) rider.getSelectedItem();
            if (r != null && Fields.value(dispatch).isEmpty()) {
                dispatch.setText(r.dispatchLabel());
            }
        });
        List<DeliveryStatus> statuses = edit ? Arrays.asList(DeliveryStatus.values())
                : Arrays.asList(DeliveryStatus.PENDING, DeliveryStatus.OUT_FOR_DELIVERY);
        status = addField("Delivery Status", Fields.combo(statuses), true);
        status.setSelectedItem(edit ? existing.getStatus() : DeliveryStatus.PENDING);
        preview.setFont(Theme.font(Font.BOLD, 13));
        addFull(preview);

        area.addActionListener(e -> updatePreview());
        if (order != null) {
            order.addActionListener(e -> {
                Order o = (Order) order.getSelectedItem();
                if (o != null) {
                    area.setSelectedItem(o.getCustomer().getBarangay());
                    address.setText(o.getCustomer().getDeliveryAddress());
                }
                updatePreview();
            });
        }
        updatePreview();
    }

    private Order currentOrder() {
        return existing != null ? existing.getOrder() : (Order) order.getSelectedItem();
    }

    private void updatePreview() {
        Order o = currentOrder();
        ServiceArea a = (ServiceArea) area.getSelectedItem();
        if (a == null) {
            preview.setForeground(Theme.muted());
            preview.setText("Select a barangay to compute the distance-based delivery fee.");
            return;
        }
        boolean member = o != null && o.getCustomer().isMember();
        DeliveryQuote q = services.deliveries.quote(a, member);
        if (!q.isWithinServiceArea()) {
            preview.setForeground(Theme.dangerText());
            preview.setText("Outside the service area: " + q.getMessage());
            return;
        }
        preview.setForeground(Theme.text());
        preview.setText("<html>Delivery fee: " + Format.peso(q.getFee()) + "  <font color='" + Theme.hex(Theme.muted()) + "'>("
                + q.getMessage() + (q.getDiscountAmount() > 0 ? ", member discount -" + Format.peso(q.getDiscountAmount()) : "")
                + ")</font></html>");
    }

    public DeliveryDraft toDraft() {
        DeliveryDraft d = new DeliveryDraft();
        d.setOrder(currentOrder());
        d.setArea((ServiceArea) area.getSelectedItem());
        d.setAddress(Fields.value(address));
        d.setDispatchDetails(Fields.value(dispatch));
        d.setRider((Rider) rider.getSelectedItem());
        d.setStatus((DeliveryStatus) status.getSelectedItem());
        return d;
    }
}
