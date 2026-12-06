package com.javarice.gwds.ui.pages;

import com.javarice.gwds.model.DeliverySettings;
import com.javarice.gwds.model.MembershipTier;
import com.javarice.gwds.model.ServiceArea;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.common.Refreshable;
import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.components.Card;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.Toast;
import com.javarice.gwds.ui.table.Column;
import com.javarice.gwds.ui.table.FitTable;
import com.javarice.gwds.ui.table.RecordTableModel;
import com.javarice.gwds.ui.table.TableStyler;
import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.util.Format;
import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Administrator: platform-wide delivery fee configuration, member delivery discount rules,
 * and live Cebu City barangay fee simulator table.
 */
public class PricingPanel extends JPanel implements Refreshable, Theme.Themed {

    private record PreviewRow(String barangay, double distanceKm, double standardFee,
                              double memberFee, double silverFee, double goldFee, String coverage) {
    }

    private final Services services;
    private final JTextField baseFee = Fields.text("");
    private final JTextField ratePerKm = Fields.text("");
    private final JTextField maxKm = Fields.text("");
    private final JTextField memberDiscount = Fields.text("");
    private final AppButton save = new AppButton("Save Settings", AppButton.Variant.PRIMARY);
    private final JLabel example = new JLabel(" ");
    private final RecordTableModel<PreviewRow> previewModel;
    private final FitTable previewTable;
    private final JScrollPane previewScroll;

