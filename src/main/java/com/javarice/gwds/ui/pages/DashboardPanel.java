package com.javarice.gwds.ui.pages;

import com.javarice.gwds.model.Administrator;
import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.Delivery;
import com.javarice.gwds.model.DeliveryStatus;
import com.javarice.gwds.model.MembershipStatus;
import com.javarice.gwds.model.Order;
import com.javarice.gwds.model.OrderItem;
import com.javarice.gwds.model.OrderStatus;
import com.javarice.gwds.model.Product;
import com.javarice.gwds.model.RestockTransaction;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.ui.common.Refreshable;
import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.components.BarChart;
import com.javarice.gwds.ui.components.Card;
import com.javarice.gwds.ui.components.Glyphs;
import com.javarice.gwds.ui.components.Logos;
import com.javarice.gwds.ui.components.ProductImages;
import com.javarice.gwds.ui.components.StatusBadge;
import com.javarice.gwds.ui.components.Responsive;
import com.javarice.gwds.ui.table.Column;
import com.javarice.gwds.ui.table.FitTable;
import com.javarice.gwds.ui.table.RecordTableModel;
import com.javarice.gwds.ui.table.TableStyler;
import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.ui.theme.ThemePalette;
import com.javarice.gwds.util.Format;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;

/**
 * Overview of sales, open orders, stock, top products, memberships and suppliers, computed
 * from the in-memory collections each time the page is shown.
 */
public class DashboardPanel extends JPanel implements Refreshable {

    private final Services services;
    private final Consumer<String> navigator;
    private final StatCard inTransit = new StatCard("Out for delivery", "deliveries");
    private final StatCard customers = new StatCard("Customers", "customers");
    private final StatCard pending = new StatCard("Membership reviews", "alert");
    private final StatCard suppliersCard = new StatCard("Suppliers", "suppliers");
    private final BarChart salesChart = new BarChart(false, Format::peso);
    private final BarChart categoryChart = new BarChart(true, Format::peso);
    private final RecordTableModel<Product> lowStock;
    private final JLabel greeting = new JLabel();
    private final JLabel summary = new JLabel();
    private final JLabel salesValue = new JLabel("-");
    private final JLabel salesCaption = new JLabel(" ");
    private final JLabel openCount = new JLabel("-");
    private final JPanel openList = new JPanel();
    private final JPanel attention = new JPanel();
    private final JLabel inventoryNote = new JLabel(" ");
    private final JPanel topProducts = new JPanel(new GridLayout(1, 3, 14, 0));
    private final JPanel logoStrip = new JPanel(new GridLayout(0, 9, 12, 12));

    public DashboardPanel(Services services, Consumer<String> navigator) {
        this.services = services;
        this.navigator = navigator;
        setLayout(new BorderLayout());
        setOpaque(false);

        lowStock = new RecordTableModel<>(List.of(
                Column.<Product>text("Product", 170, Product::getName),
                Column.<Product>of("In stock", Column.Kind.INTEGER, 70, Product::getStockQuantity),
                Column.<Product>text("Unit", 120, Product::getUnit),
                Column.<Product>of("Reorder at", Column.Kind.INTEGER, 80, Product::getReorderLevel),
                Column.<Product>text("Supplier", 200, p -> p.getSupplier().getCompanyName()),
                Column.<Product>text("Supplier phone", 120, p -> p.getSupplier().getContactNumber()),
                Column.<Product>of("Status", Column.Kind.STATUS, 120, Product::getStockStatus)));

        Page page = new Page();
        page.setLayout(new BoxLayout(page, BoxLayout.Y_AXIS));
        page.setOpaque(false);
        page.setBorder(new EmptyBorder(10, Theme.SPACE_XL, Theme.SPACE_XL, Theme.SPACE_XL));

        page.add(row(header()));
        page.add(Box.createVerticalStrut(22));
        page.add(row(mainRow()));
        page.add(Box.createVerticalStrut(Theme.SPACE_MD));
        page.add(row(tableCard("Low stock: reorder these", "At or below their reorder level, lowest stock first",
                lowStock, "restocks", "Record Restock")));
        page.add(Box.createVerticalStrut(Theme.SPACE_MD));
        JPanel stats = new JPanel(new GridLayout(1, 4, Theme.SPACE_MD, Theme.SPACE_MD));
        stats.setOpaque(false);
        Responsive.onWidth(stats, w -> {
            stats.setLayout(new GridLayout(0, w < 1000 ? 2 : 4, Theme.SPACE_MD, Theme.SPACE_MD));
            stats.revalidate();
        });
        for (StatCard c : new StatCard[]{inTransit, customers, pending, suppliersCard}) {
            stats.add(c);
        }
        page.add(row(stats));
        page.add(Box.createVerticalStrut(Theme.SPACE_MD));
        JPanel middle = new JPanel(new GridLayout(1, 2, Theme.SPACE_MD, 0));
        middle.setOpaque(false);
        middle.add(topProductsCard());
        middle.add(chartCard("Inventory value by category", inventoryNote, categoryChart, 250));
        page.add(row(middle));
        page.add(Box.createVerticalStrut(Theme.SPACE_MD));
        page.add(row(supplierCard()));

        JScrollPane scroll = new JScrollPane(page);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        add(scroll, BorderLayout.CENTER);
        refresh();
    }

