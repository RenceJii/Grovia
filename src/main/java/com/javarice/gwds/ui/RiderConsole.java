package com.javarice.gwds.ui;

import com.javarice.gwds.controller.RiderDeliveryController;
import com.javarice.gwds.model.Rider;
import com.javarice.gwds.model.RiderStatus;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.common.CrudPanel;
import com.javarice.gwds.ui.common.Refreshable;
import com.javarice.gwds.ui.pages.ChatPanel;
import com.javarice.gwds.ui.components.Card;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.StatusBadge;
import com.javarice.gwds.ui.components.Toast;
import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.util.Format;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.Arrays;
import java.util.List;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;

/**
 * Rider console: rider availability status selector (Active, Off-Duty, Sick Leave, Leave)
 * with timestamp tracking, and the deliveries assigned to this rider.
 */
public class RiderConsole extends ConsoleFrame {

    private CrudPanel<com.javarice.gwds.model.Delivery> deliveriesPanel;

    public RiderConsole(Services services, Rider rider) {
        super("Grovia — Rider", services, rider);
    }

    @Override
    protected List<Page> createPages() {
        Rider rider = (Rider) user;
        RiderDeliveryController controller = new RiderDeliveryController(services, rider);
        deliveriesPanel = new CrudPanel<>(controller);
        JComboBox<String> filterBox = deliveriesPanel.getFilter();
        filterBox.setSelectedItem(RiderDeliveryController.FILTER_ACTIVE);
        filterBox.addActionListener(e -> {
            String selected = (String) filterBox.getSelectedItem();
            if (selected != null && !selected.equals(controller.getViewFilter())) {
                controller.setViewFilter(selected);
                deliveriesPanel.refresh();
            }
        });
        controller.setOnDeliveriesChanged(() -> {
            deliveriesPanel.getTable().clearSelection();
            deliveriesPanel.refresh();
        });
        JPanel page = new RiderWorkspace(services, rider, deliveriesPanel);
        return List.of(
                new Page("deliveries", "Deliveries", "My Deliveries", "deliveries", false, page),
                new Page("chat", "Messages", "Messages", "chat", true, new ChatPanel(services, rider)));
    }

    /** Convenience accessor for tests to inspect the embedded deliveries CrudPanel. */
    public CrudPanel<com.javarice.gwds.model.Delivery> getDeliveriesPanel() {
        return deliveriesPanel;
    }

    private static final class RiderWorkspace extends JPanel implements Refreshable {
        private final Services services;
        private final Rider rider;
        private final CrudPanel<com.javarice.gwds.model.Delivery> deliveries;
        private final JComboBox<RiderStatus> statusCombo = Fields.combo(Arrays.asList(RiderStatus.values()));
        private final StatusBadge badge = new StatusBadge();
        private final JLabel updatedLabel = new JLabel();
        private boolean updating;

        RiderWorkspace(Services services, Rider rider, CrudPanel<com.javarice.gwds.model.Delivery> deliveries) {
            super(new BorderLayout(0, 0));
            this.services = services;
            this.rider = rider;
            this.deliveries = deliveries;
            setOpaque(false);

            Card statusBar = new Card(new BorderLayout(12, 0), 12);
            statusBar.setAccentBar(Theme.BRAND);
            JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
            left.setOpaque(false);
            JLabel title = new JLabel("My Availability Status");
            title.setFont(Theme.font(Font.BOLD, 14));
            title.setForeground(Theme.TEXT);
            statusCombo.setName("rider.status");
            statusCombo.setPreferredSize(new Dimension(160, 36));
            left.add(title);
            left.add(statusCombo);
            left.add(badge);

            updatedLabel.setName("rider.statusUpdatedAt");
            updatedLabel.setFont(Theme.font(Font.PLAIN, 12));
            updatedLabel.setForeground(Theme.MUTED);
            JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
            right.setOpaque(false);
            right.add(updatedLabel);

            statusBar.add(left, BorderLayout.WEST);
            statusBar.add(right, BorderLayout.EAST);

            JPanel barWrap = new JPanel(new BorderLayout());
            barWrap.setOpaque(false);
            barWrap.setBorder(new EmptyBorder(18, Theme.SPACE_XL, 0, Theme.SPACE_XL));
            barWrap.add(statusBar, BorderLayout.CENTER);

            add(barWrap, BorderLayout.NORTH);
            add(deliveries, BorderLayout.CENTER);

            statusCombo.addActionListener(e -> {
                if (updating) {
                    return;
                }
                RiderStatus chosen = (RiderStatus) statusCombo.getSelectedItem();
                if (chosen == null || chosen == rider.getStatus()) {
                    return;
                }
                try {
                    services.riders.updateStatus(rider, chosen);
                    syncStatusDisplay();
                    Toast.success(this, "Status updated to " + chosen + ".");
                } catch (ValidationException ex) {
                    syncStatusDisplay();
                    Toast.error(this, ex.getMessage());
                }
            });
            syncStatusDisplay();
        }

        private void syncStatusDisplay() {
            updating = true;
            statusCombo.setSelectedItem(rider.getStatus());
            badge.setText(rider.getStatus().toString());
            updatedLabel.setText("Last updated: " + Format.dateTime(rider.getStatusUpdatedAt()));
            updating = false;
        }

        @Override
        public void refresh() {
            syncStatusDisplay();
            deliveries.refresh();
        }
    }
}
