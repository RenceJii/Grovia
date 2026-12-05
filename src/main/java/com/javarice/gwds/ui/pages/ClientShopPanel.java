package com.javarice.gwds.ui.pages;

import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.FulfillmentType;
import com.javarice.gwds.model.Order;
import com.javarice.gwds.model.OrderItem;
import com.javarice.gwds.model.OrderStatus;
import com.javarice.gwds.model.Product;
import com.javarice.gwds.model.ServiceArea;
import com.javarice.gwds.service.DeliveryQuote;
import com.javarice.gwds.service.OrderDraft;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.common.Refreshable;
import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.components.Card;
import com.javarice.gwds.ui.components.Dialogs;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.ProductImages;
import com.javarice.gwds.ui.components.RoundedPanel;
import com.javarice.gwds.ui.components.SearchField;
import com.javarice.gwds.ui.components.StatusBadge;
import com.javarice.gwds.ui.components.Toast;
import com.javarice.gwds.ui.components.WrapText;
import com.javarice.gwds.ui.table.Column;
import com.javarice.gwds.ui.table.FitTable;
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
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.TableRowSorter;

/**
 * Client Shop & Purchase Orders page:
 * - Browse verified, registered products with personalized retail/wholesale/member/tier prices
 * - Click any product to inspect full details and click Add to Cart
 * - Review live Cart, select Delivery or Store Pickup, and Place Purchase Order directly
 */
public class ClientShopPanel extends JPanel implements Refreshable, Theme.Themed {

    private final Services services;
    private final Customer client;

    private final RoundedPanel warningBanner = new RoundedPanel(new BorderLayout(10, 0),
            Theme.DANGER_LIGHT, Theme.DANGER, Theme.ARC_CARD, 12);
    private final WrapText warningText = new WrapText("", Theme.font(Font.BOLD, 12), Theme.DANGER);

    private final SearchField search = new SearchField("Search products, categories, or suppliers...");
    private final JComboBox<String> categoryFilter = new JComboBox<>();
    private final JScrollPane catalogScroll;
    private final JScrollPane cartScroll;
    private final RecordTableModel<Product> catalogModel;
    private final JTable catalogTable;
    private final TableRowSorter<RecordTableModel<Product>> catalogSorter;

    // Product detail + Add to Cart card
    private final JLabel detailImage = new JLabel();
    private final JLabel detailName = new JLabel("Select a product");
    private final JLabel detailMeta = new JLabel("Click a product row on the left to view details.");
    private final StatusBadge detailStockBadge = new StatusBadge();
    private final WrapText detailDesc = new WrapText("", Theme.font(Font.PLAIN, 12), Theme.MUTED);
    private final JLabel detailPricing = new JLabel(" ");
    private final JTextField qtyField = Fields.text("1");
    private final AppButton addToCartButton = new AppButton("Add to Cart", AppButton.Variant.PRIMARY);

    // Purchase Order Cart card
    private final Map<Product, Integer> cart = new LinkedHashMap<>();
    private final RecordTableModel<OrderItem> cartModel;
    private final JTable cartTable;
    private final AppButton removeCartButton = new AppButton("Remove", AppButton.Variant.DANGER).compact();
    private final AppButton clearCartButton = new AppButton("Clear", AppButton.Variant.SECONDARY).compact();
    private final JComboBox<FulfillmentType> fulfillmentCombo = Fields.combo(Arrays.asList(FulfillmentType.values()));
    private final JComboBox<ServiceArea> areaCombo;
    private final JTextField addressField;
    private final JTextField notesField = Fields.text("");
    private final JLabel subtotalLabel = valueLabel();
    private final JLabel deliveryFeeLabel = valueLabel();
    private final JLabel totalLabel = valueLabel();
    private final JLabel deliveryHint = new JLabel(" ");
    private final AppButton placeOrderButton = new AppButton("Place Purchase Order", AppButton.Variant.ACCENT);

