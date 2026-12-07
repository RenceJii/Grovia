package com.javarice.gwds.ui;

import com.javarice.gwds.controller.MyReportsController;
import com.javarice.gwds.controller.ProductController;
import com.javarice.gwds.controller.RiderDeliveryController;
import com.javarice.gwds.model.DeliveryStatus;
import com.javarice.gwds.model.Rider;
import com.javarice.gwds.model.RiderStatus;
import com.javarice.gwds.model.User;
import com.javarice.gwds.service.Services;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
        java.util.function.BiConsumer<User, String> messageUser = (peer, prefill) -> {
            showPage("chat");
            if (page("chat") instanceof ChatPanel cp) {
                cp.openConversation(peer, prefill);
            }
        };
        RiderDeliveryController controller = new RiderDeliveryController(services, rider, messageUser);
        deliveriesPanel = new CrudPanel<>(controller);
        deliveriesPanel.setBorder(new EmptyBorder(12, Theme.SPACE_XL, 18, Theme.SPACE_XL));
        JComboBox<String> filterBox = deliveriesPanel.getFilter();
        filterBox.setSelectedItem(RiderDeliveryController.FILTER_ACTIVE);
        java.awt.event.ActionListener[] existing = filterBox.getActionListeners();
        for (java.awt.event.ActionListener l : existing) {
            filterBox.removeActionListener(l);
        }
        filterBox.addActionListener(e -> {
            String selected = (String) filterBox.getSelectedItem();
            if (selected != null && !selected.equals(controller.getViewFilter())) {
                controller.setViewFilter(selected);
                deliveriesPanel.refresh();
            } else {
                for (java.awt.event.ActionListener l : existing) {
                    l.actionPerformed(e);
                }
            }
        });
        controller.setOnDeliveriesChanged(() -> {
            deliveriesPanel.getTable().clearSelection();
            deliveriesPanel.refresh();
            refreshBadges();
        });
        JPanel page = new RiderWorkspace(services, rider, deliveriesPanel);
        return List.of(
                new Page("deliveries", "Deliveries", "My Deliveries", "deliveries", false, page),
                new Page("products", "Products", "Product Catalog", "products", false, new CrudPanel<>(new ProductController(services, true))),
                new Page("chat", "Messages", "Messages", "chat", true, new ChatPanel(services, rider)),
                new Page("reports", "Reports", "My Reports", "alert", false, new CrudPanel<>(new MyReportsController(services, rider))));
    }

    @Override
    protected Map<String, Integer> railBadges() {
        Rider rider = (Rider) user;
        Map<String, Integer> badges = new LinkedHashMap<>();
        if (rider == null) {
            return badges;
        }
        int activeDeliveries = (int) services.deliveries.assignedTo(rider).stream()
                .filter(d -> d.getStatus() != DeliveryStatus.DELIVERED && d.getStatus() != DeliveryStatus.FAILED)
                .count();
        int unreadChat = services.chat.totalUnreadCount(rider);
        badges.put("deliveries", activeDeliveries);
        badges.put("chat", unreadChat);
        return badges;
    }

    @Override
    protected List<PaletteEntry> paletteRecords() {
        Rider rider = (Rider) user;
        List<PaletteEntry> out = new java.util.ArrayList<>();
        if (rider == null) {
            return out;
        }
        for (com.javarice.gwds.model.Delivery d : services.deliveries.assignedTo(rider)) {
            out.add(new PaletteEntry(d.getCode() + "  ·  " + d.getBarangay() + " (" + d.getStatus() + ")",
                    "Delivery",
                    () -> {
                        showPage("deliveries");
                        deliveriesPanel.selectRecord(d);
                    }));
        }
        return out;
    }

    /** Convenience accessor for tests to inspect the embedded deliveries CrudPanel. */
    public CrudPanel<com.javarice.gwds.model.Delivery> getDeliveriesPanel() {
        return deliveriesPanel;
    }

    private static final class RiderWorkspace extends JPanel implements Refreshable, Theme.Themed {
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
            statusBar.setAccentBar(Theme::brand);
            JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
            left.setOpaque(false);
            JLabel title = new JLabel("My Availability Status");
            title.setFont(Theme.font(Font.BOLD, 14));
            title.setForeground(Theme.text());
            statusCombo.setName("rider.status");
            statusCombo.setPreferredSize(new Dimension(160, 36));
            left.add(title);
            left.add(statusCombo);
            left.add(badge);

            updatedLabel.setName("rider.statusUpdatedAt");
            updatedLabel.setFont(Theme.font(Font.PLAIN, 12));
            updatedLabel.setForeground(Theme.muted());
            JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
            right.setOpaque(false);
            right.add(updatedLabel);

            statusBar.add(left, BorderLayout.WEST);
            statusBar.add(right, BorderLayout.EAST);

            JPanel barWrap = new JPanel(new BorderLayout());
            barWrap.setOpaque(false);
            barWrap.setBorder(new EmptyBorder(14, Theme.SPACE_XL, 0, Theme.SPACE_XL));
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
                com.javarice.gwds.ui.common.UiAsync.run(this, services.savesToDatabase(),
                        () -> services.riders.updateStatus(rider, chosen),
                        updated -> {
                            syncStatusDisplay();
                            Toast.success(this, "Status updated to " + chosen + ".");
                        },
                        ex -> {
                            syncStatusDisplay();
                            Toast.error(this, ex.getMessage());
                        },
                        null,
                        statusCombo);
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

        @Override
        public void refreshTheme() {
            updatedLabel.setForeground(Theme.muted());
            syncStatusDisplay();
        }
    }
}
