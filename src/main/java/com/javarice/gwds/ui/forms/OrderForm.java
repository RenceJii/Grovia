package com.javarice.gwds.ui.forms;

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
import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.components.Card;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.FormPanel;
import com.javarice.gwds.ui.components.ModernTextField;
import com.javarice.gwds.ui.table.Column;
import com.javarice.gwds.ui.table.RecordTableModel;
import com.javarice.gwds.ui.table.TableStyler;
import com.javarice.gwds.ui.theme.FlatComboBoxUI;
import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.ui.theme.ThemeTypography;
import com.javarice.gwds.util.Format;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Create / edit form for orders: customer, cart builder with live wholesale / member
 * pricing, fulfillment and Cebu City delivery fee summary.
 * <p>
 * Built for fast, accurate order entry: products are found by typing part of the name,
 * category or supplier; every product shows the price this customer pays, its pack unit,
 * where the wholesale price starts and how much is in stock; a cart line is changed by
 * selecting it and entering the new quantity (0 removes it).
 */
public class OrderForm extends FormPanel {

    private final Services services;
    private final Order existing;
    private final List<Product> catalog;
    private final JComboBox<Customer> customer;
    private final JComboBox<FulfillmentType> fulfillment;
    private final JComboBox<OrderStatus> status;
    private final JComboBox<ServiceArea> area;
    private final JTextField address;
    private final JTextArea notes;
    private final ModernTextField search = new ModernTextField("");
    private final JComboBox<Product> productPick;
    private final JTextField qty;
    private final JLabel unitLabel = new JLabel(" ");
    private final JLabel pickInfo = new JLabel(" ");
    private final AppButton addLine;
    private final AppButton removeLine;
    private final JLabel cartMessage = new JLabel(" ");
    private final Map<Product, Integer> cart = new LinkedHashMap<>();
    private final Map<Product, Integer> originallyCommitted = new LinkedHashMap<>();
    private final RecordTableModel<OrderItem> cartModel;
    private final JTable cartTable;
    private final JLabel subtotalValue = valueLabel();
    private final JLabel deliveryValue = valueLabel();
    private final JLabel totalValue = valueLabel();
    private final JLabel deliveryNote = new JLabel(" ");
    private boolean filtering;

    /** Administrator: a new order (existing == null) or an edit of any order. */
    public OrderForm(Services services, Order existing) {
        this(services, existing, null);
    }

    /** Client: a new order for themselves; the customer is fixed and the order starts Pending. */
    public OrderForm(Services services, Customer client) {
        this(services, null, client);
    }

    /**
     * Client: a new order that starts as a copy of an earlier one, at today's prices. Lines whose
     * product is no longer sold, or short on stock, are dropped or lowered, and the form says so.
     */
    public static OrderForm reorder(Services services, Customer client, Order earlier) {
        OrderForm f = new OrderForm(services, null, client);
        f.copyLines(earlier);
        return f;
    }