    public ClientShopPanel(Services services, Customer client) {
        this.services = services;
        this.client = client;
        setLayout(new BorderLayout(0, 14));
        setOpaque(false);
        setBorder(new EmptyBorder(22, Theme.SPACE_XL, 18, Theme.SPACE_XL));

        // ---- header + warning banner
        JPanel north = new JPanel();
        north.setOpaque(false);
        north.setLayout(new BoxLayout(north, BoxLayout.Y_AXIS));

        JLabel title = new JLabel("Shop & Purchase Orders");
        title.setFont(Theme.display(28));
        title.setForeground(Theme.TEXT);
        title.setAlignmentX(LEFT_ALIGNMENT);
        JLabel desc = new JLabel(client.isMember()
                ? "Click any product to view details and Add to Cart. Your " + client.getMembershipTier() + " member pricing is applied."
                : "Click any product to view details and Add to Cart. Wholesale prices apply from the minimum quantity.");
        desc.setFont(Theme.font(Font.PLAIN, 13));
        desc.setForeground(Theme.MUTED);
        desc.setAlignmentX(LEFT_ALIGNMENT);

        warningBanner.setName("client.warningBanner");
        warningBanner.setAlignmentX(LEFT_ALIGNMENT);
        warningBanner.add(warningText, BorderLayout.CENTER);
        warningBanner.setVisible(false);

        north.add(title);
        north.add(Box.createVerticalStrut(3));
        north.add(desc);
        north.add(Box.createVerticalStrut(8));
        north.add(warningBanner);

        // ---- left: catalog search + table
        Card catalogCard = new Card(new BorderLayout(0, 10), 14);
        JPanel catalogTools = new JPanel(new BorderLayout(8, 0));
        catalogTools.setOpaque(false);
        search.setName("shop.search");
        search.setPreferredSize(new Dimension(240, 36));
        categoryFilter.setName("shop.filter");
        categoryFilter.setPreferredSize(new Dimension(170, 36));
        catalogTools.add(search, BorderLayout.CENTER);
        catalogTools.add(categoryFilter, BorderLayout.EAST);

        catalogModel = new RecordTableModel<>(List.of(
                Column.text("Product", 170, Product::getName),
                Column.text("Category", 105, Product::getCategory),
                Column.text("Unit", 100, Product::getUnit),
                Column.of("Your Price", Column.Kind.CURRENCY, 95, p -> services.orders.priceLine(p, 1, client).getAppliedUnitPrice()),
                Column.of("Wholesale", Column.Kind.CURRENCY, 95, p -> services.orders.priceLine(p, p.getWholesaleMinQty(), client).getAppliedUnitPrice()),
                Column.of("Min Qty", Column.Kind.INTEGER, 65, Product::getWholesaleMinQty),
                Column.text("Supplier", 160, p -> p.getSupplier().getCompanyName()),
                Column.of("Availability", Column.Kind.STATUS, 110, Product::getStockStatus)));
        catalogTable = new FitTable(catalogModel);
        catalogTable.setName("shop.catalog");
        catalogTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        catalogSorter = new TableRowSorter<>(catalogModel);
        catalogTable.setRowSorter(catalogSorter);
        TableStyler.apply(catalogTable, catalogModel.getColumns());
        catalogScroll = new JScrollPane(catalogTable);
        catalogScroll.setBorder(BorderFactory.createLineBorder(Theme.border()));
        catalogScroll.getViewport().setBackground(Theme.surface());

        catalogCard.add(catalogTools, BorderLayout.NORTH);
        catalogCard.add(catalogScroll, BorderLayout.CENTER);

        // ---- right top: selected product details + Add to Cart
        Card detailCard = new Card(new BorderLayout(0, 10), 16);
        detailCard.setAccentBar(Theme.BRAND);
        JPanel detailTop = new JPanel(new BorderLayout(12, 0));
        detailTop.setOpaque(false);
        detailImage.setPreferredSize(new Dimension(72, 72));
        detailImage.setHorizontalAlignment(SwingConstants.CENTER);
        JPanel detailHead = new JPanel();
        detailHead.setOpaque(false);
        detailHead.setLayout(new BoxLayout(detailHead, BoxLayout.Y_AXIS));
        detailName.setFont(Theme.font(Font.BOLD, 16));
        detailName.setForeground(Theme.TEXT);
        detailMeta.setFont(Theme.font(Font.PLAIN, 12));
        detailMeta.setForeground(Theme.MUTED);
        detailHead.add(detailName);
        detailHead.add(Box.createVerticalStrut(3));
        detailHead.add(detailMeta);
        detailHead.add(Box.createVerticalStrut(6));
        detailHead.add(detailStockBadge);
        detailTop.add(detailImage, BorderLayout.WEST);
        detailTop.add(detailHead, BorderLayout.CENTER);

        JPanel detailMid = new JPanel();
        detailMid.setOpaque(false);
        detailMid.setLayout(new BoxLayout(detailMid, BoxLayout.Y_AXIS));
        detailPricing.setFont(Theme.font(Font.BOLD, 12));
        detailPricing.setForeground(Theme.BRAND);
        detailMid.add(detailPricing);
        detailMid.add(Box.createVerticalStrut(4));
        detailMid.add(detailDesc);

        JPanel addRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        addRow.setOpaque(false);
        JLabel qLbl = new JLabel("Qty:");
        qLbl.setFont(Theme.font(Font.BOLD, 12));
        qtyField.setName("shop.qty");
        qtyField.setPreferredSize(new Dimension(70, 36));
        addToCartButton.setName("shop.addToCart");
        addToCartButton.setEnabled(false);
        addRow.add(qLbl);
        addRow.add(qtyField);
        addRow.add(addToCartButton);

        detailCard.add(detailTop, BorderLayout.NORTH);
        detailCard.add(detailMid, BorderLayout.CENTER);
        detailCard.add(addRow, BorderLayout.SOUTH);

        // ---- right bottom: Purchase Order Cart & Checkout
        Card cartCard = new Card(new BorderLayout(0, 10), 16);
        cartCard.setAccentBar(Theme.ACCENT);
        JPanel cartHead = new JPanel(new BorderLayout());
        cartHead.setOpaque(false);
        JLabel cartTitle = new JLabel("Purchase Order Cart");
        cartTitle.setFont(Theme.font(Font.BOLD, 15));
        cartTitle.setForeground(Theme.TEXT);
        JPanel cartBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        cartBtns.setOpaque(false);
        removeCartButton.setName("shop.removeCart");
        clearCartButton.setName("shop.clearCart");
        cartBtns.add(removeCartButton);
        cartBtns.add(clearCartButton);
        cartHead.add(cartTitle, BorderLayout.WEST);
        cartHead.add(cartBtns, BorderLayout.EAST);

        cartModel = new RecordTableModel<>(List.of(
                Column.text("Product", 130, i -> i.getProduct().getName()),
                Column.of("Qty", Column.Kind.INTEGER, 45, OrderItem::getQuantity),
                Column.of("Unit Price", Column.Kind.CURRENCY, 85, OrderItem::getAppliedUnitPrice),
                Column.of("Line Total", Column.Kind.CURRENCY, 90, OrderItem::getLineTotal)));
        cartTable = new FitTable(cartModel);
        cartTable.setName("shop.cart");
        TableStyler.apply(cartTable, cartModel.getColumns());
        cartTable.setRowHeight(28);
        cartScroll = new JScrollPane(cartTable);
        cartScroll.setBorder(BorderFactory.createLineBorder(Theme.border()));
        cartScroll.getViewport().setBackground(Theme.surface());
        cartScroll.setPreferredSize(new Dimension(360, 135));

        areaCombo = Fields.combo(services.areas.findAll());
        areaCombo.setSelectedItem(client.getBarangay());
        addressField = Fields.text(client.getDeliveryAddress());
        fulfillmentCombo.setName("shop.fulfillment");
        areaCombo.setName("shop.barangay");
        addressField.setName("shop.address");
        notesField.setName("shop.notes");

        JPanel checkout = new JPanel();
        checkout.setOpaque(false);
        checkout.setLayout(new BoxLayout(checkout, BoxLayout.Y_AXIS));

        JPanel ffGrid = new JPanel(new GridLayout(2, 2, 8, 6));
        ffGrid.setOpaque(false);
        ffGrid.add(miniField("Fulfillment", fulfillmentCombo));
        ffGrid.add(miniField("Barangay", areaCombo));
        ffGrid.add(miniField("Delivery Address", addressField));
        ffGrid.add(miniField("Order Notes", notesField));
        checkout.add(ffGrid);
        checkout.add(Box.createVerticalStrut(8));

        JPanel totals = new JPanel(new GridLayout(3, 2, 4, 2));
        totals.setOpaque(false);
        totals.add(mutedLabel("Items subtotal"));
        totals.add(subtotalLabel);
        totals.add(mutedLabel("Delivery fee"));
        totals.add(deliveryFeeLabel);
        JLabel totK = new JLabel("Order total");
        totK.setFont(Theme.font(Font.BOLD, 14));
        totK.setForeground(Theme.TEXT);
        totalLabel.setFont(Theme.mono(Font.BOLD, 16));
        totalLabel.setForeground(Theme.text());
        totalLabel.setName("shop.total");
        totals.add(totK);
        totals.add(totalLabel);
        checkout.add(totals);

        deliveryHint.setFont(Theme.font(Font.PLAIN, 11));
        deliveryHint.setForeground(Theme.MUTED);
        checkout.add(Box.createVerticalStrut(4));
        checkout.add(deliveryHint);
        checkout.add(Box.createVerticalStrut(10));

        placeOrderButton.setName("shop.placeOrder");
        placeOrderButton.setAlignmentX(LEFT_ALIGNMENT);
        JPanel placeWrap = new JPanel(new BorderLayout());
        placeWrap.setOpaque(false);
        placeWrap.add(placeOrderButton, BorderLayout.CENTER);
        checkout.add(placeWrap);

        JPanel cartCenter = new JPanel(new BorderLayout(0, 8));
        cartCenter.setOpaque(false);
        cartCenter.add(cartScroll, BorderLayout.CENTER);
        cartCenter.add(checkout, BorderLayout.SOUTH);

        cartCard.add(cartHead, BorderLayout.NORTH);
        cartCard.add(cartCenter, BorderLayout.CENTER);

        JPanel rightCol = new JPanel(new BorderLayout(0, 12));
        rightCol.setOpaque(false);
        rightCol.setPreferredSize(new Dimension(430, 500));
        rightCol.add(detailCard, BorderLayout.NORTH);
        rightCol.add(cartCard, BorderLayout.CENTER);

        JPanel split = new JPanel(new GridBagLayout());
        split.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weighty = 1;
        gbc.gridx = 0;
        gbc.weightx = 1.35;
        gbc.insets = new Insets(0, 0, 0, Theme.SPACE_MD);
        split.add(catalogCard, gbc);
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.insets = new Insets(0, 0, 0, 0);
        split.add(rightCol, gbc);

        add(north, BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);

        wireEvents();
        refresh();
    }

