package com.javarice.gwds.ui.pages;

import com.javarice.gwds.model.DeliverySettings;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.common.Refreshable;
import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.components.Card;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.Toast;
import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.util.Format;
import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;

/**
 * Administrator: platform-wide delivery fee configuration and member delivery discount rules.
 * Product-level pricing tiers are managed exclusively by Suppliers.
 */
public class PricingPanel extends JPanel implements Refreshable {

    private final Services services;
    private final JTextField baseFee = Fields.text("");
    private final JTextField ratePerKm = Fields.text("");
    private final JTextField maxKm = Fields.text("");
    private final JTextField memberDiscount = Fields.text("");
    private final JLabel example = new JLabel(" ");

    public PricingPanel(Services services) {
        this.services = services;
        setLayout(new BorderLayout(0, 16));
        setOpaque(false);
        setBorder(new EmptyBorder(22, 28, 18, 28));

        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Delivery Fee Rules");
        title.setFont(Theme.font(Font.BOLD, 24));
        title.setForeground(Theme.TEXT);
        JLabel desc = new JLabel("Configure platform-wide distance-based delivery fees and member delivery discounts. Product pricing is managed by Suppliers.");
        desc.setFont(Theme.font(Font.PLAIN, 13));
        desc.setForeground(Theme.MUTED);
        titles.add(title);
        titles.add(Box.createVerticalStrut(3));
        titles.add(desc);

        Card settings = new Card(new BorderLayout(0, 12), 18);
        settings.setAccentBar(Theme.ACCENT);
        settings.add(cardTitle("Delivery fee settings", "Fee = base fee + rate per km × distance. Members get the discount; "
                + "destinations beyond the limit are rejected."), BorderLayout.NORTH);
        JPanel fields = new JPanel(new GridBagLayout());
        fields.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.weightx = 1;
        gc.insets = new Insets(0, 0, 0, 12);
        fields.add(labeled("Base Fee (₱)", baseFee), gc);
        fields.add(labeled("Rate per km (₱)", ratePerKm), gc);
        fields.add(labeled("Max Distance (km)", maxKm), gc);
        fields.add(labeled("Member Delivery Discount (%)", memberDiscount), gc);
        gc.weightx = 0;
        gc.insets = new Insets(18, 0, 0, 0);
        AppButton save = new AppButton("Save Settings", AppButton.Variant.PRIMARY);
        save.setName("pricing.saveSettings");
        save.addActionListener(e -> saveSettings());
        fields.add(save, gc);
        settings.add(fields, BorderLayout.CENTER);
        example.setFont(Theme.font(Font.PLAIN, 12));
        example.setForeground(Theme.MUTED);
        settings.add(example, BorderLayout.SOUTH);

        JPanel center = new JPanel(new BorderLayout(0, 16));
        center.setOpaque(false);
        center.add(settings, BorderLayout.NORTH);
        add(titles, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
        refresh();
    }

    private static JPanel cardTitle(String title, String subtitle) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        JLabel t = new JLabel(title);
        t.setFont(Theme.font(Font.BOLD, 15));
        t.setForeground(Theme.TEXT);
        JLabel s = new JLabel(subtitle);
        s.setFont(Theme.font(Font.PLAIN, 12));
        s.setForeground(Theme.MUTED);
        p.add(t);
        p.add(s);
        return p;
    }

    private static JPanel labeled(String label, JTextField f) {
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setOpaque(false);
        JLabel l = new JLabel(label);
        l.setFont(Theme.font(Font.BOLD, 12));
        f.setName(label);
        p.add(l, BorderLayout.NORTH);
        p.add(f, BorderLayout.CENTER);
        return p;
    }

    @Override
    public void refresh() {
        DeliverySettings s = services.settings.get();
        baseFee.setText(Format.number(s.getBaseFee()));
        ratePerKm.setText(Format.number(s.getRatePerKm()));
        maxKm.setText(Format.number(s.getMaxDistanceKm()));
        memberDiscount.setText(Format.number(s.getMemberDeliveryDiscountPercent()));
        updateExample(s);
    }

    private void updateExample(DeliverySettings s) {
        double km = 5;
        double fee = s.getBaseFee() + s.getRatePerKm() * km;
        example.setText("Example: a " + Format.km(km) + " delivery costs " + Format.peso(fee) + " for non-members and "
                + Format.peso(fee * (1 - s.getMemberDeliveryDiscountPercent() / 100)) + " for members. Limit: "
                + Format.km(s.getMaxDistanceKm()) + ". Existing delivery fees are kept as recorded.");
    }

    private void saveSettings() {
        try {
            DeliverySettings draft = new DeliverySettings(
                    Fields.parseDouble(baseFee, "Base delivery fee"),
                    Fields.parseDouble(ratePerKm, "Rate per km"),
                    Fields.parseDouble(maxKm, "Maximum delivery distance"),
                    Fields.parseDouble(memberDiscount, "Member delivery discount"));
            services.settings.update(draft);
            refresh();
            Toast.success(this, "Delivery fee settings were updated successfully.");
        } catch (ValidationException e) {
            Toast.error(this, e.getMessage());
        }
    }
}