    private OrderForm(Services services, Order existing, Customer client) {
        super(2);
        this.services = services;
        this.existing = existing;
        this.catalog = services.products.findOrderable();
        boolean edit = existing != null;
        boolean locked = edit && !existing.getStatus().isEditable();

        addSection("Customer & fulfillment");
        customer = addField("Customer", Fields.combo(client != null ? List.of(client) : services.customers.findAll()), true, 2,
                "Members get wholesale-item and delivery discounts; non-member orders are tagged \"Non-member\".");
        fulfillment = addField("Fulfillment", Fields.combo(Arrays.asList(FulfillmentType.values())), true);
        List<OrderStatus> statuses = edit ? Arrays.asList(OrderStatus.values())
                : client != null ? List.of(OrderStatus.PENDING)
                : Arrays.asList(OrderStatus.PENDING, OrderStatus.PREPARING);
        status = addField("Order Status", Fields.combo(statuses), true);
        area = addField("Delivery Barangay", Fields.combo(services.areas.findAll()), true);
        address = addField("Delivery Address", Fields.text(""), true);

        addSection("Order items");
        search.setName("order.search");
        search.setPlaceholder("Find a product: type part of its name, category or supplier");
        search.getAccessibleContext().setAccessibleName("Find a product by name, category or supplier");
        addFull(labeled("Find product", search));

        productPick = Fields.combo(catalog);
        productPick.setName("Product");
        productPick.setMaximumRowCount(8);
        productPick.setRenderer(new ProductRenderer());
        // two-line entries: rows take their own height, and the list is wider than the box
        productPick.putClientProperty(FlatComboBoxUI.VARIABLE_ROW_HEIGHT, Boolean.TRUE);
        productPick.putClientProperty(FlatComboBoxUI.POPUP_MIN_WIDTH, 600);
        productPick.setSelectedIndex(-1);
        qty = Fields.text("1");
        qty.setName("Quantity");
        qty.setPreferredSize(new Dimension(80, 38));
        unitLabel.setFont(Theme.font(Font.PLAIN, 12));
        unitLabel.setForeground(Theme.muted());
        addLine = new AppButton("Add to Cart", AppButton.Variant.PRIMARY);
        addLine.setName("order.addLine");
        removeLine = new AppButton("Remove Selected", AppButton.Variant.DANGER);
        removeLine.setName("order.removeLine");
        JPanel qtyBox = new JPanel(new BorderLayout(6, 0));
        qtyBox.setOpaque(false);
        qtyBox.add(qty, BorderLayout.CENTER);
        qtyBox.add(unitLabel, BorderLayout.EAST);
        unitLabel.setPreferredSize(new Dimension(92, 38));
        qtyBox.setPreferredSize(new Dimension(80 + 6 + 92, 38));
        JPanel picker = new JPanel(new GridBagLayout());
        picker.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.insets = new Insets(0, 0, 0, 8);
        gc.weightx = 1;
        picker.add(labeled("Product", productPick), gc);
        gc.weightx = 0;
        picker.add(labeled("Quantity", qtyBox), gc);
        gc.insets = new Insets(18, 0, 0, 0);
        picker.add(addLine, gc);
        addFull(picker);
        pickInfo.setFont(Theme.font(Font.PLAIN, 12));
        pickInfo.setForeground(Theme.muted());
        pickInfo.setName("order.pickInfo");
        addFull(pickInfo);

        cartModel = new RecordTableModel<>(List.of(
                Column.<OrderItem>withIcon("Product", 175, i -> i.getProduct().getName(),
                        i -> com.javarice.gwds.ui.components.ProductImages.thumb(i.getProduct().getName(), 24)),
                Column.<OrderItem>of("Qty", Column.Kind.INTEGER, 50, OrderItem::getQuantity),
                Column.<OrderItem>text("Unit", 115, i -> i.getProduct().getUnit()),
                Column.<OrderItem>of("Unit Price", Column.Kind.CURRENCY, 90, OrderItem::getAppliedUnitPrice),
                Column.<OrderItem>of("Pricing", Column.Kind.TEXT, 125, OrderItem::getPricingLabel),
                Column.<OrderItem>of("Line Total", Column.Kind.CURRENCY, 100, OrderItem::getLineTotal)));
        cartTable = new JTable(cartModel);
        cartTable.setName("order.cart");
        cartTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        cartTable.setToolTipText("Select a line to change its quantity; Delete removes it.");
        TableStyler.apply(cartTable, cartModel.getColumns());
        cartTable.setRowHeight(32);
        JScrollPane cartScroll = new JScrollPane(cartTable);
        cartScroll.setPreferredSize(new Dimension(600, 150));
        cartScroll.setBorder(BorderFactory.createLineBorder(Theme.border()));
        cartScroll.getViewport().setBackground(Theme.surface());
        addFull(cartScroll);
        cartMessage.setFont(Theme.font(Font.PLAIN, 12));
        cartMessage.setName("order.cartMessage");
        JPanel cartFooter = new JPanel(new BorderLayout());
        cartFooter.setOpaque(false);
        cartFooter.add(cartMessage, BorderLayout.CENTER);
        cartFooter.add(removeLine, BorderLayout.EAST);
        addFull(cartFooter);

        // summary
        Card summary = new Card(new BorderLayout(0, 6), 14);
        summary.setFill(Theme.surfaceAlt());
        JPanel grid = new JPanel(new GridLayout(3, 2, 0, 4));
        grid.setOpaque(false);
        grid.add(keyLabel("Items subtotal"));
        grid.add(subtotalValue);
        grid.add(keyLabel("Delivery fee"));
        grid.add(deliveryValue);
        JLabel totalKey = keyLabel("Order total");
        totalKey.setFont(Theme.font(Font.BOLD, 15));
        totalKey.setForeground(Theme.text());
        totalValue.setFont(Theme.font(Font.BOLD, 17));
        totalValue.setForeground(Theme.text());
        totalValue.setName("order.total");
        grid.add(totalKey);
        grid.add(totalValue);
        deliveryNote.setFont(Theme.font(Font.PLAIN, 12));
        deliveryNote.setName("order.deliveryNote");
        summary.add(grid, BorderLayout.CENTER);
        summary.add(deliveryNote, BorderLayout.SOUTH);
        addSection("Summary");
        addFull(summary);
        notes = Fields.area(edit ? existing.getNotes() : "", 2);
        addField("Notes", Fields.scroll(notes), false, 2, null);

        // populate
        if (edit) {
            customer.setSelectedItem(existing.getCustomer());
            fulfillment.setSelectedItem(existing.getFulfillment());
            status.setSelectedItem(existing.getStatus());
            if (existing.getDelivery() != null) {
                area.setSelectedItem(existing.getDelivery().getServiceArea());
                address.setText(existing.getDelivery().getAddress());
            } else {
                area.setSelectedItem(existing.getCustomer().getBarangay());
                address.setText(existing.getCustomer().getDeliveryAddress());
            }
            for (OrderItem i : existing.getItems()) {
                cart.merge(i.getProduct(), i.getQuantity(), Integer::sum);
                if (existing.getStatus() != OrderStatus.CANCELLED) {
                    originallyCommitted.merge(i.getProduct(), i.getQuantity(), Integer::sum);
                }
            }
        } else if (client != null) {
            customer.setSelectedItem(client);
            customer.setEnabled(false);
            status.setEnabled(false);
            area.setSelectedItem(client.getBarangay());
            address.setText(client.getDeliveryAddress());
            fulfillment.setSelectedItem(FulfillmentType.DELIVERY);
        } else {
            customer.setSelectedIndex(-1);
            area.setSelectedIndex(-1);
            fulfillment.setSelectedItem(FulfillmentType.DELIVERY);
        }
        if (locked) {
            customer.setEnabled(false);
            search.setEnabled(false);
            productPick.setEnabled(false);
            qty.setEnabled(false);
            addLine.setEnabled(false);
            removeLine.setEnabled(false);
        }

        customer.addActionListener(e -> {
            Customer c = (Customer) customer.getSelectedItem();
            if (c != null && (existing == null || existing.getDelivery() == null)) {
                area.setSelectedItem(c.getBarangay());
                address.setText(c.getDeliveryAddress());
            }
            productPick.repaint(); // prices shown in the list depend on membership
            updatePickInfo();
            recalc();
        });
        fulfillment.addActionListener(e -> {
            updateFulfillmentFields();
            recalc();
        });
        area.addActionListener(e -> recalc());
        search.getDocument().addDocumentListener(onChange(this::applySearch));
        search.addActionListener(e -> {
            if (productPick.getSelectedItem() != null) {
                qty.requestFocusInWindow();
                qty.selectAll();
            }
        });
        productPick.addActionListener(e -> {
            if (!filtering) {
                updatePickInfo();
            }
        });
        qty.getDocument().addDocumentListener(onChange(this::updatePickInfo));
        addLine.addActionListener(e -> addToCart());
        qty.addActionListener(e -> addToCart());
        removeLine.addActionListener(e -> removeFromCart());
        cartTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                editSelectedLine();
            }
        });
        cartTable.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "removeLine");
        cartTable.getActionMap().put("removeLine", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                removeFromCart();
            }
        });
        updateFulfillmentFields();
        updatePickInfo();
        recalc();
        if (locked) {
            setCartMessage("Items are locked because this order is " + existing.getStatus()
                    + ". You can still change its status and notes.", Theme.muted());
        }
    }

    // ---------------------------------------------------------------- product finder

    private static DocumentListener onChange(Runnable r) {
        return new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                r.run();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                r.run();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                r.run();
            }
        };
    }

    /** Narrows the product list to names, categories or suppliers containing the typed words. */
    private void applySearch() {
        String[] words = search.getText().trim().toLowerCase(Locale.ROOT).split("\\s+");
        Product selected = (Product) productPick.getSelectedItem();
        DefaultComboBoxModel<Product> model = new DefaultComboBoxModel<>();
        for (Product p : catalog) {
            String hay = (p.getName() + " " + p.getCategory() + " " + p.getSupplier().getCompanyName()).toLowerCase(Locale.ROOT);
            if (Arrays.stream(words).allMatch(hay::contains)) {
                model.addElement(p);
            }
        }
        filtering = true;
        productPick.setModel(model);
        if (model.getSize() == 1) {
            productPick.setSelectedIndex(0);
        } else if (selected != null && model.getIndexOf(selected) >= 0) {
            productPick.setSelectedItem(selected);
        } else {
            productPick.setSelectedIndex(-1);
        }
        filtering = false;
        if (model.getSize() == 0) {
            pickInfo.setForeground(Theme.dangerText());
            pickInfo.setText("No product matches \"" + search.getText().trim() + "\". Try fewer letters or the supplier's name.");
            unitLabel.setText(" ");
            addLine.setText("Add to Cart");
            return;
        }
        updatePickInfo();
        if (model.getSize() > 1 && search.isFocusOwner() && !search.getText().isBlank()) {
            productPick.showPopup();
        }
    }

    private Customer selectedCustomer() {
        return (Customer) customer.getSelectedItem();
    }

    /** One line under the picker: what this product costs this customer at this quantity, and what is left. */
    private void updatePickInfo() {
        Product p = (Product) productPick.getSelectedItem();
        if (p == null) {
            unitLabel.setText(" ");
            addLine.setText("Add to Cart");
            if (productPick.getItemCount() > 0) {
                pickInfo.setForeground(Theme.muted());
                pickInfo.setText(productPick.getItemCount() + " products available. Type above to narrow the list.");
            }
            return;
        }
        unitLabel.setText(p.getUnit());
        boolean inCart = cart.containsKey(p);
        addLine.setText(inCart ? "Update Quantity" : "Add to Cart");
        int q = parsedQuantity();
        int priced = Math.max(1, q);
        OrderItem line = services.orders.priceLine(p, priced, selectedCustomer());
        int available = p.getStockQuantity() + originallyCommitted.getOrDefault(p, 0);
        StringBuilder s = new StringBuilder();
        s.append(Format.peso(line.getAppliedUnitPrice())).append(" per ").append(p.getUnit())
                .append(" (").append(line.getPricingLabel()).append(")");
        if (q > 0) {
            s.append("  ·  for ").append(q).append(": ").append(Format.peso(line.getLineTotal()));
        }
        if (!p.isWholesaleApplicable(priced)) {
            double wsPrice = services.orders.priceLine(p, p.getWholesaleMinQty(), selectedCustomer()).getAppliedUnitPrice();
            s.append("  ·  wholesale from ").append(p.getWholesaleMinQty()).append(" (")
                    .append(Format.peso(wsPrice)).append(")");
        }
        s.append("  ·  ").append(available == 0 ? "out of stock" : available + " in stock");
        if (inCart) {
            s.append("  ·  ").append(cart.get(p)).append(" in cart");
        }
        pickInfo.setForeground(available == 0 || q > available ? Theme.dangerText() : Theme.muted());
        pickInfo.setText(s.toString());
    }

    private boolean memberSelected() {
        Customer c = selectedCustomer();
        return c != null && c.isMember();
    }

    /** -1 when the quantity field does not hold a whole number. */
    private int parsedQuantity() {
        try {
            return Integer.parseInt(qty.getText().trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * List entries in two drawn lines: the name (bold) and supplier, then the unit, this customer's
     * price, where wholesale starts and the stock. Painted directly (one renderer paints every row,
     * and a reused label layout would cut each row to the last row's widths); it stays a JLabel whose
     * text is the whole entry, so screen readers read each row. Too-long lines end in an ellipsis.
     */
    private final class ProductRenderer extends JLabel implements ListCellRenderer<Product> {
        private final Font nameFont = Theme.font(Font.BOLD, 13);
        private final Font factsFont = Theme.font(Font.PLAIN, 12);
        private final JLabel single = new JLabel();
        private String name = "";
        private String supplier = "";
        private String facts = "";
        private Color factsColor = Theme.muted();

        ProductRenderer() {
            setOpaque(true);
            single.setFont(Theme.font(Font.PLAIN, 13));
            single.setBorder(new EmptyBorder(0, 4, 0, 4));
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends Product> list, Product p, int index,
                                                      boolean selected, boolean focus) {
            if (p == null) {
                single.setText(productPick.getItemCount() == 0 ? "No matching product" : "Select a product");
                single.setForeground(Theme.muted());
                return single;
            }
            if (index < 0) { // the closed box: one short line
                single.setText(p.getName() + "  ·  " + p.getUnit());
                single.setForeground(Theme.text());
                return single;
            }
            Customer c = selectedCustomer();
            int available = p.getStockQuantity() + originallyCommitted.getOrDefault(p, 0);
            double onePrice = services.orders.priceLine(p, 1, c).getAppliedUnitPrice();
            double wsPrice = services.orders.priceLine(p, p.getWholesaleMinQty(), c).getAppliedUnitPrice();
            name = p.getName();
            supplier = p.getSupplier().getCompanyName();
            facts = p.getUnit() + "  ·  " + Format.peso(onePrice)
                    + "  ·  wholesale " + Format.peso(wsPrice)
                    + " from " + p.getWholesaleMinQty() + "  ·  "
                    + (available == 0 ? "OUT OF STOCK" : available + " in stock");
            factsColor = available == 0 ? Theme.dangerText() : p.isLowStock() ? Theme.warningText() : Theme.muted();
            setBackground(selected ? Theme.brandTint() : Theme.surface());
            setText(name + ", " + supplier + ", " + facts); // what assistive technology reads
            return this;
        }

        @Override
        public Dimension getPreferredSize() {
            // no width of its own: rows follow the list's width, so a long line ends in "…" instead of past the edge
            return new Dimension(1, 44);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            ThemeTypography.smooth(g2);
            g2.setColor(getBackground());
            g2.fillRect(0, 0, getWidth(), getHeight());
            int room = getWidth() - 20;
            g2.setFont(nameFont);
            g2.setColor(Theme.text());
            String shownName = fit(name, g2.getFontMetrics(), room);
            g2.drawString(shownName, 10, 19);
            int after = 10 + g2.getFontMetrics().stringWidth(shownName) + 10;
            g2.setFont(factsFont);
            g2.setColor(Theme.muted());
            g2.drawString(fit(supplier, g2.getFontMetrics(), room - (after - 10)), after, 19);
            g2.setColor(factsColor);
            g2.drawString(fit(facts, g2.getFontMetrics(), room), 10, 36);
            g2.dispose();
        }

        /** The text, cut to fit {@code width} with an ellipsis, so a cut line shows that it was cut. */
        private String fit(String s, FontMetrics fm, int width) {
            if (fm.stringWidth(s) <= width) {
                return s;
            }
            int n = s.length();
            while (n > 0 && fm.stringWidth(s.substring(0, n) + "…") > width) {
                n--;
            }
            return n == 0 ? "" : s.substring(0, n) + "…";
        }
    }

    // ---------------------------------------------------------------- cart

    private static JPanel labeled(String text, Component c) {
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setOpaque(false);
        JLabel l = new JLabel(text);
        l.setFont(Theme.font(Font.BOLD, 12));
        p.add(l, BorderLayout.NORTH);
        p.add(c, BorderLayout.CENTER);
        return p;
    }

    private static JLabel keyLabel(String s) {
        JLabel l = new JLabel(s);
        l.setFont(Theme.font(Font.PLAIN, 13));
        l.setForeground(Theme.muted());
        return l;
    }

    private static JLabel valueLabel() {
        JLabel l = new JLabel("", SwingConstants.RIGHT);
        l.setFont(Theme.font(Font.BOLD, 13));
        l.setForeground(Theme.text());
        return l;
    }

    private void setCartMessage(String text, Color color) {
        cartMessage.setText(text);
        cartMessage.setForeground(color);
    }

    private void updateFulfillmentFields() {
        boolean delivery = fulfillment.getSelectedItem() == FulfillmentType.DELIVERY;
        area.setEnabled(delivery);
        address.setEnabled(delivery);
    }

    /** Adds the product, or sets the quantity of a product already in the cart (0 removes it). */
    private void addToCart() {
        if (!addLine.isEnabled()) {
            return;
        }
        Product p = (Product) productPick.getSelectedItem();
        if (p == null) {
            setCartMessage("Select a product to add.", Theme.dangerText());
            return;
        }
        int q = parsedQuantity();
        if (q < 0) {
            setCartMessage("Quantity must be a whole number.", Theme.dangerText());
            return;
        }
        boolean update = cart.containsKey(p);
        if (q == 0 && update) {
            cart.remove(p);
            setCartMessage("Removed " + p.getName() + " from the cart.", Theme.muted());
            resetPicker();
            return;
        }
        if (q <= 0) {
            setCartMessage("Quantity must be at least 1.", Theme.dangerText());
            return;
        }
        int available = p.getStockQuantity() + originallyCommitted.getOrDefault(p, 0);
        if (q > available) {
            setCartMessage(available == 0 ? p.getName() + " is out of stock."
                    : "Insufficient stock: only " + available + " " + p.getUnit() + " of " + p.getName() + " available.",
                    Theme.dangerText());
            return;
        }
        cart.put(p, q);
        String tier = p.isWholesaleApplicable(q) ? "wholesale price applied"
                : "add " + (p.getWholesaleMinQty() - q) + " more for wholesale price";
        setCartMessage((update ? "Changed " + p.getName() + " to " + q + " " + p.getUnit()
                : "Added " + q + " × " + p.getName()) + " (" + tier + ").", Theme.successText());
        resetPicker();
    }

    /** Ready for the next product: search cleared and focused, quantity back to 1. */
    private void resetPicker() {
        cartTable.clearSelection();
        search.setText("");
        productPick.setSelectedIndex(-1);
        qty.setText("1");
        recalc();
        updatePickInfo();
        search.requestFocusInWindow();
    }

    /** Selecting a cart line puts it in the picker with its quantity, ready to change. */
    private void editSelectedLine() {
        int row = cartTable.getSelectedRow();
        if (row < 0 || !addLine.isEnabled()) {
            return;
        }
        Product p = cartModel.getRow(cartTable.convertRowIndexToModel(row)).getProduct();
        if (!search.getText().isEmpty()) {
            search.setText("");
        }
        if (((DefaultComboBoxModel<Product>) productPick.getModel()).getIndexOf(p) < 0) {
            productPick.addItem(p); // e.g. its supplier was unverified after the order was placed
        }
        productPick.setSelectedItem(p);
        qty.setText(String.valueOf(cart.getOrDefault(p, 0)));
        updatePickInfo();
        setCartMessage("Enter the new quantity for " + p.getName() + " and press Update Quantity (0 removes it).", Theme.muted());
    }

    private void removeFromCart() {
        if (!removeLine.isEnabled()) {
            return; // items are locked (the Delete key must not get around that)
        }
        int row = cartTable.getSelectedRow();
        if (row < 0) {
            setCartMessage("Select an item in the cart to remove.", Theme.dangerText());
            return;
        }
        OrderItem item = cartModel.getRow(cartTable.convertRowIndexToModel(row));
        cart.remove(item.getProduct());
        setCartMessage("Removed " + item.getProduct().getName() + " from the cart.", Theme.muted());
        resetPicker();
    }

    /** Fills the cart from an earlier order: same products and quantities where they can still be supplied. */
    private void copyLines(Order earlier) {
        List<String> changes = new ArrayList<>();
        for (OrderItem i : earlier.getItems()) {
            Product p = i.getProduct();
            if (!catalog.contains(p)) {
                changes.add(p.getName() + " is no longer available");
            } else if (p.getStockQuantity() == 0) {
                changes.add(p.getName() + " is out of stock");
            } else if (p.getStockQuantity() < i.getQuantity()) {
                cart.put(p, p.getStockQuantity());
                changes.add(p.getName() + " lowered from " + i.getQuantity() + " to " + p.getStockQuantity() + " " + p.getUnit()
                        + " (all in stock)");
            } else {
                cart.put(p, i.getQuantity());
            }
        }
        fulfillment.setSelectedItem(earlier.getFulfillment());
        if (earlier.getDelivery() != null) {
            area.setSelectedItem(earlier.getDelivery().getServiceArea());
            address.setText(earlier.getDelivery().getAddress());
        }
        notes.setText("Repeat of " + earlier.getCode());
        recalc();
        updatePickInfo();
        if (changes.isEmpty()) {
            setCartMessage("Copied every line of " + earlier.getCode() + " at today's prices. Change any quantity before placing.",
                    Theme.successText());
        } else {
            setCartMessage("Copied " + earlier.getCode() + " at today's prices. Check: " + String.join("; ", changes) + ".",
                    Theme.warningText());
        }
    }

    private boolean unchangedFromExisting() {
        if (existing == null || customer.getSelectedItem() != existing.getCustomer()) {
            return false;
        }
        Map<Product, Integer> original = new LinkedHashMap<>();
        for (OrderItem i : existing.getItems()) {
            original.merge(i.getProduct(), i.getQuantity(), Integer::sum);
        }
        return original.equals(cart);
    }

    private void recalc() {
        Customer c = selectedCustomer();
        List<OrderItem> items = new ArrayList<>();
        if (unchangedFromExisting()) {
            items.addAll(existing.getItems());
        } else {
            for (Map.Entry<Product, Integer> e : cart.entrySet()) {
                items.add(services.orders.priceLine(e.getKey(), e.getValue(), c));
            }
        }
        cartModel.setRows(items);
        double subtotal = 0;
        for (OrderItem i : items) {
            subtotal += i.getLineTotal();
        }
        double fee = 0;
        if (fulfillment.getSelectedItem() == FulfillmentType.PICKUP) {
            deliveryValue.setText(Format.peso(0));
            deliveryNote.setForeground(Theme.muted());
            deliveryNote.setText("Store pickup at the Grovia hub — no delivery fee.");
        } else {
            ServiceArea a = (ServiceArea) area.getSelectedItem();
            if (a == null) {
                deliveryValue.setText("—");
                deliveryNote.setForeground(Theme.muted());
                deliveryNote.setText("Select the delivery barangay to compute the distance-based fee.");
            } else if (existing != null && existing.getDelivery() != null && unchangedFromExisting()
                    && existing.getDelivery().getServiceArea() == a) {
                fee = existing.getDelivery().getDeliveryFee();
                deliveryValue.setText(Format.peso(fee));
                deliveryNote.setForeground(Theme.muted());
                deliveryNote.setText("Recorded fee for " + a.getBarangay() + " (" + Format.km(a.getDistanceKm()) + ").");
            } else {
                DeliveryQuote q = services.deliveries.quote(a, c);
                if (!q.isWithinServiceArea()) {
                    deliveryValue.setText("Not available");
                    deliveryNote.setForeground(Theme.dangerText());
                    deliveryNote.setText("Outside the service area: " + q.getMessage() + " Choose another barangay or store pickup.");
                } else {
                    fee = q.getFee();
                    deliveryValue.setText(Format.peso(fee));
                    deliveryNote.setForeground(Theme.muted());
                    deliveryNote.setText(a.getBarangay() + ": " + q.getMessage() + ", fee " + Format.peso(q.getFeeBeforeDiscount())
                            + (q.getDiscountAmount() > 0 ? ", member discount -" + Format.peso(q.getDiscountAmount()) : ""));
                }
            }
        }
        subtotalValue.setText(Format.peso(subtotal));
        totalValue.setText(Format.peso(subtotal + fee));
    }

    public OrderDraft toDraft() {
        OrderDraft d = new OrderDraft();
        d.setCustomer(selectedCustomer());
        for (Map.Entry<Product, Integer> e : cart.entrySet()) {
            d.addLine(e.getKey(), e.getValue());
        }
        d.setFulfillment((FulfillmentType) fulfillment.getSelectedItem());
        d.setArea((ServiceArea) area.getSelectedItem());
        d.setAddress(Fields.value(address));
        d.setStatus((OrderStatus) status.getSelectedItem());
        d.setNotes(notes.getText().trim());
        return d;
    }
}