    private static JPanel miniField(String label, java.awt.Component comp) {
        JPanel p = new JPanel(new BorderLayout(0, 2));
        p.setOpaque(false);
        JLabel l = new JLabel(label);
        l.setFont(Theme.font(Font.BOLD, 11));
        l.setForeground(Theme.TEXT);
        p.add(l, BorderLayout.NORTH);
        p.add(comp, BorderLayout.CENTER);
        return p;
    }

    private static JLabel mutedLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.font(Font.PLAIN, 12));
        l.setForeground(Theme.MUTED);
        return l;
    }

    private static JLabel valueLabel() {
        JLabel l = new JLabel("—", SwingConstants.RIGHT);
        l.setFont(Theme.mono(Font.BOLD, 12));
        l.setForeground(Theme.TEXT);
        return l;
    }

    private void wireEvents() {
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                applyFilter();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                applyFilter();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                applyFilter();
            }
        });
        categoryFilter.addActionListener(e -> applyFilter());
        catalogTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                onProductSelected();
            }
        });
        addToCartButton.addActionListener(e -> addSelectedToCart());
        qtyField.addActionListener(e -> addSelectedToCart());
        removeCartButton.addActionListener(e -> removeSelectedCartItem());
        clearCartButton.addActionListener(e -> {
            cart.clear();
            recalcCart();
        });
        fulfillmentCombo.addActionListener(e -> {
            boolean delivery = fulfillmentCombo.getSelectedItem() == FulfillmentType.DELIVERY;
            areaCombo.setEnabled(delivery);
            addressField.setEnabled(delivery);
            recalcCart();
        });
        areaCombo.addActionListener(e -> recalcCart());
        placeOrderButton.addActionListener(e -> placePurchaseOrder());
    }

    private Product selectedProduct() {
        int viewRow = catalogTable.getSelectedRow();
        if (viewRow < 0) {
            return null;
        }
        return catalogModel.getRow(catalogTable.convertRowIndexToModel(viewRow));
    }

    private void onProductSelected() {
        Product p = selectedProduct();
        if (p == null) {
            detailImage.setIcon(null);
            detailName.setText("Select a product");
            detailMeta.setText("Click a product row on the left to view details.");
            detailStockBadge.setText("");
            detailPricing.setText(" ");
            detailDesc.setText("");
            addToCartButton.setEnabled(false);
            return;
        }
        detailImage.setIcon(ProductImages.icon(p.getName(), 72));
        detailName.setText(p.getName());
        detailMeta.setText(p.getCategory() + "  •  " + p.getUnit() + "  •  " + p.getSupplier().getCompanyName());
        detailStockBadge.setText(p.getStockStatus() + " (" + p.getStockQuantity() + ")");
        OrderItem one = services.orders.priceLine(p, 1, client);
        OrderItem ws = services.orders.priceLine(p, p.getWholesaleMinQty(), client);
        detailPricing.setText("Your price: " + Format.peso(one.getAppliedUnitPrice())
                + "  •  Wholesale (" + p.getWholesaleMinQty() + "+): " + Format.peso(ws.getAppliedUnitPrice()));
        detailDesc.setText(p.getDescription().isBlank() ? "No additional description." : p.getDescription());
        addToCartButton.setEnabled(p.getStockQuantity() > 0);
        addToCartButton.setText(cart.containsKey(p) ? "Update Cart Qty" : "Add to Cart");
    }

    private void addSelectedToCart() {
        Product p = selectedProduct();
        if (p == null) {
            Toast.info(this, "Select a product from the catalog first.");
            return;
        }
        int q;
        try {
            q = Integer.parseInt(qtyField.getText().trim());
        } catch (NumberFormatException ex) {
            Toast.error(this, "Quantity must be a whole number.");
            return;
        }
        if (q <= 0) {
            Toast.error(this, "Quantity must be at least 1.");
            return;
        }
        if (q > p.getStockQuantity()) {
            Toast.error(this, "Insufficient stock for " + p.getName() + ": only " + p.getStockQuantity() + " available.");
            return;
        }
        cart.put(p, q);
        qtyField.setText("1");
        onProductSelected();
        recalcCart();
        Toast.success(this, "Added " + q + " × " + p.getName() + " to cart.");
    }

    private void removeSelectedCartItem() {
        int row = cartTable.getSelectedRow();
        if (row < 0) {
            Toast.info(this, "Select an item in the cart to remove.");
            return;
        }
        OrderItem item = cartModel.getRow(cartTable.convertRowIndexToModel(row));
        cart.remove(item.getProduct());
        onProductSelected();
        recalcCart();
    }

    private void recalcCart() {
        List<OrderItem> lines = new ArrayList<>();
        double subtotal = 0;
        for (Map.Entry<Product, Integer> e : cart.entrySet()) {
            OrderItem item = services.orders.priceLine(e.getKey(), e.getValue(), client);
            lines.add(item);
            subtotal += item.getLineTotal();
        }
        cartModel.setRows(lines);

        double fee = 0;
        if (fulfillmentCombo.getSelectedItem() == FulfillmentType.PICKUP) {
            deliveryFeeLabel.setText(Format.peso(0));
            deliveryHint.setForeground(Theme.MUTED);
            deliveryHint.setText("Store Pickup — no delivery fee.");
        } else {
            ServiceArea area = (ServiceArea) areaCombo.getSelectedItem();
            DeliveryQuote q = services.deliveries.quote(area, client);
            if (!q.isWithinServiceArea()) {
                deliveryFeeLabel.setText("N/A");
                deliveryHint.setForeground(Theme.DANGER);
                deliveryHint.setText(q.getMessage());
            } else {
                fee = q.getFee();
                deliveryFeeLabel.setText(Format.peso(fee));
                deliveryHint.setForeground(Theme.MUTED);
                deliveryHint.setText(area.getBarangay() + ": " + q.getMessage()
                        + (q.getDiscountAmount() > 0 ? ", discount -" + Format.peso(q.getDiscountAmount()) : ""));
            }
        }
        subtotalLabel.setText(Format.peso(subtotal));
        totalLabel.setText(Format.peso(subtotal + fee));
        placeOrderButton.setEnabled(!cart.isEmpty());
    }

    private void placePurchaseOrder() {
        if (cart.isEmpty()) {
            Toast.error(this, "Add at least one product to your cart before placing an order.");
            return;
        }
        OrderDraft draft = new OrderDraft();
        draft.setCustomer(client);
        draft.setFulfillment((FulfillmentType) fulfillmentCombo.getSelectedItem());
        draft.setArea((ServiceArea) areaCombo.getSelectedItem());
        draft.setAddress(addressField.getText().trim());
        draft.setNotes(notesField.getText().trim());
        draft.setStatus(OrderStatus.PENDING);
        for (Map.Entry<Product, Integer> e : cart.entrySet()) {
            draft.addLine(e.getKey(), e.getValue());
        }
        try {
            Order placed = services.orders.placeForClient(client, draft);
            cart.clear();
            notesField.setText("");
            refresh();
            Toast.success(this, "Purchase Order " + placed.getCode() + " placed (" + Format.peso(placed.getTotalAmount()) + ").");
        } catch (ValidationException ex) {
            Dialogs.error(SwingUtilities.getWindowAncestor(this), "Place Purchase Order", ex.getMessage());
        }
    }

    private void applyFilter() {
        String q = search.getText().trim().toLowerCase();
        String cat = categoryFilter.getSelectedIndex() > 0 ? (String) categoryFilter.getSelectedItem() : null;
        catalogSorter.setRowFilter(new RowFilter<RecordTableModel<Product>, Integer>() {
            @Override
            public boolean include(Entry<? extends RecordTableModel<Product>, ? extends Integer> entry) {
                Product p = catalogModel.getRow(entry.getIdentifier());
                if (cat != null && !p.getCategory().equalsIgnoreCase(cat)) {
                    return false;
                }
                if (q.isEmpty()) {
                    return true;
                }
                String hay = (p.getName() + " " + p.getCategory() + " " + p.getSupplier().getCompanyName()).toLowerCase();
                return hay.contains(q);
            }
        });
    }

    @Override
    public void refreshTheme() {
        catalogTable.setBackground(Theme.surface());
        cartTable.setBackground(Theme.surface());
        catalogScroll.setBorder(BorderFactory.createLineBorder(Theme.border()));
        catalogScroll.getViewport().setBackground(Theme.surface());
        cartScroll.setBorder(BorderFactory.createLineBorder(Theme.border()));
        cartScroll.getViewport().setBackground(Theme.surface());
        warningBanner.setFill(Theme.dangerBg());
        warningBanner.setBorderColor(Theme.dangerText());
        warningText.setForeground(Theme.dangerText());
        detailPricing.setForeground(Theme.brand());
        totalLabel.setForeground(Theme.text());
        recalcCart();
    }

    @Override
    public void refresh() {
        if (client.getWarningNotice() != null && !client.getWarningNotice().isBlank()) {
            warningText.setText("Admin Warning Notice: " + client.getWarningNotice());
            warningBanner.setVisible(true);
        } else {
            warningBanner.setVisible(false);
        }

        Object currentCat = categoryFilter.getSelectedItem();
        categoryFilter.removeAllItems();
        categoryFilter.addItem("All categories");
        for (String c : services.products.categories()) {
            categoryFilter.addItem(c);
        }
        if (currentCat != null) {
            categoryFilter.setSelectedItem(currentCat);
        }

        Product sel = selectedProduct();
        catalogModel.setRows(services.products.findOrderable());
        applyFilter();
        if (sel != null && catalogModel.indexOf(sel) >= 0) {
            int vr = catalogTable.convertRowIndexToView(catalogModel.indexOf(sel));
            if (vr >= 0) {
                catalogTable.setRowSelectionInterval(vr, vr);
            }
        }
        onProductSelected();
        recalcCart();
        revalidate();
        repaint();
    }

    // ---- accessors for automated UI verification

    public JTable getCatalogTable() {
        return catalogTable;
    }

    public JTable getCartTable() {
        return cartTable;
    }

    public AppButton getAddToCartButton() {
        return addToCartButton;
    }

    public AppButton getPlaceOrderButton() {
        return placeOrderButton;
    }

    public JTextField getQtyField() {
        return qtyField;
    }

    public JComboBox<FulfillmentType> getFulfillmentCombo() {
        return fulfillmentCombo;
    }
}