    /** Full-width section whose height follows its current content (BoxLayout would otherwise stretch or clip it). */
    private static JComponent row(JComponent c) {
        JPanel wrap = new JPanel(new BorderLayout()) {
            @Override
            public Dimension getMaximumSize() {
                return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
            }
        };
        wrap.setOpaque(false);
        wrap.setAlignmentX(LEFT_ALIGNMENT);
        wrap.add(c);
        return wrap;
    }

    // ---------------------------------------------------------------- header

    private JComponent header() {
        JPanel head = new JPanel(new BorderLayout(20, 0));
        head.setOpaque(false);
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        greeting.setFont(Theme.display(34));
        greeting.setForeground(Theme.TEXT);
        summary.setFont(Theme.font(Font.PLAIN, 14));
        summary.setForeground(Theme.MUTED);
        text.add(greeting);
        text.add(Box.createVerticalStrut(4));
        text.add(summary);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actions.setOpaque(false);
        AppButton reviews = new AppButton("Review Memberships", AppButton.Variant.SECONDARY);
        reviews.addActionListener(e -> navigator.accept("customers"));
        AppButton restock = new AppButton("Record Restock", AppButton.Variant.SECONDARY);
        restock.setIcon(Glyphs.of("restocks", Theme.TEXT, 16));
        restock.addActionListener(e -> navigator.accept("restocks"));
        AppButton newOrder = new AppButton("New Order", AppButton.Variant.ACCENT);
        newOrder.setIcon(Glyphs.of("plus", Theme.PRIMARY, 16));
        newOrder.addActionListener(e -> navigator.accept("orders"));
        actions.add(reviews);
        actions.add(restock);
        actions.add(newOrder);
        JPanel actionWrap = new JPanel(new BorderLayout());
        actionWrap.setOpaque(false);
        actionWrap.add(actions, BorderLayout.SOUTH);
        head.add(text, BorderLayout.CENTER);
        head.add(actionWrap, BorderLayout.EAST);
        // narrow window: move the action buttons below the greeting instead of truncating it
        Responsive.onWidth(head, w -> {
            boolean stack = text.getPreferredSize().width + actionWrap.getPreferredSize().width + 40 > w;
            BorderLayout bl = (BorderLayout) head.getLayout();
            if (stack == (bl.getLayoutComponent(BorderLayout.SOUTH) == actionWrap)) {
                return;
            }
            head.remove(actionWrap);
            head.add(actionWrap, stack ? BorderLayout.SOUTH : BorderLayout.EAST);
            bl.setVgap(stack ? 14 : 0);
            ((FlowLayout) actions.getLayout()).setAlignment(stack ? FlowLayout.LEFT : FlowLayout.RIGHT);
            head.revalidate();
        });
        return head;
    }

    // ---------------------------------------------------------------- main row