    public PricingPanel(Services services) {
        this.services = services;
        setLayout(new BorderLayout(0, 16));
        setOpaque(false);
        setBorder(new EmptyBorder(22, 28, 18, 28));

        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Delivery Fee Rules");
        title.setFont(Theme.display(28));
        title.setForeground(Theme.text());
        JLabel desc = new JLabel("Configure platform-wide distance-based delivery fees and member delivery discounts. Product pricing is managed by Suppliers.");
        desc.setFont(Theme.font(Font.PLAIN, 13));
        desc.setForeground(Theme.muted());
        titles.add(title);
        titles.add(Box.createVerticalStrut(3));
        titles.add(desc);

        Card settings = new Card(new BorderLayout(0, 12), 18);
        settings.setAccentBar(() -> Theme.ACCENT);
        settings.add(cardTitle("Delivery fee settings", "Fee = base fee + rate per km × distance. Press Enter in any field or click Save Settings to apply."), BorderLayout.NORTH);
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
        gc.insets = new Insets(20, 0, 0, 0);
        save.setName("pricing.saveSettings");
        save.addActionListener(e -> saveSettings());
        fields.add(save, gc);
        settings.add(fields, BorderLayout.CENTER);
        example.setFont(Theme.font(Font.PLAIN, 12));
        example.setForeground(Theme.muted());
        settings.add(example, BorderLayout.SOUTH);

        DocumentListener livePreview = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                refreshLivePreview();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                refreshLivePreview();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                refreshLivePreview();
            }
        };
        for (JTextField tf : List.of(baseFee, ratePerKm, maxKm, memberDiscount)) {
            tf.addActionListener(e -> saveSettings());
            tf.getDocument().addDocumentListener(livePreview);
        }

        // ---- live Cebu City barangay fee matrix
        Card previewCard = new Card(new BorderLayout(0, 12), 18);
        previewCard.setAccentBar(Theme::brand);
        previewCard.add(cardTitle("Live Cebu City Barangay Fee Schedule",
                "Real-time preview of computed delivery fees across all service areas as you adjust settings."), BorderLayout.NORTH);
        previewModel = new RecordTableModel<>(List.of(
                Column.text("Barangay", 180, PreviewRow::barangay),
                Column.of("Distance", Column.Kind.KM, 90, PreviewRow::distanceKm),
                Column.of("Non-member", Column.Kind.CURRENCY, 115, PreviewRow::standardFee),
                Column.of("Member", Column.Kind.CURRENCY, 115, PreviewRow::memberFee),
                Column.of("Silver (+5%)", Column.Kind.CURRENCY, 115, PreviewRow::silverFee),
                Column.of("Gold (+10%)", Column.Kind.CURRENCY, 115, PreviewRow::goldFee),
                Column.of("Coverage", Column.Kind.STATUS, 130, PreviewRow::coverage)));
        previewTable = new FitTable(previewModel);
        previewTable.setName("pricing.previewTable");
        TableStyler.apply(previewTable, previewModel.getColumns());
        previewScroll = new JScrollPane(previewTable);
        previewScroll.setBorder(BorderFactory.createLineBorder(Theme.border()));
        TableStyler.styleScrollPane(previewScroll);
        previewCard.add(previewScroll, BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout(0, 16));
        center.setOpaque(false);
        center.add(settings, BorderLayout.NORTH);
        center.add(previewCard, BorderLayout.CENTER);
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
        t.setForeground(Theme.text());
        JLabel s = new JLabel(subtitle);
        s.setFont(Theme.font(Font.PLAIN, 12));
        s.setForeground(Theme.muted());
        p.add(t);
        p.add(s);
        return p;
    }

    private static JPanel labeled(String label, JTextField f) {
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setOpaque(false);
        JLabel l = new JLabel(label);
        l.setFont(Theme.font(Font.BOLD, 12));
        l.setForeground(Theme.text());
        l.setLabelFor(f);
        f.setName(label);
        p.add(l, BorderLayout.NORTH);
        p.add(f, BorderLayout.CENTER);
        return p;
    }

    @Override
    public void refreshTheme() {
        previewTable.setBackground(Theme.surface());
        previewScroll.setBorder(BorderFactory.createLineBorder(Theme.border()));
        TableStyler.styleScrollPane(previewScroll);
        repaint();
    }

    @Override
    public void refresh() {
        DeliverySettings s = services.settings.get();
        baseFee.setText(Format.number(s.getBaseFee()));
        ratePerKm.setText(Format.number(s.getRatePerKm()));
        maxKm.setText(Format.number(s.getMaxDistanceKm()));
        memberDiscount.setText(Format.number(s.getMemberDeliveryDiscountPercent()));
        updatePreview(s);
    }

    private void refreshLivePreview() {
        try {
            double bf = Double.parseDouble(baseFee.getText().trim());
            double rate = Double.parseDouble(ratePerKm.getText().trim());
            double max = Double.parseDouble(maxKm.getText().trim());
            double disc = Double.parseDouble(memberDiscount.getText().trim());
            if (bf >= 0 && rate >= 0 && max > 0 && disc >= 0 && disc <= 100) {
                updatePreview(new DeliverySettings(bf, rate, max, disc));
            }
        } catch (NumberFormatException ignored) {
            // keep last valid preview while typing
        }
    }

    private void updatePreview(DeliverySettings s) {
        double km = 5;
        double fee = s.getBaseFee() + s.getRatePerKm() * km;
        example.setText("Example: a " + Format.km(km) + " delivery costs " + Format.peso(fee) + " for non-members and "
                + Format.peso(fee * (1 - s.getMemberDeliveryDiscountPercent() / 100)) + " for members. Limit: "
                + Format.km(s.getMaxDistanceKm()) + ". Existing delivery fees are kept as recorded.");

        List<ServiceArea> areas = new ArrayList<>(services.areas.findAll());
        areas.sort(Comparator.comparingDouble(ServiceArea::getDistanceKm));
        List<PreviewRow> rows = new ArrayList<>();
        for (ServiceArea a : areas) {
            double raw = Math.round((s.getBaseFee() + s.getRatePerKm() * a.getDistanceKm()) * 100.0) / 100.0;
            double mPct = Math.min(100, s.getMemberDeliveryDiscountPercent());
            double sPct = Math.min(100, mPct + MembershipTier.SILVER.getExtraDeliveryDiscountPercent());
            double gPct = Math.min(100, mPct + MembershipTier.GOLD.getExtraDeliveryDiscountPercent());
            double mem = Math.round(raw * (1 - mPct / 100.0) * 100.0) / 100.0;
            double sil = Math.round(raw * (1 - sPct / 100.0) * 100.0) / 100.0;
            double gld = Math.round(raw * (1 - gPct / 100.0) * 100.0) / 100.0;
            String cov = !a.isActive() ? "Inactive" : (a.getDistanceKm() > s.getMaxDistanceKm() ? "Outside Limit" : "Active");
            rows.add(new PreviewRow(a.getBarangay(), a.getDistanceKm(), raw, mem, sil, gld, cov));
        }
        previewModel.setRows(rows);
    }

    private void saveSettings() {
        DeliverySettings draft;
        try {
            draft = new DeliverySettings(
                    Fields.parseDouble(baseFee, "Base delivery fee"),
                    Fields.parseDouble(ratePerKm, "Rate per km"),
                    Fields.parseDouble(maxKm, "Maximum delivery distance"),
                    Fields.parseDouble(memberDiscount, "Member delivery discount"));
        } catch (ValidationException e) {
            Toast.error(this, e.getMessage());
            return;
        }
        com.javarice.gwds.ui.common.UiAsync.run(this, services.savesToDatabase(),
                () -> services.settings.update(draft),
                updated -> {
                    refresh();
                    Toast.success(this, "Delivery fee settings were updated successfully.");
                },
                e -> Toast.error(this, e.getMessage()),
                null,
                save);
    }
}
