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
import java.awt.CardLayout;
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
import javax.swing.JComponent;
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
            Theme.dangerBg(), Theme.dangerText(), Theme.ARC_CARD, 12);
    private final WrapText warningText = new WrapText("", Theme.font(Font.BOLD, 12), Theme.dangerText());
    private String dismissedWarning;

    private final JLabel descLabel = new JLabel();
    private final SearchField search = new SearchField("Search products, categories, or suppliers...");
    private final JComboBox<String> categoryFilter = new JComboBox<>();
    private final JComboBox<String> supplierFilter = new JComboBox<>();
    private final javax.swing.JCheckBox inStockOnly = Fields.checkBox("In Stock only", false);
    private final JScrollPane catalogScroll;
    private final JScrollPane cartScroll;
    private final CardLayout catalogCards = new CardLayout();
    private final JPanel catalogHolder = new JPanel(catalogCards);
    private final CardLayout cartCards = new CardLayout();
    private final JPanel cartHolder = new JPanel(cartCards);
    private final RecordTableModel<Product> catalogModel;
    private final JTable catalogTable;
    private final TableRowSorter<RecordTableModel<Product>> catalogSorter;

    // Product detail + Add to Cart card
    private final JLabel detailImage = new JLabel();
    private final JLabel detailName = new JLabel("Select a product");
    private final JLabel detailMeta = new JLabel("Click a product row on the left to view details.");
    private final StatusBadge detailStockBadge = new StatusBadge();
    private final WrapText detailDesc = new WrapText("", Theme.font(Font.PLAIN, 12), Theme.muted());
    private final JLabel detailPricing = new JLabel(" ");
    private final JLabel wholesaleNudge = new JLabel(" ");
    private final JTextField qtyField = Fields.text("1");
    private final AppButton addToCartButton = new AppButton("Add to Cart", AppButton.Variant.SECONDARY);

    // Purchase Order Cart card
    private final Map<Product, Integer> cart = new LinkedHashMap<>();
    private final RecordTableModel<OrderItem> cartModel;
    private final JTable cartTable;
    private final AppButton decCartButton = new AppButton("−", AppButton.Variant.SECONDARY).compact();
    private final AppButton incCartButton = new AppButton("+", AppButton.Variant.SECONDARY).compact();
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
        title.setForeground(Theme.text());
        title.setAlignmentX(LEFT_ALIGNMENT);
        descLabel.setFont(Theme.font(Font.PLAIN, 13));
        descLabel.setForeground(Theme.muted());
        descLabel.setAlignmentX(LEFT_ALIGNMENT);

        warningBanner.setName("client.warningBanner");
        warningBanner.setAlignmentX(LEFT_ALIGNMENT);
        warningBanner.add(warningText, BorderLayout.CENTER);
        AppButton dismissWarn = new AppButton("Dismiss", AppButton.Variant.SECONDARY).compact();
        dismissWarn.addActionListener(e -> {
            dismissedWarning = client.getWarningNotice();
            warningBanner.setVisible(false);
        });
        warningBanner.add(dismissWarn, BorderLayout.EAST);
        warningBanner.setVisible(false);

        north.add(title);
        north.add(Box.createVerticalStrut(3));
        north.add(descLabel);
        north.add(Box.createVerticalStrut(8));
        north.add(warningBanner);

        // ---- left: catalog search + filters + table
        Card catalogCard = new Card(new BorderLayout(0, 10), 14);
        JPanel catalogTools = new JPanel(new BorderLayout(8, 6));
        catalogTools.setOpaque(false);
        search.setName("shop.search");
        search.setPreferredSize(new Dimension(210, 36));
        JPanel filterRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        filterRow.setOpaque(false);
        categoryFilter.setName("shop.filter");
        categoryFilter.setPreferredSize(new Dimension(145, 36));
        supplierFilter.setName("shop.supplierFilter");
        supplierFilter.setPreferredSize(new Dimension(155, 36));
        inStockOnly.setName("shop.inStockOnly");
        filterRow.add(inStockOnly);
        filterRow.add(supplierFilter);
        filterRow.add(categoryFilter);
        catalogTools.add(search, BorderLayout.CENTER);
        catalogTools.add(filterRow, BorderLayout.EAST);

        catalogModel = new RecordTableModel<>(List.of(
                Column.withIcon("Product", 215, Product::getName, p -> ProductImages.thumb(p.getName(), 30)),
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
        TableStyler.styleScrollPane(catalogScroll);

        com.javarice.gwds.ui.common.EmptyState catalogEmpty = new com.javarice.gwds.ui.common.EmptyState(
                "Clear filters", AppButton.Variant.SECONDARY, () -> {
                    search.setText("");
                    inStockOnly.setSelected(false);
                    if (categoryFilter.getItemCount() > 0) {
                        categoryFilter.setSelectedIndex(0);
                    }
                    if (supplierFilter.getItemCount() > 0) {
                        supplierFilter.setSelectedIndex(0);
                    }
                    applyFilter();
                });
        catalogEmpty.setTexts("No matching products", "Adjust your search or filters to see available wholesale goods.");
        catalogHolder.setOpaque(false);
        catalogHolder.add(catalogScroll, "table");
        catalogHolder.add(catalogEmpty, "empty");

        catalogCard.add(catalogTools, BorderLayout.NORTH);
        catalogCard.add(catalogHolder, BorderLayout.CENTER);

        // ---- right top: selected product details + Add to Cart
        Card detailCard = new Card(new BorderLayout(0, 8), 16);
        detailCard.setAccentBar(Theme::brand);
        JPanel detailTop = new JPanel(new BorderLayout(12, 0));
        detailTop.setOpaque(false);
        detailImage.setPreferredSize(new Dimension(72, 72));
        detailImage.setHorizontalAlignment(SwingConstants.CENTER);
        JPanel detailHead = new JPanel();
        detailHead.setOpaque(false);
        detailHead.setLayout(new BoxLayout(detailHead, BoxLayout.Y_AXIS));
        detailName.setFont(Theme.font(Font.BOLD, 16));
        detailName.setForeground(Theme.text());
        detailMeta.setFont(Theme.font(Font.PLAIN, 12));
        detailMeta.setForeground(Theme.muted());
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
        detailPricing.setForeground(Theme.brand());
        wholesaleNudge.setFont(Theme.font(Font.BOLD, 11));
        wholesaleNudge.setForeground(Theme.successText());
        wholesaleNudge.setAlignmentX(LEFT_ALIGNMENT);
        detailMid.add(detailPricing);
        detailMid.add(Box.createVerticalStrut(3));
        detailMid.add(wholesaleNudge);
        detailMid.add(Box.createVerticalStrut(4));
        detailMid.add(detailDesc);

        JPanel addRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        addRow.setOpaque(false);
        JLabel qLbl = new JLabel("Qty:");
        qLbl.setFont(Theme.font(Font.BOLD, 12));
        qLbl.setForeground(Theme.text());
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
        cartTitle.setForeground(Theme.text());
        JPanel cartBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        cartBtns.setOpaque(false);
        decCartButton.setName("shop.decCart");
        decCartButton.setToolTipText("Decrease selected cart quantity by 1");
        incCartButton.setName("shop.incCart");
        incCartButton.setToolTipText("Increase selected cart quantity by 1");
        removeCartButton.setName("shop.removeCart");
        clearCartButton.setName("shop.clearCart");
        cartBtns.add(decCartButton);
        cartBtns.add(incCartButton);
        cartBtns.add(removeCartButton);
        cartBtns.add(clearCartButton);
        cartHead.add(cartTitle, BorderLayout.WEST);
        cartHead.add(cartBtns, BorderLayout.EAST);

        cartModel = new RecordTableModel<>(List.of(
                Column.withIcon("Product", 160, i -> i.getProduct().getName(),
                        i -> ProductImages.thumb(i.getProduct().getName(), 24)),
                Column.of("Qty", Column.Kind.INTEGER, 45, OrderItem::getQuantity),
                Column.of("Unit Price", Column.Kind.CURRENCY, 85, OrderItem::getAppliedUnitPrice),
                Column.of("Line Total", Column.Kind.CURRENCY, 90, OrderItem::getLineTotal)));
        cartTable = new FitTable(cartModel);
        cartTable.setName("shop.cart");
        TableStyler.apply(cartTable, cartModel.getColumns());
        cartTable.setRowHeight(34);
        cartScroll = new JScrollPane(cartTable);
        cartScroll.setBorder(BorderFactory.createLineBorder(Theme.border()));
        TableStyler.styleScrollPane(cartScroll);
        cartScroll.setPreferredSize(new Dimension(360, 130));
        JLabel emptyCartHint = new JLabel("Your cart is empty. Select a product on the left to start an order.", SwingConstants.CENTER);
        emptyCartHint.setFont(Theme.font(Font.PLAIN, 12));
        emptyCartHint.setForeground(Theme.muted());
        emptyCartHint.setBorder(BorderFactory.createLineBorder(Theme.border()));
        emptyCartHint.setPreferredSize(new Dimension(360, 130));
        cartHolder.setOpaque(false);
        cartHolder.add(cartScroll, "table");
        cartHolder.add(emptyCartHint, "empty");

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
        totK.setForeground(Theme.text());
        totalLabel.setFont(Theme.mono(Font.BOLD, 16));
        totalLabel.setForeground(Theme.text());
        totalLabel.setName("shop.total");
        totals.add(totK);
        totals.add(totalLabel);
        checkout.add(totals);

        deliveryHint.setFont(Theme.font(Font.PLAIN, 11));
        deliveryHint.setForeground(Theme.muted());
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
        cartCenter.add(cartHolder, BorderLayout.CENTER);
        cartCenter.add(checkout, BorderLayout.SOUTH);

        cartCard.add(cartHead, BorderLayout.NORTH);
        cartCard.add(cartCenter, BorderLayout.CENTER);

        class RightScrollBody extends JPanel implements javax.swing.Scrollable {
            RightScrollBody() {
                super(new BorderLayout(0, 12));
                setOpaque(false);
            }

            @Override
            public Dimension getPreferredScrollableViewportSize() {
                return getPreferredSize();
            }

            @Override
            public int getScrollableUnitIncrement(java.awt.Rectangle r, int o, int d) {
                return 20;
            }

            @Override
            public int getScrollableBlockIncrement(java.awt.Rectangle r, int o, int d) {
                return 80;
            }

            @Override
            public boolean getScrollableTracksViewportWidth() {
                return true;
            }

            @Override
            public boolean getScrollableTracksViewportHeight() {
                return false;
            }
        }
        RightScrollBody rightCol = new RightScrollBody();
        rightCol.add(detailCard, BorderLayout.NORTH);
        rightCol.add(cartCard, BorderLayout.CENTER);
        JScrollPane rightScroll = new JScrollPane(rightCol);
        rightScroll.setBorder(BorderFactory.createEmptyBorder());
        rightScroll.setOpaque(false);
        rightScroll.getViewport().setOpaque(false);
        rightScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        rightScroll.getVerticalScrollBar().setUnitIncrement(20);
        rightScroll.setPreferredSize(new Dimension(435, 500));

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
        split.add(rightScroll, gbc);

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
        l.setForeground(Theme.text());
        p.add(l, BorderLayout.NORTH);
        p.add(comp, BorderLayout.CENTER);
        return p;
    }

    private static JLabel mutedLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.font(Font.PLAIN, 12));
        l.setForeground(Theme.muted());
        return l;
    }

    private static JLabel valueLabel() {
        JLabel l = new JLabel("—", SwingConstants.RIGHT);
        l.setFont(Theme.mono(Font.BOLD, 12));
        l.setForeground(Theme.text());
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
        supplierFilter.addActionListener(e -> applyFilter());
        inStockOnly.addActionListener(e -> applyFilter());
        search.registerKeyboardAction(e -> {
            search.setText("");
            applyFilter();
        }, javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_FOCUSED);
        registerKeyboardAction(e -> search.requestFocusInWindow(),
                javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F, java.awt.Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()),
                JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
        catalogTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                onProductSelected();
            }
        });
        catalogTable.getInputMap(JComponent.WHEN_FOCUSED).put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ENTER, 0), "shop.focusQty");
        catalogTable.getActionMap().put("shop.focusQty", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                qtyField.requestFocusInWindow();
                qtyField.selectAll();
            }
        });
        addToCartButton.addActionListener(e -> addSelectedToCart());
        qtyField.addActionListener(e -> addSelectedToCart());
        cartTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                syncSelectionFromCart();
            }
        });
        cartTable.getInputMap(JComponent.WHEN_FOCUSED).put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_DELETE, 0), "shop.delCart");
        cartTable.getActionMap().put("shop.delCart", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                removeSelectedCartItem();
            }
        });
        decCartButton.addActionListener(e -> adjustSelectedCartQty(-1));
        incCartButton.addActionListener(e -> adjustSelectedCartQty(1));
        removeCartButton.addActionListener(e -> removeSelectedCartItem());
        clearCartButton.addActionListener(e -> {
            if (cart.isEmpty()) {
                return;
            }
            if (Dialogs.confirm(SwingUtilities.getWindowAncestor(this), "Clear Cart",
                    "Remove all " + cart.size() + " item(s) from your purchase order cart?", "Clear Cart")) {
                cart.clear();
                recalcCart();
                onProductSelected();
            }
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
        boolean inCart = cart.containsKey(p);
        int curQty = cart.getOrDefault(p, 1);
        qtyField.setText(String.valueOf(curQty));
        addToCartButton.setText(inCart ? "Update Cart Qty" : "Add to Cart");
        if (p.getWholesaleMinQty() > 1 && curQty < p.getWholesaleMinQty() && p.getStockQuantity() >= p.getWholesaleMinQty()) {
            int more = p.getWholesaleMinQty() - curQty;
            wholesaleNudge.setText("Tip: Order " + p.getWholesaleMinQty() + "+ (" + more + " more) to unlock "
                    + Format.peso(ws.getAppliedUnitPrice()) + " wholesale pricing.");
        } else if (curQty >= p.getWholesaleMinQty()) {
            wholesaleNudge.setText("Wholesale pricing unlocked (" + Format.peso(ws.getAppliedUnitPrice()) + " / " + p.getUnit() + ").");
        } else {
            wholesaleNudge.setText(" ");
        }
    }

    private void syncSelectionFromCart() {
        int row = cartTable.getSelectedRow();
        if (row < 0) {
            return;
        }
        OrderItem item = cartModel.getRow(row);
        int modelIdx = catalogModel.indexOf(item.getProduct());
        if (modelIdx >= 0) {
            int viewIdx = catalogTable.convertRowIndexToView(modelIdx);
            if (viewIdx >= 0) {
                catalogTable.setRowSelectionInterval(viewIdx, viewIdx);
            }
        }
    }

    private void adjustSelectedCartQty(int delta) {
        int row = cartTable.getSelectedRow();
        if (row < 0) {
            Toast.info(this, "Select a cart line to adjust its quantity.");
            return;
        }
        OrderItem item = cartModel.getRow(row);
        Product p = item.getProduct();
        int next = item.getQuantity() + delta;
        if (next <= 0) {
            cart.remove(p);
        } else if (next > p.getStockQuantity()) {
            Toast.error(this, "Only " + p.getStockQuantity() + " " + p.getUnit() + " of " + p.getName() + " available.");
            return;
        } else {
            cart.put(p, next);
        }
        recalcCart();
        onProductSelected();
        if (next > 0 && row < cartTable.getRowCount()) {
            cartTable.setRowSelectionInterval(row, row);
        }
    }

    /** Loads items from a past order directly into the Shop cart (for 1-click Reorder). */
    public void loadOrderIntoCart(com.javarice.gwds.model.Order order) {
        if (order == null || order.getItems().isEmpty()) {
            return;
        }
        cart.clear();
        int skipped = 0;
        int clamped = 0;
        for (OrderItem it : order.getItems()) {
            Product p = it.getProduct();
            if (p == null || !services.products.existsInOrderable(p) || p.getStockQuantity() <= 0) {
                skipped++;
                continue;
            }
            int q = Math.min(it.getQuantity(), p.getStockQuantity());
            if (q < it.getQuantity()) {
                clamped++;
            }
            cart.put(p, q);
        }
        fulfillmentCombo.setSelectedItem(order.getFulfillment());
        if (order.getDelivery() != null) {
            areaCombo.setSelectedItem(order.getDelivery().getServiceArea());
            addressField.setText(order.getDelivery().getAddress());
        }
        recalcCart();
        onProductSelected();
        if (skipped > 0 || clamped > 0) {
            Toast.info(this, "Loaded " + order.getCode() + " into cart (" + skipped + " unavailable, " + clamped + " adjusted for current stock).");
        } else {
            Toast.success(this, "Loaded " + order.getCode() + " into your Shop cart at today's pricing.");
        }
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
        boolean existed = cart.containsKey(p);
        cart.put(p, q);
        onProductSelected();
        recalcCart();
        Toast.success(this, (existed ? "Updated " : "Added ") + q + " × " + p.getName() + " in cart.");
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
        cartCards.show(cartHolder, lines.isEmpty() ? "empty" : "table");

        double fee = 0;
        if (fulfillmentCombo.getSelectedItem() == FulfillmentType.PICKUP) {
            deliveryFeeLabel.setText(Format.peso(0));
            deliveryHint.setForeground(Theme.muted());
            deliveryHint.setText("Store Pickup — no delivery fee.");
        } else {
            ServiceArea area = (ServiceArea) areaCombo.getSelectedItem();
            DeliveryQuote q = services.deliveries.quote(area, client);
            if (!q.isWithinServiceArea()) {
                deliveryFeeLabel.setText("N/A");
                deliveryHint.setForeground(Theme.dangerText());
                deliveryHint.setText(q.getMessage());
            } else {
                fee = q.getFee();
                deliveryFeeLabel.setText(Format.peso(fee));
                deliveryHint.setForeground(Theme.muted());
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
        com.javarice.gwds.ui.common.UiAsync.run(this, services.savesToDatabase(),
                () -> {
                    if (services.savesToDatabase()) {
                        services.syncFromDatabase();
                    }
                    return services.orders.placeForClient(client, draft);
                },
                placed -> {
                    cart.clear();
                    notesField.setText("");
                    refresh();
                    Toast.success(this, "Purchase Order " + placed.getCode() + " placed (" + Format.peso(placed.getTotalAmount()) + ").");
                },
                ex -> {
                    if (services.savesToDatabase()) {
                        com.javarice.gwds.ui.common.UiAsync.syncAndRefresh(services, this::refresh);
                    }
                    Dialogs.error(SwingUtilities.getWindowAncestor(this), "Place Purchase Order", ex.getMessage());
                },
                null,
                placeOrderButton);
    }

    private void applyFilter() {
        String q = search.getText().trim().toLowerCase();
        String cat = categoryFilter.getSelectedIndex() > 0 ? (String) categoryFilter.getSelectedItem() : null;
        String sup = supplierFilter.getSelectedIndex() > 0 ? (String) supplierFilter.getSelectedItem() : null;
        boolean stockOnly = inStockOnly.isSelected();
        catalogSorter.setRowFilter(new RowFilter<RecordTableModel<Product>, Integer>() {
            @Override
            public boolean include(Entry<? extends RecordTableModel<Product>, ? extends Integer> entry) {
                Product p = catalogModel.getRow(entry.getIdentifier());
                if (stockOnly && p.getStockQuantity() <= 0) {
                    return false;
                }
                if (cat != null && !p.getCategory().equalsIgnoreCase(cat)) {
                    return false;
                }
                if (sup != null && (p.getSupplier() == null || !p.getSupplier().getCompanyName().equalsIgnoreCase(sup))) {
                    return false;
                }
                if (q.isEmpty()) {
                    return true;
                }
                String hay = (p.getName() + " " + p.getCategory() + " " + p.getSupplier().getCompanyName()).toLowerCase();
                return hay.contains(q);
            }
        });
        catalogCards.show(catalogHolder, catalogTable.getRowCount() == 0 ? "empty" : "table");
    }

    @Override
    public void refreshTheme() {
        catalogTable.setBackground(Theme.surface());
        cartTable.setBackground(Theme.surface());
        catalogScroll.setBorder(BorderFactory.createLineBorder(Theme.border()));
        TableStyler.styleScrollPane(catalogScroll);
        cartScroll.setBorder(BorderFactory.createLineBorder(Theme.border()));
        TableStyler.styleScrollPane(cartScroll);
        warningBanner.setFill(Theme.dangerBg());
        warningBanner.setBorderColor(Theme.dangerText());
        warningText.setForeground(Theme.dangerText());
        detailPricing.setForeground(Theme.brand());
        wholesaleNudge.setForeground(Theme.successText());
        detailDesc.setForeground(Theme.muted());
        totalLabel.setForeground(Theme.text());
        recalcCart();
    }

    @Override
    public void refresh() {
        descLabel.setText(client.isMember()
                ? "Click any product to view details and Add to Cart. Your " + client.getMembershipTier() + " member pricing is applied."
                : "Click any product to view details and Add to Cart. Wholesale prices apply from the minimum quantity.");
        String warnMsg = client.getWarningNotice();
        if (warnMsg != null && !warnMsg.isBlank() && !warnMsg.equals(dismissedWarning)) {
            warningText.setText("Admin Warning Notice: " + warnMsg);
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

        Object currentSup = supplierFilter.getSelectedItem();
        supplierFilter.removeAllItems();
        supplierFilter.addItem("All suppliers");
        java.util.Set<String> supNames = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Product p : services.products.findOrderable()) {
            if (p.getSupplier() != null) {
                supNames.add(p.getSupplier().getCompanyName());
            }
        }
        for (String s : supNames) {
            supplierFilter.addItem(s);
        }
        if (currentSup != null) {
            supplierFilter.setSelectedItem(currentSup);
        }

        ServiceArea selectedArea = (ServiceArea) areaCombo.getSelectedItem();
        areaCombo.removeAllItems();
        for (ServiceArea a : services.areas.findAll()) {
            areaCombo.addItem(a);
        }
        if (selectedArea != null) {
            areaCombo.setSelectedItem(selectedArea);
        } else if (client.getBarangay() != null) {
            areaCombo.setSelectedItem(client.getBarangay());
        }

        Product sel = selectedProduct();
        reconcileCartWithStock();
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

    private void reconcileCartWithStock() {
        int removed = 0;
        int lowered = 0;
        java.util.Iterator<Map.Entry<Product, Integer>> it = cart.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Product, Integer> e = it.next();
            Product p = e.getKey();
            int avail = p.getStockQuantity();
            if (!p.isRegistered() || avail <= 0 || !services.products.existsInOrderable(p)) {
                it.remove();
                removed++;
            } else if (e.getValue() > avail) {
                e.setValue(avail);
                lowered++;
            }
        }
        if ((removed > 0 || lowered > 0) && isShowing()) {
            Toast.info(this, "Cart updated to match live inventory (" + removed + " removed, " + lowered + " lowered).");
        }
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