    private JComponent mainRow() {
        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);
        JComponent sales = salesCard();
        JComponent open = openOrdersCard();
        JComponent side = attentionCard();
        Runnable[] wide = new Runnable[2];
        wide[0] = () -> {
            grid.removeAll();
            grid.add(sales, gbc(0, 0, 1, 2.2, new Insets(0, 0, 0, Theme.SPACE_MD)));
            grid.add(open, gbc(1, 0, 1, 1.35, new Insets(0, 0, 0, Theme.SPACE_MD)));
            grid.add(side, gbc(2, 0, 1, 1.0, new Insets(0, 0, 0, 0)));
        };
        wide[1] = () -> {
            grid.removeAll();
            grid.add(sales, gbc(0, 0, 2, 1, new Insets(0, 0, Theme.SPACE_MD, 0)));
            grid.add(open, gbc(0, 1, 1, 1.3, new Insets(0, 0, 0, Theme.SPACE_MD)));
            grid.add(side, gbc(1, 1, 1, 1, new Insets(0, 0, 0, 0)));
        };
        wide[0].run();
        boolean[] narrow = {false};
        Responsive.onWidth(grid, w -> {
            boolean n = w < 1080;
            if (n != narrow[0]) {
                narrow[0] = n;
                (n ? wide[1] : wide[0]).run();
                grid.revalidate();
            }
        });
        return grid;
    }

    private static GridBagConstraints gbc(int x, int y, int span, double weight, Insets insets) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = x;
        c.gridy = y;
        c.gridwidth = span;
        c.weightx = weight;
        c.weighty = 1;
        c.fill = GridBagConstraints.BOTH;
        c.insets = insets;
        return c;
    }

    private JComponent salesCard() {
        Card card = new Card(new BorderLayout(0, 10), 22);
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        JLabel label = new JLabel("Total sales revenue");
        label.setFont(Theme.font(Font.PLAIN, 13));
        label.setForeground(Theme.MUTED);
        salesValue.setFont(Theme.mono(Font.BOLD, 34));
        salesValue.setForeground(Theme.TEXT);
        JPanel chipRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        chipRow.setOpaque(false);
        JLabel in = new JLabel("in the  ");
        in.setFont(Theme.font(Font.PLAIN, 12));
        in.setForeground(Theme.MUTED);
        chipRow.add(in);
        chipRow.add(new SoftChip("past 7 days"));
        salesCaption.setFont(Theme.font(Font.PLAIN, 12));
        salesCaption.setForeground(Theme.MUTED);
        salesCaption.setBorder(new EmptyBorder(0, 12, 0, 0));
        chipRow.add(salesCaption);
        for (JComponent c : new JComponent[]{label, salesValue, chipRow}) {
            c.setAlignmentX(LEFT_ALIGNMENT);
            top.add(c);
        }
        card.add(top, BorderLayout.NORTH);
        salesChart.setPreferredSize(new Dimension(300, 230));
        card.add(salesChart, BorderLayout.CENTER);
        return card;
    }

    private JComponent openOrdersCard() {
        Card card = new Card(new BorderLayout(0, 10), 20);
        JPanel head = new JPanel();
        head.setOpaque(false);
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        openCount.setFont(Theme.mono(Font.BOLD, 26));
        openCount.setForeground(Theme.TEXT);
        JLabel l = new JLabel("Open orders");
        l.setFont(Theme.font(Font.PLAIN, 13));
        l.setForeground(Theme.MUTED);
        head.add(openCount);
        head.add(l);
        openList.setOpaque(false);
        openList.setLayout(new BoxLayout(openList, BoxLayout.Y_AXIS));
        AppButton all = new AppButton("All Orders", AppButton.Variant.GHOST);
        all.addActionListener(e -> navigator.accept("orders"));
        JPanel foot = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        foot.setOpaque(false);
        foot.add(all);
        card.add(head, BorderLayout.NORTH);
        card.add(openList, BorderLayout.CENTER);
        card.add(foot, BorderLayout.SOUTH);
        return card;
    }

    /** One row of the open-orders list: code, customer, status pill and avatar initials. */
    private JComponent orderRow(Order o) {
        JPanel r = new JPanel(new BorderLayout(10, 0));
        r.setOpaque(false);
        r.setBorder(new EmptyBorder(6, 0, 6, 0));
        r.setAlignmentX(LEFT_ALIGNMENT);
        r.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        JLabel code = new JLabel(o.getCode());
        code.setFont(Theme.mono(Font.BOLD, 13));
        code.setForeground(Theme.BRAND);
        JLabel who = new JLabel(o.getCustomer().getFullName());
        who.setFont(Theme.font(Font.PLAIN, 12));
        who.setForeground(Theme.MUTED);
        text.add(code);
        text.add(who);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        right.setOpaque(false);
        StatusBadge pill = new StatusBadge(o.getStatus().toString());
        right.add(pill);
        right.add(new Avatar(Logos.initials(o.getCustomer().getFullName())));
        r.add(text, BorderLayout.CENTER);
        r.add(right, BorderLayout.EAST);
        r.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        r.setToolTipText(o.getCode() + ": " + Format.peso(o.getTotalAmount()));
        r.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                navigator.accept("orders");
            }
        });
        r.getAccessibleContext().setAccessibleName(o.getCode() + ", " + o.getCustomer().getFullName() + ", " + o.getStatus());
        return r;
    }

    /** What is waiting on someone right now; each line opens the page where it is resolved. */
    private JComponent attentionCard() {
        Card card = new Card(new BorderLayout(0, 10), 20);
        card.add(heading("Needs attention", "Work waiting on someone, right now"), BorderLayout.NORTH);
        attention.setOpaque(false);
        attention.setLayout(new BoxLayout(attention, BoxLayout.Y_AXIS));
        card.add(attention, BorderLayout.CENTER);
        return card;
    }

    private void attentionRow(long count, String what, String next, String page) {
        JPanel r = new JPanel(new BorderLayout(12, 0));
        r.setOpaque(false);
        r.setBorder(new EmptyBorder(7, 4, 7, 4));
        r.setAlignmentX(LEFT_ALIGNMENT);
        JLabel n = new JLabel(String.valueOf(count));
        n.setFont(Theme.mono(Font.BOLD, 20));
        n.setForeground(count > 0 ? Theme.TEXT : Theme.PLACEHOLDER);
        n.setPreferredSize(new Dimension(34, 26));
        n.setHorizontalAlignment(SwingConstants.RIGHT);
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        JLabel t = new JLabel(what);
        t.setFont(Theme.font(Font.BOLD, 13));
        t.setForeground(count > 0 ? Theme.TEXT : Theme.MUTED);
        JLabel h = new JLabel(count > 0 ? next : "Nothing waiting");
        h.setFont(Theme.font(Font.PLAIN, 12));
        h.setForeground(Theme.MUTED);
        text.add(t);
        text.add(h);
        r.add(n, BorderLayout.WEST);
        r.add(text, BorderLayout.CENTER);
        r.setMaximumSize(new Dimension(Integer.MAX_VALUE, r.getPreferredSize().height));
        clickable(r, page, what + ": " + count + ". Opens the " + page + " page.");
        attention.add(r);
    }

    /** Mouse and keyboard (Tab, then Enter or Space) open a page; focus shows a violet ring. */
    private void clickable(JComponent c, String page, String name) {
        c.setFocusable(true);
        c.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        c.getAccessibleContext().setAccessibleName(name);
        c.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                navigator.accept(page);
            }
        });
        javax.swing.Action open = new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                navigator.accept(page);
            }
        };
        c.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("ENTER"), "open");
        c.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("SPACE"), "open");
        c.getActionMap().put("open", open);
        c.setBorder(BorderFactory.createCompoundBorder(new FocusRing(c), c.getBorder()));
        c.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent e) {
                c.repaint();
            }

            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                c.repaint();
            }
        });
    }

    /** Border that draws a violet ring around its component while it has keyboard focus. */
    private static final class FocusRing extends javax.swing.border.AbstractBorder {
        private final JComponent owner;

        FocusRing(JComponent owner) {
            this.owner = owner;
        }

        @Override
        public void paintBorder(java.awt.Component c, Graphics g, int x, int y, int w, int h) {
            if (owner.isFocusOwner()) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.FOCUS);
                g2.setStroke(new BasicStroke(2f));
                g2.drawRoundRect(x + 1, y + 1, w - 3, h - 7, Theme.ARC_CARD, Theme.ARC_CARD);
                g2.dispose();
            }
        }

        @Override
        public Insets getBorderInsets(java.awt.Component c) {
            return new Insets(0, 0, 0, 0);
        }
    }

    // ---------------------------------------------------------------- lower rows

    private static JPanel heading(String title, String subtitle) {
        JPanel t = new JPanel();
        t.setOpaque(false);
        t.setLayout(new BoxLayout(t, BoxLayout.Y_AXIS));
        JLabel l = new JLabel(title);
        l.setFont(Theme.font(Font.BOLD, 18));
        l.setForeground(Theme.TEXT);
        JLabel s = new JLabel(subtitle);
        s.setFont(Theme.font(Font.PLAIN, 12));
        s.setForeground(Theme.MUTED);
        t.add(l);
        t.add(Box.createVerticalStrut(2));
        t.add(s);
        return t;
    }

    private JComponent topProductsCard() {
        Card card = new Card(new BorderLayout(0, 16), 20);
        card.add(heading("Top 3 products", "By quantity sold, cancelled orders excluded"), BorderLayout.NORTH);
        topProducts.setOpaque(false);
        card.add(topProducts, BorderLayout.CENTER);
        return card;
    }

    // gold for #1, then cobalt slate and cobalt; never white on yellow
    private static final Color[] TILE_COLORS = {Theme.ACCENT, Theme.BRAND, Theme.CHART};

    private JComponent productTile(int rank, Product p, int sold) {
        Color bg = TILE_COLORS[(rank - 1) % TILE_COLORS.length];
        JPanel tile = new JPanel(new BorderLayout(0, 8));
        tile.setOpaque(false);
        JComponent art = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();
                java.awt.image.BufferedImage photo = ProductImages.cover(p.getName(), w, h);
                if (photo != null) {
                    java.awt.Shape clip = g2.getClip();
                    g2.clip(new java.awt.geom.RoundRectangle2D.Float(0, 0, w, h, 20, 20));
                    g2.drawImage(photo, 0, 0, null);
                    g2.setClip(clip);
                    g2.setColor(Theme.BORDER);
                    g2.drawRoundRect(0, 0, w - 1, h - 1, 20, 20);
                } else {
                    g2.setColor(bg);
                    g2.fillRoundRect(0, 0, w - 1, h - 1, 20, 20);
                    int s = Math.min(64, Math.min(w, h) - 40);
                    Glyphs.of("products", rank == 1 ? Theme.TEXT : Color.WHITE, s).paintIcon(this, g2, (w - s) / 2, (h - s) / 2 + 6);
                }
                // rank badge (the tiles are a ranking, so the number is information)
                g2.setColor(Color.WHITE);
                g2.fillRoundRect(10, 10, 28, 28, 10, 10);
                g2.setColor(Theme.BORDER); // keeps the badge visible on light photos
                g2.drawRoundRect(10, 10, 27, 27, 10, 10);
                g2.setColor(Theme.TEXT);
                g2.setFont(Theme.display(15));
                FontMetrics fm = g2.getFontMetrics();
                String n = String.valueOf(rank);
                g2.drawString(n, 10 + (28 - fm.stringWidth(n)) / 2, 10 + (28 - fm.getHeight()) / 2 + fm.getAscent());
                g2.dispose();
            }
        };
        art.setPreferredSize(new Dimension(120, 120));
        JLabel name = new JLabel(p.getName());
        name.setFont(Theme.font(Font.BOLD, 13));
        name.setForeground(Theme.TEXT);
        JLabel qty = new JLabel(String.format("%,d %s sold", sold, p.getUnit()));
        qty.setFont(Theme.font(Font.PLAIN, 12));
        qty.setForeground(Theme.MUTED);
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        text.add(name);
        text.add(qty);
        tile.add(art, BorderLayout.CENTER);
        tile.add(text, BorderLayout.SOUTH);
        tile.setToolTipText(p.getName() + ": " + sold + " sold");
        return tile;
    }

    private JComponent chartCard(String title, JLabel subtitle, BarChart chart, int height) {
        Card card = new Card(new BorderLayout(0, 14), 20);
        JPanel head = heading(title, "");
        head.remove(head.getComponentCount() - 1);
        subtitle.setFont(Theme.font(Font.PLAIN, 12));
        subtitle.setForeground(Theme.MUTED);
        head.add(subtitle);
        card.add(head, BorderLayout.NORTH);
        chart.setPreferredSize(new Dimension(300, height));
        card.add(chart, BorderLayout.CENTER);
        return card;
    }

    private <T> JComponent tableCard(String title, String subtitle, RecordTableModel<T> model, String page, String link) {
        Card card = new Card(new BorderLayout(0, 12), 20);
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        AppButton open = new AppButton(link, AppButton.Variant.GHOST);
        open.addActionListener(e -> navigator.accept(page));
        head.add(heading(title, subtitle), BorderLayout.CENTER);
        head.add(open, BorderLayout.EAST);
        JTable table = new FitTable(model);
        TableStyler.apply(table, model.getColumns());
        table.setRowHeight(34);
        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        sp.getViewport().setBackground(Color.WHITE);
        sp.setPreferredSize(new Dimension(300, 230));
        card.add(head, BorderLayout.NORTH);
        card.add(sp, BorderLayout.CENTER);
        return card;
    }

    private JComponent supplierCard() {
        Card card = new Card(new BorderLayout(0, 16), 20);
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(heading("Our Cebu suppliers", "Meat, produce, seafood, pantry and dairy partners. Select a logo to open the supplier list."),
                BorderLayout.CENTER);
        AppButton open = new AppButton("Manage Suppliers", AppButton.Variant.GHOST);
        open.addActionListener(e -> navigator.accept("suppliers"));
        head.add(open, BorderLayout.EAST);
        logoStrip.setOpaque(false);
        card.add(head, BorderLayout.NORTH);
        card.add(logoStrip, BorderLayout.CENTER);
        return card;
    }

    private JComponent logoTile(Supplier s) {
        JPanel tile = new JPanel(new BorderLayout(0, 6)) {
            private boolean hover;

            {
                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseEntered(MouseEvent e) {
                        hover = true;
                        repaint();
                    }

                    @Override
                    public void mouseExited(MouseEvent e) {
                        hover = false;
                        repaint();
                    }

                    @Override
                    public void mouseClicked(MouseEvent e) {
                        navigator.accept("suppliers");
                    }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                boolean focused = isFocusOwner();
                if (hover || focused) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(Theme.SURFACE_ALT);
                    g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
                    g2.setColor(focused ? Theme.FOCUS : Theme.BORDER);
                    g2.setStroke(new BasicStroke(focused ? 2f : 1.2f));
                    g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 16, 16);
                    g2.dispose();
                }
            }
        };
        // keyboard: Tab reaches each tile, Enter or Space opens the supplier list
        tile.setFocusable(true);
        tile.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent e) {
                tile.repaint();
            }

            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                tile.repaint();
            }
        });
        tile.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                tile.requestFocusInWindow();
            }
        });
        javax.swing.Action open = new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                navigator.accept("suppliers");
            }
        };
        tile.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("ENTER"), "open");
        tile.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("SPACE"), "open");
        tile.getActionMap().put("open", open);
        tile.getAccessibleContext().setAccessibleName(s.getCompanyName() + ", " + s.getCategory() + " supplier. Opens the supplier list.");
        tile.setOpaque(false);
        tile.setBorder(new EmptyBorder(10, 6, 8, 6));
        tile.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        tile.setToolTipText("<html><b>" + s.getCompanyName() + "</b><br>" + s.getCategory() + "<br>" + s.getContactNumber() + "</html>");
        JLabel logo = new JLabel(Logos.of(s, 60), SwingConstants.CENTER);
        String name = s.getCompanyName().length() > 18 ? s.getCompanyName().substring(0, 17) + "…" : s.getCompanyName();
        JLabel label = new JLabel(name, SwingConstants.CENTER);
        label.setFont(Theme.font(Font.PLAIN, 11));
        label.setForeground(Theme.MUTED);
        tile.add(logo, BorderLayout.CENTER);
        tile.add(label, BorderLayout.SOUTH);
        return tile;
    }

    // ---------------------------------------------------------------- data

    @Override
    public void refresh() {
        List<Order> orders = services.orders.findAll();
        List<Order> valid = orders.stream().filter(o -> o.getStatus() != OrderStatus.CANCELLED).collect(Collectors.toList());

        // sales, last 7 days
        Map<String, Double> perDay = new LinkedHashMap<>();
        DateTimeFormatter dayFmt = DateTimeFormatter.ofPattern("EEE d");
        double week = 0;
        for (int i = 6; i >= 0; i--) {
            LocalDate day = LocalDate.now().minusDays(i);
            double total = valid.stream().filter(o -> o.getOrderDate().toLocalDate().equals(day)).mapToDouble(Order::getTotalAmount).sum();
            week += total;
            perDay.put(i == 0 ? "Today" : day.format(dayFmt), total);
        }
        salesChart.setData(perDay);
        salesValue.setText(Format.peso(week));
        double allTime = valid.stream().mapToDouble(Order::getTotalAmount).sum();
        salesCaption.setText(Format.peso(allTime) + " across " + valid.size() + " orders to date");

        // open orders
        List<Order> openOrders = orders.stream().filter(o -> o.getStatus().isEditable())
                .sorted(Comparator.comparing(Order::getOrderDate).reversed()).collect(Collectors.toList());
        openCount.setText(String.valueOf(openOrders.size()));
        openList.removeAll();
        if (openOrders.isEmpty()) {
            JLabel none = new JLabel("No open orders. New orders appear here until they are delivered.");
            none.setFont(Theme.font(Font.PLAIN, 12));
            none.setForeground(Theme.MUTED);
            openList.add(none);
        }
        for (Order o : openOrders.stream().limit(6).collect(Collectors.toList())) {
            openList.add(orderRow(o));
        }
        openList.revalidate();
        openList.repaint();

        // stock
        List<Product> all = services.products.findAll();
        long low = all.stream().filter(Product::isLowStock).count();
        double value = all.stream().mapToDouble(p -> p.getStockQuantity() * p.getWholesalePrice()).sum();
        inventoryNote.setText("Stock on hand at wholesale price: " + Format.peso(value) + " in " + all.size() + " products");

        // small stats
        List<Delivery> deliveries = services.deliveries.findAll();
        long transit = deliveries.stream().filter(d -> d.getStatus() == DeliveryStatus.OUT_FOR_DELIVERY).count();
        long waiting = deliveries.stream().filter(d -> d.getStatus() == DeliveryStatus.PENDING).count();
        inTransit.set(String.valueOf(transit), waiting + " awaiting dispatch");
        List<Customer> cs = services.customers.findAll();
        long members = cs.stream().filter(Customer::isMember).count();
        customers.set(String.valueOf(cs.size()), members + " members, " + (cs.size() - members) + " non-members");
        long pend = cs.stream().filter(c -> c.getMembershipStatus() == MembershipStatus.PENDING).count();
        pending.set(String.valueOf(pend), pend == 0 ? "No applications waiting" : "Applications awaiting approval");
        List<Supplier> sups = services.suppliers.findAll();
        long verified = sups.stream().filter(Supplier::isVerified).count();
        LocalDate since = LocalDate.now().minusDays(30);
        double spend = services.restocks.findAll().stream().filter(r -> !r.getRestockDate().isBefore(since))
                .mapToDouble(RestockTransaction::getRestockCost).sum();
        suppliersCard.set(String.valueOf(sups.size()), verified + " verified, " + Format.peso(spend) + " restocked in 30 days");

        // needs attention
        long notStarted = orders.stream().filter(o -> o.getStatus() == OrderStatus.PENDING).count();
        long noRider = deliveries.stream().filter(d -> d.getStatus() == DeliveryStatus.PENDING && !d.hasDispatch()
                && d.getOrder().getStatus() != OrderStatus.CANCELLED).count();
        attention.removeAll();
        attentionRow(notStarted, "Pending orders not started", "Waiting for their supplier to start preparing", "orders");
        attentionRow(noRider, "Deliveries without a rider", "Assign a rider so they can go out", "deliveries");
        attentionRow(low, "Products low or out of stock", "Listed below; record the restock when stock arrives", "restocks");
        attentionRow(pend, "Membership applications", "Approve or deny them on the Customers page", "customers");
        attention.revalidate();
        attention.repaint();

        // top 3 products by quantity sold
        Map<Product, Integer> sold = new HashMap<>();
        for (Order o : valid) {
            for (OrderItem it : o.getItems()) {
                if (it.getProduct() != null) {
                    sold.merge(it.getProduct(), it.getQuantity(), Integer::sum);
                }
            }
        }
        List<Map.Entry<Product, Integer>> top = new ArrayList<>(sold.entrySet());
        top.sort(Map.Entry.<Product, Integer>comparingByValue().reversed());
        topProducts.removeAll();
        for (int i = 0; i < Math.min(3, top.size()); i++) {
            topProducts.add(productTile(i + 1, top.get(i).getKey(), top.get(i).getValue()));
        }
        if (top.isEmpty()) {
            JLabel none = new JLabel("No sales yet. Top sellers appear here after the first order.");
            none.setFont(Theme.font(Font.PLAIN, 12));
            none.setForeground(Theme.MUTED);
            topProducts.add(none);
        }
        topProducts.revalidate();
        topProducts.repaint();

        // category chart and low stock
        Map<String, Double> byCategory = new TreeMap<>();
        for (Product p : all) {
            byCategory.merge(p.getCategory(), p.getStockQuantity() * p.getWholesalePrice(), Double::sum);
        }
        Map<String, Double> topCategories = byCategory.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed()).limit(7)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new));
        categoryChart.setData(topCategories);
        lowStock.setRows(all.stream().filter(Product::isLowStock)
                .sorted(Comparator.comparingInt(Product::getStockQuantity)).collect(Collectors.toList()));

        logoStrip.removeAll();
        for (Supplier s : sups) {
            logoStrip.add(logoTile(s));
        }
        logoStrip.revalidate();

        Administrator admin = services.administrators.currentAdministrator();
        int hour = LocalTime.now().getHour();
        String part = hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening";
        String first = admin == null ? "" : ", " + admin.getFullName().split(" ")[0];
        greeting.setText(part + first);
        summary.setText(count(openOrders.size(), "open order") + ", " + count((int) low, "product") + " low on stock and "
                + count((int) pend, "membership review") + " waiting.");
        revalidate();
        repaint();
    }

    private static String count(int n, String noun) {
        return n + " " + noun + (n == 1 ? "" : "s");
    }

    // ---------------------------------------------------------------- small parts

    /** Grey rounded chip, like "past 7 days" in the sales card. */
    private static final class SoftChip extends JComponent {
        private final String text;

        SoftChip(String text) {
            this.text = text;
            setFont(Theme.font(Font.PLAIN, 12));
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(getFontMetrics(getFont()).stringWidth(text) + 18, 24);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setColor(Theme.SURFACE_ALT);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
            g2.setColor(Theme.MUTED);
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(text, 9, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }

    /** Round avatar with initials. */
    private static final class Avatar extends JComponent {
        private final String initials;

        Avatar(String initials) {
            this.initials = initials;
            setPreferredSize(new Dimension(28, 28));
            setFont(Theme.font(Font.BOLD, 11));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setColor(Theme.BRAND);
            g2.fillOval(0, 0, 27, 27);
            g2.setColor(Color.WHITE);
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(initials, (27 - fm.stringWidth(initials)) / 2, (27 - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }

    /** Scroll content that always fits the viewport width (no horizontal scrolling). */
    private static final class Page extends JPanel implements Scrollable {
        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) {
            return 24;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) {
            return r.height - 48;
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

    /** Compact KPI card: lavender icon badge, label, large value and a caption. */
    static final class StatCard extends Card {
        private final JLabel value = new JLabel("-");
        private final JLabel caption = new JLabel(" ");
        private final String title;

        StatCard(String title, String glyph) {
            super(new BorderLayout(14, 0), Theme.SPACE_MD);
            this.title = title;
            setBorder(new EmptyBorder(16, 18, 20, 16));
            JComponent badge = new JComponent() {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(Theme.BRAND_TINT);
                    g2.fillOval(0, 0, 44, 44);
                    Glyphs.of(glyph, Theme.BRAND, 22).paintIcon(this, g2, 11, 11);
                    g2.dispose();
                }
            };
            badge.setPreferredSize(new Dimension(44, 44));
            JPanel badgeWrap = new JPanel(new BorderLayout());
            badgeWrap.setOpaque(false);
            badgeWrap.add(badge, BorderLayout.NORTH);
            JPanel text = new JPanel(new BorderLayout(0, 2));
            text.setOpaque(false);
            JLabel t = new JLabel(title);
            t.setFont(Theme.font(Font.PLAIN, 13));
            t.setForeground(Theme.MUTED);
            value.setFont(Theme.mono(Font.BOLD, 22));
            value.setForeground(Theme.TEXT);
            caption.setFont(Theme.font(Font.PLAIN, 12));
            caption.setForeground(Theme.MUTED);
            text.add(t, BorderLayout.NORTH);
            text.add(value, BorderLayout.CENTER);
            text.add(caption, BorderLayout.SOUTH);
            add(badgeWrap, BorderLayout.WEST);
            add(text, BorderLayout.CENTER);
        }

        void set(String v, String c) {
            value.setText(v);
            caption.setText(c);
            // the badge is decorative; screen readers get the card as one readable sentence
            getAccessibleContext().setAccessibleName(title + ": " + v + (c == null || c.isBlank() ? "" : ", " + c));
        }
    }
}
