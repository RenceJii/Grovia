package com.javarice.gwds.ui.pages;

import com.javarice.gwds.model.DeliverySettings;
import com.javarice.gwds.model.Product;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.common.Refreshable;
import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.components.Card;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.FormDialog;
import com.javarice.gwds.ui.components.SearchField;
import com.javarice.gwds.ui.components.Toast;
import com.javarice.gwds.ui.forms.PricingTierForm;
import com.javarice.gwds.ui.table.Column;
import com.javarice.gwds.ui.table.RecordTableModel;
import com.javarice.gwds.ui.table.TableStyler;
import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.util.Format;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.TableRowSorter;

/**
 * Pricing &amp; Discounts: delivery fee configuration and wholesale pricing tiers
 * (Feature 8: Manage wholesale pricing and membership discounts).
 */
public class PricingPanel extends JPanel implements Refreshable {

    private final Services services;
    private final JTextField baseFee = Fields.text("");
    private final JTextField ratePerKm = Fields.text("");
    private final JTextField maxKm = Fields.text("");
    private final JTextField memberDiscount = Fields.text("");
    private final JLabel example = new JLabel(" ");
    private final RecordTableModel<Product> model;
    private final JTable table;
    private final TableRowSorter<RecordTableModel<Product>> sorter;
    private final SearchField search = new SearchField("Search products or suppliers...");
    private final AppButton editTier = new AppButton("Edit Pricing Tier", AppButton.Variant.PRIMARY);

    public PricingPanel(Services services) {
        this.services = services;
        setLayout(new BorderLayout(0, 16));
        setOpaque(false);
        setBorder(new EmptyBorder(22, 28, 18, 28));

        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Pricing & Discounts");
        title.setFont(Theme.font(Font.BOLD, 24));
        title.setForeground(Theme.TEXT);
        JLabel desc = new JLabel("Configure distance-based delivery fees, member delivery discounts and wholesale pricing tiers.");
        desc.setFont(Theme.font(Font.PLAIN, 13));
        desc.setForeground(Theme.MUTED);
        titles.add(title);
        titles.add(Box.createVerticalStrut(3));
        titles.add(desc);

        // ---- delivery settings card
        Card settings = new Card(new BorderLayout(0, 12), 18);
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

        // ---- pricing tiers card
        model = new RecordTableModel<>(List.of(
                Column.<Product>text("Product", 190, Product::getName),
                Column.<Product>text("Supplier", 190, p -> p.getSupplier().getCompanyName()),
                Column.<Product>of("Retail", Column.Kind.CURRENCY, 100, Product::getRetailPrice),
                Column.<Product>of("Wholesale", Column.Kind.CURRENCY, 100, Product::getWholesalePrice),
                Column.<Product>of("Min Qty", Column.Kind.INTEGER, 75, Product::getWholesaleMinQty),
                Column.<Product>of("Wholesale Saving", Column.Kind.PERCENT, 125,
                        p -> Math.round((p.getRetailPrice() - p.getWholesalePrice()) / p.getRetailPrice() * 1000) / 10.0),
                Column.<Product>of("Member Discount", Column.Kind.PERCENT, 125, Product::getMemberDiscountPercent)));
        table = new JTable(model);
        table.setName("pricing.table");
        sorter = new TableRowSorter<>(model);
        table.setRowSorter(sorter);
        TableStyler.apply(table, model.getColumns());
        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        sp.getViewport().setBackground(Color.WHITE);

        Card tiers = new Card(new BorderLayout(0, 12), 18);
        JPanel tierHead = new JPanel(new BorderLayout(12, 0));
        tierHead.setOpaque(false);
        tierHead.add(cardTitle("Wholesale pricing tiers", "Wholesale price applies once the order quantity reaches the minimum."),
                BorderLayout.CENTER);
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        tools.setOpaque(false);
        search.setPreferredSize(new Dimension(240, 36));
        tools.add(search);
        editTier.setName("pricing.editTier");
        tools.add(editTier);
        tierHead.add(tools, BorderLayout.EAST);
        tiers.add(tierHead, BorderLayout.NORTH);
        tiers.add(sp, BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout(0, 16));
        center.setOpaque(false);
        center.add(settings, BorderLayout.NORTH);
        center.add(tiers, BorderLayout.CENTER);
        add(titles, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);

        editTier.addActionListener(e -> editSelected());
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    editSelected();
                }
            }
        });
        table.getSelectionModel().addListSelectionListener(e -> editTier.setEnabled(table.getSelectedRow() >= 0));
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                filter();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                filter();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                filter();
            }
        });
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

    private void filter() {
        String q = search.getText().trim().toLowerCase();
        sorter.setRowFilter(q.isEmpty() ? null : new RowFilter<RecordTableModel<Product>, Integer>() {
            @Override
            public boolean include(Entry<? extends RecordTableModel<Product>, ? extends Integer> entry) {
                Product p = model.getRow(entry.getIdentifier());
                return (p.getName() + " " + p.getSupplier().getCompanyName() + " " + p.getCategory()).toLowerCase().contains(q);
            }
        });
    }

    @Override
    public void refresh() {
        DeliverySettings s = services.settings.get();
        baseFee.setText(Format.number(s.getBaseFee()));
        ratePerKm.setText(Format.number(s.getRatePerKm()));
        maxKm.setText(Format.number(s.getMaxDistanceKm()));
        memberDiscount.setText(Format.number(s.getMemberDeliveryDiscountPercent()));
        updateExample(s);
        Product selected = table.getSelectedRow() >= 0 ? model.getRow(table.convertRowIndexToModel(table.getSelectedRow())) : null;
        model.setRows(services.products.findAll());
        if (selected != null && model.indexOf(selected) >= 0) {
            int v = table.convertRowIndexToView(model.indexOf(selected));
            if (v >= 0) {
                table.setRowSelectionInterval(v, v);
            }
        }
        editTier.setEnabled(table.getSelectedRow() >= 0);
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

    private void editSelected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            Toast.info(this, "Please select a product in the table to edit its pricing tier.");
            return;
        }
        Product p = model.getRow(table.convertRowIndexToModel(row));
        PricingTierForm form = new PricingTierForm(p);
        FormDialog dialog = new FormDialog(SwingUtilities.getWindowAncestor(this), "Edit Pricing Tier",
                "Set retail and wholesale prices, the wholesale threshold and the member discount.", form, "Save Pricing");
        dialog.setSaveAction(() -> services.products.updatePricing(p.getId(), form.retail(), form.wholesale(),
                form.minQty(), form.discount(), services.administrators.currentAdministrator()));
        if (dialog.open()) {
            refresh();
            Toast.success(this, "Pricing tier of \"" + p.getName() + "\" was updated successfully.");
        }
    }

    public JTable getTable() {
        return table;
    }
}
