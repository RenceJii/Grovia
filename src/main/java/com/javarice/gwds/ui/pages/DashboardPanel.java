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
import com.javarice.gwds.model.ReportStatus;
import com.javarice.gwds.model.Rider;
import com.javarice.gwds.model.RiderStatus;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.ValidationException;
import com.javarice.gwds.ui.common.Refreshable;
import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.components.BarChart;
import com.javarice.gwds.ui.components.Card;
import com.javarice.gwds.ui.components.Dialogs;
import com.javarice.gwds.ui.components.Glyphs;
import com.javarice.gwds.ui.components.Logos;
import com.javarice.gwds.ui.components.ProductImages;
import com.javarice.gwds.ui.components.Responsive;
import com.javarice.gwds.ui.components.StatusBadge;
import com.javarice.gwds.ui.components.Toast;
import com.javarice.gwds.ui.table.Column;
import com.javarice.gwds.ui.table.FitTable;
import com.javarice.gwds.ui.table.RecordTableModel;
import com.javarice.gwds.ui.table.TableStyler;
import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.util.ExportUtil;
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
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

/**
 * Administrator Platform Oversight Dashboard:
 * - Total platform money & per-supplier sales breakdowns
 * - Total registered suppliers & active vs. inactive company usage metrics
 * - Dynamic "Needs Attention" feed (inactive riders + clients with >= 3 consecutive cancellations)
 */
public class DashboardPanel extends JPanel implements Refreshable, Theme.Themed {

    public record SupplierSalesRow(Supplier supplier, String companyStatus, int productsCount,
                                   int orderCount, int unitsSold, double totalSales) {
    }

    /** Deep-link navigator: switches to a page, optionally applying a filter preset and selecting a record ID. */
    @FunctionalInterface
    public interface DeepNavigator {
        void open(String pageKey, String filterPreset, Integer recordId);
    }

    private final Services services;
    private final DeepNavigator navigator;
    private final StatCard suppliersCard = new StatCard("Registered Suppliers", "suppliers");
    private final StatCard companyUsageCard = new StatCard("Company Usage", "products");
    private final StatCard inTransit = new StatCard("Out for Delivery", "deliveries");
    private final StatCard customers = new StatCard("Customers & Reviews", "customers");
    private final BarChart salesChart = new BarChart(false, Format::peso);
    private final BarChart supplierRevenueChart = new BarChart(true, Format::peso);
    private final RecordTableModel<SupplierSalesRow> supplierSalesModel;
    private final JLabel greeting = new JLabel();
    private final JLabel summary = new JLabel();
    private final JLabel salesValue = new JLabel("-");
    private final JLabel salesCaption = new JLabel(" ");
    private final JLabel openCount = new JLabel("-");
    private final JPanel openList = new JPanel();
    private final JPanel attention = new JPanel();
    private final JLabel supplierUsageNote = new JLabel(" ");
    private final JPanel topProducts = new JPanel(new GridLayout(1, 3, 14, 0));
    private final JPanel logoStrip = new JPanel(new GridLayout(0, 9, 12, 12));
    private final List<JScrollPane> tableScrolls = new ArrayList<>();

    public DashboardPanel(Services services, Consumer<String> navigator) {
        this(services, (page, filter, id) -> navigator.accept(page));
    }

    public DashboardPanel(Services services, DeepNavigator navigator) {
        this.services = services;
        this.navigator = navigator;
        setLayout(new BorderLayout());
        setOpaque(false);

        supplierSalesModel = new RecordTableModel<>(List.of(
                Column.<SupplierSalesRow>text("Supplier Company", 220, r -> r.supplier().getCompanyName()),
                Column.<SupplierSalesRow>text("Category", 150, r -> r.supplier().getCategory()),
                Column.<SupplierSalesRow>of("Company Status", Column.Kind.STATUS, 120, SupplierSalesRow::companyStatus),
                Column.<SupplierSalesRow>of("Products", Column.Kind.INTEGER, 80, SupplierSalesRow::productsCount),
                Column.<SupplierSalesRow>of("Orders", Column.Kind.INTEGER, 75, SupplierSalesRow::orderCount),
                Column.<SupplierSalesRow>of("Units Sold", Column.Kind.INTEGER, 85, SupplierSalesRow::unitsSold),
                Column.<SupplierSalesRow>of("Total Sales", Column.Kind.CURRENCY, 130, SupplierSalesRow::totalSales)));

        Page page = new Page();
        page.setLayout(new BoxLayout(page, BoxLayout.Y_AXIS));
        page.setOpaque(false);
        page.setBorder(new EmptyBorder(10, Theme.SPACE_XL, Theme.SPACE_XL, Theme.SPACE_XL));

        JPanel stats = new JPanel(new GridLayout(1, 4, Theme.SPACE_MD, Theme.SPACE_MD));
        stats.setOpaque(false);
        Responsive.onWidth(stats, w -> {
            stats.setLayout(new GridLayout(0, w < 1000 ? 2 : 4, Theme.SPACE_MD, Theme.SPACE_MD));
            stats.revalidate();
        });
        suppliersCard.onClick(() -> navigator.open("suppliers", null, null));
        companyUsageCard.onClick(() -> navigator.open("suppliers", null, null));
        inTransit.onClick(() -> navigator.open("deliveries", DeliveryStatus.OUT_FOR_DELIVERY.toString(), null));
        customers.onClick(() -> navigator.open("customers", null, null));
        for (StatCard c : new StatCard[]{suppliersCard, companyUsageCard, inTransit, customers}) {
            stats.add(c);
        }

        page.add(row(header()));
        page.add(Box.createVerticalStrut(16));
        page.add(row(stats));
        page.add(Box.createVerticalStrut(Theme.SPACE_MD));
        page.add(row(mainRow()));
        page.add(Box.createVerticalStrut(Theme.SPACE_MD));
        page.add(row(tableCard("Supplier sales breakdown",
                "Individual supplier revenue, order volume, and company status",
                supplierSalesModel, "suppliers", "Manage Suppliers")));
        page.add(Box.createVerticalStrut(Theme.SPACE_MD));
        page.add(Box.createVerticalStrut(Theme.SPACE_MD));

        JPanel middle = new JPanel(new GridLayout(1, 2, Theme.SPACE_MD, 0));
        middle.setOpaque(false);
        middle.add(topProductsCard());
        middle.add(chartCard("Top suppliers by revenue", supplierUsageNote, supplierRevenueChart, 250));
        page.add(row(middle));
        page.add(Box.createVerticalStrut(Theme.SPACE_MD));
        page.add(row(supplierCard()));

        JScrollPane scroll = new JScrollPane(page);
        Theme.stripScrollPaneChrome(scroll);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        add(scroll, BorderLayout.CENTER);
        refresh();
    }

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
        greeting.setFont(Theme.display(26));
        greeting.setForeground(Theme.text());
        summary.setFont(Theme.font(Font.PLAIN, 13));
        summary.setForeground(Theme.muted());
        text.add(greeting);
        text.add(Box.createVerticalStrut(3));
        text.add(summary);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actions.setOpaque(false);
        AppButton reviews = new AppButton("Review Memberships", AppButton.Variant.SECONDARY);
        reviews.addActionListener(e -> navigator.open("customers", "Pending Verification", null));
        AppButton ridersBtn = new AppButton("Riders Oversight", AppButton.Variant.ACCENT);
        ridersBtn.setIcon(Glyphs.of("rider", com.javarice.gwds.ui.theme.ThemePalette.INK, 16));
        ridersBtn.addActionListener(e -> navigator.open("riders", null, null));
        actions.add(reviews);
        actions.add(ridersBtn);

        JPanel actionWrap = new JPanel(new BorderLayout());
        actionWrap.setOpaque(false);
        actionWrap.add(actions, BorderLayout.SOUTH);
        head.add(text, BorderLayout.CENTER);
        head.add(actionWrap, BorderLayout.EAST);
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
            grid.add(sales, gbc(0, 0, 1, 2.0, new Insets(0, 0, 0, Theme.SPACE_MD)));
            grid.add(open, gbc(1, 0, 1, 1.2, new Insets(0, 0, 0, Theme.SPACE_MD)));
            grid.add(side, gbc(2, 0, 1, 1.35, new Insets(0, 0, 0, 0)));
        };
        wide[1] = () -> {
            grid.removeAll();
            grid.add(sales, gbc(0, 0, 2, 1, new Insets(0, 0, Theme.SPACE_MD, 0)));
            grid.add(open, gbc(0, 1, 1, 1.1, new Insets(0, 0, 0, Theme.SPACE_MD)));
            grid.add(side, gbc(1, 1, 1, 1.25, new Insets(0, 0, 0, 0)));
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
        card.setAccentBar(Theme.ACCENT);
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        JLabel label = new JLabel("Gross platform revenue");
        label.setFont(Theme.font(Font.PLAIN, 13));
        label.setForeground(Theme.muted());
        salesValue.setName("admin.platformTotal");
        salesValue.setFont(Theme.mono(Font.BOLD, 34));
        salesValue.setForeground(Theme.text());
        JPanel chipRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        chipRow.setOpaque(false);
        chipRow.add(new SoftChip("Last 7 days"));
        salesCaption.setFont(Theme.font(Font.PLAIN, 12));
        salesCaption.setForeground(Theme.muted());
        salesCaption.setBorder(new EmptyBorder(0, 10, 0, 0));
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
        card.setAccentBar(Theme::brand);
        JPanel headRow = new JPanel(new BorderLayout(8, 0));
        headRow.setOpaque(false);
        JPanel head = new JPanel();
        head.setOpaque(false);
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        openCount.setFont(Theme.mono(Font.BOLD, 28));
        openCount.setForeground(Theme.text());
        JLabel l = new JLabel("Open platform orders");
        l.setFont(Theme.font(Font.PLAIN, 13));
        l.setForeground(Theme.muted());
        head.add(openCount);
        head.add(l);
        AppButton all = new AppButton("All Orders →", AppButton.Variant.GHOST).compact();
        all.addActionListener(e -> navigator.open("orders", null, null));
        JPanel allWrap = new JPanel(new BorderLayout());
        allWrap.setOpaque(false);
        allWrap.add(all, BorderLayout.NORTH);
        headRow.add(head, BorderLayout.CENTER);
        headRow.add(allWrap, BorderLayout.EAST);
        openList.setOpaque(false);
        openList.setLayout(new BoxLayout(openList, BoxLayout.Y_AXIS));
        card.add(headRow, BorderLayout.NORTH);
        card.add(openList, BorderLayout.CENTER);
        return card;
    }

    private JComponent orderRow(Order o) {
        JPanel r = hoverRow(new EmptyBorder(7, 8, 7, 8));
        r.setAlignmentX(LEFT_ALIGNMENT);
        r.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        JLabel code = new JLabel(o.getCode());
        code.setFont(Theme.mono(Font.BOLD, 13));
        code.setForeground(Theme.brand());
        JLabel who = new JLabel(o.getCustomer().getFullName());
        who.setFont(Theme.font(Font.PLAIN, 12));
        who.setForeground(Theme.muted());
        text.add(code);
        text.add(who);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        right.setOpaque(false);
        JLabel amt = new JLabel(Format.peso(o.getTotalAmount()));
        amt.setFont(Theme.mono(Font.BOLD, 12));
        amt.setForeground(Theme.text());
        right.add(amt);
        right.add(new StatusBadge(o.getStatus().toString()));
        r.add(text, BorderLayout.CENTER);
        r.add(right, BorderLayout.EAST);
        r.setToolTipText(o.getCode() + ": " + Format.peso(o.getTotalAmount()) + " • Click to inspect");
        clickable(r, () -> navigator.open("orders", null, o.getId()),
                o.getCode() + " for " + o.getCustomer().getFullName() + ", " + o.getStatus());
        return r;
    }

    /** Dynamic Needs Attention alert feed: inactive riders, abusive clients, and pending reviews. */
    private JComponent attentionCard() {
        Card card = new Card(new BorderLayout(0, 10), 20);
        card.setAccentBar(Theme::warningText);
        card.add(heading("Needs attention", "Bottlenecks requiring immediate action"), BorderLayout.NORTH);
        attention.setName("admin.needsAttention");
        attention.setOpaque(false);
        attention.setLayout(new BoxLayout(attention, BoxLayout.Y_AXIS));
        JScrollPane sp = new JScrollPane(attention);
        Theme.stripScrollPaneChrome(sp);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        card.add(sp, BorderLayout.CENTER);
        return card;
    }

    private void addInactiveRiderAlert(Rider r) {
        long days = Math.max(0, ChronoUnit.DAYS.between(r.getStatusUpdatedAt(), LocalDateTime.now()));
        String duration = days == 0 ? "today" : days == 1 ? "1 day" : days + " days";
        String alertText = r.getFullName() + " • Inactive " + duration;

        JPanel row = hoverRow(new EmptyBorder(7, 8, 7, 8));
        row.setAlignmentX(LEFT_ALIGNMENT);
        StatusBadge badge = new StatusBadge(r.getStatus().toString());
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        JLabel t = new JLabel(alertText);
        t.setFont(Theme.font(Font.BOLD, 12));
        t.setForeground(Theme.dangerText());
        JLabel h = new JLabel("Rider availability • Inspect riders");
        h.setFont(Theme.font(Font.PLAIN, 11));
        h.setForeground(Theme.muted());
        text.add(t);
        text.add(h);
        row.add(text, BorderLayout.CENTER);
        row.add(badge, BorderLayout.EAST);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height + 4));
        clickable(row, () -> navigator.open("riders", null, r.getId()), alertText);
        attention.add(row);
    }

    private void addFlaggedClientAlert(Customer c) {
        JPanel row = hoverRow(new EmptyBorder(7, 8, 7, 8));
        row.setAlignmentX(LEFT_ALIGNMENT);

        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        JLabel t = new JLabel(c.getFullName() + " · " + c.getConsecutiveCancellations() + " cancellations");
        t.setFont(Theme.font(Font.BOLD, 12));
        t.setForeground(Theme.dangerText());
        String sub = c.getWarningSentAt() != null
                ? "Warned " + Format.dateTime(c.getWarningSentAt())
                : "Cancellation threshold reached";
        JLabel h = new JLabel(sub);
        h.setFont(Theme.font(Font.PLAIN, 11));
        h.setForeground(Theme.muted());
        text.add(t);
        text.add(h);

        AppButton warn = new AppButton(c.getWarningSentAt() != null ? "Resend Warning" : "Send Warning",
                AppButton.Variant.DANGER).compact();
        warn.setName("admin.warnClient." + c.getId());
        warn.addActionListener(e -> sendWarningToClient(c, warn));

        JPanel warnWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 2));
        warnWrap.setOpaque(false);
        warnWrap.add(warn);
        row.add(text, BorderLayout.CENTER);
        row.add(warnWrap, BorderLayout.EAST);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, Math.max(44, row.getPreferredSize().height + 4)));
        attention.add(row);
    }

    private void sendWarningToClient(Customer c, AppButton trigger) {
        String defaultMsg = "Warning: Your account has " + c.getConsecutiveCancellations()
                + " consecutive cancelled orders. Further cancellations may result in account suspension.";
        com.javarice.gwds.ui.components.FormPanel form = new com.javarice.gwds.ui.components.FormPanel(1);
        javax.swing.JTextArea msgArea = com.javarice.gwds.ui.components.Fields.area(4);
        msgArea.setText(defaultMsg);
        form.addField("Warning Message", msgArea, true);
        com.javarice.gwds.ui.components.FormDialog dialog = new com.javarice.gwds.ui.components.FormDialog(
                SwingUtilities.getWindowAncestor(this), "Send Admin Warning Notice",
                "Send a formal cancellation warning notice to " + c.getFullName() + ".",
                form, "Send Warning");
        dialog.setAsync(services.savesToDatabase());
        dialog.setSaveAction(() -> {
            String text = msgArea.getText().trim();
            if (text.isEmpty()) {
                throw new com.javarice.gwds.service.ValidationException("Warning message is required.");
            }
            services.customers.sendWarningNotice(c.getId(), services.administrators.currentAdministrator(), text);
        });
        if (dialog.open()) {
            refresh();
            Toast.success(this, "Warning notice sent to " + c.getFullName() + ".");
        }
    }

    private void attentionRow(long count, String what, String next, String page, String filterPreset) {
        JPanel r = hoverRow(new EmptyBorder(6, 8, 6, 8));
        r.setAlignmentX(LEFT_ALIGNMENT);
        JComponent pill = new CountPill(count);
        JLabel t = new JLabel(what);
        t.setFont(Theme.font(Font.BOLD, 12));
        t.setForeground(Theme.text());
        JLabel action = new JLabel("Review →");
        action.setFont(Theme.font(Font.BOLD, 11));
        action.setForeground(Theme.brand());
        r.add(pill, BorderLayout.WEST);
        r.add(t, BorderLayout.CENTER);
        r.add(action, BorderLayout.EAST);
        r.setToolTipText(next);
        r.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        clickable(r, () -> navigator.open(page, filterPreset, null),
                what + ": " + count + ". " + next);
        attention.add(r);
    }

    private static JPanel hoverRow(EmptyBorder padding) {
        JPanel p = new JPanel(new BorderLayout(10, 0)) {
            private boolean hover;

            {
                setOpaque(false);
                setBorder(padding);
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
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                if (hover || isFocusOwner()) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(Theme.surfaceAlt());
                    g2.fillRoundRect(0, 1, getWidth() - 1, getHeight() - 3, 12, 12);
                    g2.setColor(Theme.border());
                    g2.drawRoundRect(0, 1, getWidth() - 1, getHeight() - 3, 12, 12);
                    g2.dispose();
                }
                super.paintComponent(g);
            }
        };
        return p;
    }

    private void clickable(JComponent c, Runnable onOpen, String name) {
        c.setFocusable(true);
        c.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        c.getAccessibleContext().setAccessibleName(name);
        c.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                onOpen.run();
            }
        });
        javax.swing.Action open = new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                onOpen.run();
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
                g2.setColor(Theme.focus());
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
        l.setForeground(Theme.text());
        t.add(l);
        if (subtitle != null && !subtitle.isBlank()) {
            JLabel s = new JLabel(subtitle);
            s.setFont(Theme.font(Font.PLAIN, 12));
            s.setForeground(Theme.muted());
            t.add(Box.createVerticalStrut(2));
            t.add(s);
        }
        return t;
    }

    private JComponent topProductsCard() {
        Card card = new Card(new BorderLayout(0, 16), 20);
        card.add(heading("Top 3 products", "By quantity sold across platform, cancelled orders excluded"), BorderLayout.NORTH);
        topProducts.setOpaque(false);
        card.add(topProducts, BorderLayout.CENTER);
        return card;
    }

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
                    g2.setColor(Theme.border());
                    g2.drawRoundRect(0, 0, w - 1, h - 1, 20, 20);
                } else {
                    g2.setColor(bg);
                    g2.fillRoundRect(0, 0, w - 1, h - 1, 20, 20);
                    int s = Math.min(64, Math.min(w, h) - 40);
                    Glyphs.of("products", rank == 1 ? com.javarice.gwds.ui.theme.ThemePalette.INK : Color.WHITE, s)
                            .paintIcon(this, g2, (w - s) / 2, (h - s) / 2 + 6);
                }
                Color pillBg = rank == 1 ? Theme.ACCENT : rank == 2 ? Theme.surface() : Theme.brandTint();
                Color pillFg = rank == 1 ? com.javarice.gwds.ui.theme.ThemePalette.INK
                        : rank == 2 ? Theme.text() : Theme.brand();
                Color pillBd = rank == 1 ? Theme.ACCENT_HOVER
                        : rank == 2 ? Theme.border() : Theme.brand();
                g2.setColor(pillBg);
                g2.fillRoundRect(10, 10, 34, 24, 9, 9);
                g2.setColor(pillBd);
                g2.drawRoundRect(10, 10, 33, 23, 9, 9);
                g2.setColor(pillFg);
                g2.setFont(Theme.mono(Font.BOLD, 12));
                FontMetrics fm = g2.getFontMetrics();
                String n = "#" + rank;
                g2.drawString(n, 10 + (34 - fm.stringWidth(n)) / 2, 10 + (24 - fm.getHeight()) / 2 + fm.getAscent());
                g2.dispose();
            }
        };
        art.setPreferredSize(new Dimension(120, 120));
        JLabel name = new JLabel(p.getName());
        name.setFont(Theme.font(Font.BOLD, 13));
        name.setForeground(Theme.text());
        JLabel qty = new JLabel(String.format("%,d %s sold", sold, p.getUnit()));
        qty.setFont(Theme.font(Font.PLAIN, 12));
        qty.setForeground(Theme.muted());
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
        subtitle.setForeground(Theme.muted());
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
        JTable table = new FitTable(model);
        TableStyler.apply(table, model.getColumns());
        table.setRowHeight(34);
        if (model == supplierSalesModel) {
            javax.swing.table.TableCellRenderer statusDelegate = table.getColumnModel().getColumn(2).getCellRenderer();
            javax.swing.table.TableCellRenderer plainDelegate = table.getColumnModel().getColumn(1).getCellRenderer();
            table.getColumnModel().getColumn(2).setCellRenderer((tbl, value, isSelected, hasFocus, rowIdx, colIdx) -> {
                if ("Active".equals(String.valueOf(value))) {
                    java.awt.Component comp = plainDelegate.getTableCellRendererComponent(tbl, "Active", isSelected, hasFocus, rowIdx, colIdx);
                    if (!isSelected) {
                        comp.setForeground(Theme.muted());
                    }
                    return comp;
                }
                return statusDelegate.getTableCellRendererComponent(tbl, value, isSelected, hasFocus, rowIdx, colIdx);
            });
        }
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        AppButton csv = new AppButton("Export CSV", AppButton.Variant.SECONDARY).compact();
        csv.addActionListener(e -> ExportUtil.exportTableToCsv(this, table, "grovia-supplier-sales"));
        AppButton open = new AppButton(link, AppButton.Variant.GHOST).compact();
        open.addActionListener(e -> navigator.open(page, null, null));
        actions.add(csv);
        actions.add(open);
        head.add(heading(title, subtitle), BorderLayout.CENTER);
        head.add(actions, BorderLayout.EAST);
        JScrollPane sp = new JScrollPane(table);
        TableStyler.styleScrollPane(sp);
        sp.setPreferredSize(new Dimension(300, 230));
        tableScrolls.add(sp);
        card.add(head, BorderLayout.NORTH);
        card.add(sp, BorderLayout.CENTER);
        return card;
    }

    private JComponent supplierCard() {
        Card card = new Card(new BorderLayout(0, 16), 20);
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(heading("Registered Cebu suppliers", "Select any supplier tile to manage verification and profile details."),
                BorderLayout.CENTER);
        AppButton open = new AppButton("Manage Suppliers", AppButton.Variant.GHOST).compact();
        open.addActionListener(e -> navigator.open("suppliers", null, null));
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
                        navigator.open("suppliers", null, s.getId());
                    }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                boolean focused = isFocusOwner();
                if (hover || focused) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(Theme.surfaceAlt());
                    g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
                    g2.setColor(focused ? Theme.focus() : Theme.border());
                    g2.setStroke(new BasicStroke(focused ? 2f : 1.2f));
                    g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 16, 16);
                    g2.dispose();
                }
            }
        };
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
                navigator.open("suppliers", null, s.getId());
            }
        };
        tile.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("ENTER"), "open");
        tile.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("SPACE"), "open");
        tile.getActionMap().put("open", open);
        tile.getAccessibleContext().setAccessibleName(s.getCompanyName() + ", " + s.getCategory() + " supplier.");
        tile.setOpaque(false);
        tile.setBorder(new EmptyBorder(10, 6, 8, 6));
        tile.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        tile.setToolTipText("<html><b>" + s.getCompanyName() + "</b><br>" + s.getCategory() + "<br>" + s.getContactNumber() + "</html>");
        JLabel logo = new JLabel(Logos.of(s, 60), SwingConstants.CENTER);
        String name = s.getCompanyName().length() > 18 ? s.getCompanyName().substring(0, 17) + "…" : s.getCompanyName();
        JLabel label = new JLabel(name, SwingConstants.CENTER);
        label.setFont(Theme.font(Font.PLAIN, 11));
        label.setForeground(Theme.muted());
        tile.add(logo, BorderLayout.CENTER);
        tile.add(label, BorderLayout.SOUTH);
        return tile;
    }

    @Override
    public void refreshTheme() {
        for (JScrollPane sp : tableScrolls) {
            TableStyler.styleScrollPane(sp);
        }
        refresh();
    }

    // ---------------------------------------------------------------- data

    @Override
    public void refresh() {
        List<Order> orders = services.orders.findAll();
        List<Order> valid = orders.stream()
                .filter(o -> o.getStatus() != OrderStatus.CANCELLED
                        && (o.getDelivery() == null || o.getDelivery().getStatus() != DeliveryStatus.FAILED))
                .collect(Collectors.toList());

        // Platform revenue: total platform money + 7-day trend
        Map<String, Double> perDay = new LinkedHashMap<>();
        DateTimeFormatter dayFmt = DateTimeFormatter.ofPattern("EEE d");
        double week = 0;
        long weekOrders = 0;
        for (int i = 6; i >= 0; i--) {
            LocalDate day = LocalDate.now().minusDays(i);
            List<Order> dayOrders = valid.stream().filter(o -> o.getOrderDate().toLocalDate().equals(day)).collect(Collectors.toList());
            double total = dayOrders.stream().mapToDouble(Order::getTotalAmount).sum();
            week += total;
            weekOrders += dayOrders.size();
            perDay.put(i == 0 ? "Today" : day.format(dayFmt), total);
        }
        double allTime = valid.stream().mapToDouble(Order::getTotalAmount).sum();
        double allTimeFees = valid.stream().mapToDouble(Order::getDeliveryFee).sum();
        salesChart.setData(perDay);
        salesValue.setText(Format.peso(allTime));
        salesCaption.setText(Format.peso(week) + " across " + weekOrders + (weekOrders == 1 ? " order" : " orders")
                + " · " + Format.peso(allTimeFees) + " delivery fees");

        // Open orders (all unfinished: Pending, Preparing, Direct Purchase, Out for Delivery)
        List<Order> openOrders = orders.stream().filter(o -> !o.getStatus().isFinished())
                .sorted(Comparator.comparing(Order::getOrderDate).reversed()).collect(Collectors.toList());
        openCount.setText(String.valueOf(openOrders.size()));
        openList.removeAll();
        if (openOrders.isEmpty()) {
            JLabel none = new JLabel("No open orders. New orders appear here until fulfilled.");
            none.setFont(Theme.font(Font.PLAIN, 12));
            none.setForeground(Theme.muted());
            openList.add(none);
        }
        for (Order o : openOrders.stream().limit(6).collect(Collectors.toList())) {
            openList.add(orderRow(o));
        }
        openList.revalidate();
        openList.repaint();

        // Per-supplier sales & company usage metrics
        List<Supplier> sups = services.suppliers.findAll();
        List<Product> allProducts = services.products.findAll();
        Map<Supplier, Double> salesBySupplier = new HashMap<>();
        Map<Supplier, Integer> unitsBySupplier = new HashMap<>();
        Map<Supplier, Set<Integer>> ordersBySupplier = new HashMap<>();
        for (Order o : valid) {
            for (OrderItem it : o.getItems()) {
                if (it.getProduct() != null && it.getProduct().getSupplier() != null) {
                    Supplier sp = it.getProduct().getSupplier();
                    salesBySupplier.merge(sp, it.getLineTotal(), Double::sum);
                    unitsBySupplier.merge(sp, it.getQuantity(), Integer::sum);
                    ordersBySupplier.computeIfAbsent(sp, k -> new HashSet<>()).add(o.getId());
                }
            }
        }

        List<SupplierSalesRow> supplierRows = new ArrayList<>();
        int activeCompanies = 0;
        for (Supplier sp : sups) {
            int prodCount = (int) allProducts.stream().filter(p -> p.getSupplier() == sp && p.isRegistered()).count();
            int ordCount = ordersBySupplier.getOrDefault(sp, Set.of()).size();
            int units = unitsBySupplier.getOrDefault(sp, 0);
            double rev = Math.round(salesBySupplier.getOrDefault(sp, 0.0) * 100.0) / 100.0;
            boolean activeCompany = sp.isVerified() && (prodCount > 0 || ordCount > 0);
            if (activeCompany) {
                activeCompanies++;
            }
            supplierRows.add(new SupplierSalesRow(sp, activeCompany ? "Active" : "Inactive", prodCount, ordCount, units, rev));
        }
        supplierRows.sort(Comparator.comparingDouble(SupplierSalesRow::totalSales).reversed());
        supplierSalesModel.setRows(supplierRows);

        int inactiveCompanies = sups.size() - activeCompanies;
        long verifiedCount = sups.stream().filter(Supplier::isVerified).count();
        suppliersCard.set(String.valueOf(sups.size()), verifiedCount + " verified, " + (sups.size() - verifiedCount) + " unverified");
        int usagePct = sups.isEmpty() ? 0 : (int) Math.round(activeCompanies * 100.0 / sups.size());
        companyUsageCard.set(activeCompanies + " / " + sups.size(), inactiveCompanies + " inactive (" + usagePct + "% active)");
        supplierUsageNote.setText(activeCompanies + " active vs. " + inactiveCompanies + " inactive supplier companies");

        Map<String, Double> topSupplierChart = supplierRows.stream()
                .limit(7)
                .collect(Collectors.toMap(
                        r -> r.supplier().getCompanyName(),
                        SupplierSalesRow::totalSales,
                        (a, b) -> a,
                        LinkedHashMap::new));
        supplierRevenueChart.setData(topSupplierChart);

        // Deliveries & customers stats
        List<Delivery> deliveries = services.deliveries.findAll();
        long transit = deliveries.stream().filter(d -> d.getStatus() == DeliveryStatus.OUT_FOR_DELIVERY).count();
        long waiting = deliveries.stream().filter(d -> d.getStatus() == DeliveryStatus.PENDING).count();
        inTransit.set(String.valueOf(transit), waiting + " awaiting dispatch");

        List<Customer> cs = services.customers.findAll();
        long members = cs.stream().filter(Customer::isMember).count();
        long pend = cs.stream().filter(c -> c.getMembershipStatus() == MembershipStatus.PENDING).count();
        customers.set(String.valueOf(cs.size()), members + " members, " + pend + " pending review");

        // Dynamic "Needs Attention" Alert Feed
        attention.removeAll();
        List<Rider> inactiveRiders = services.riders.findAll().stream()
                .filter(r -> r.getStatus() != RiderStatus.ACTIVE)
                .collect(Collectors.toList());
        for (Rider r : inactiveRiders) {
            addInactiveRiderAlert(r);
        }
        List<Customer> flaggedClients = services.customers.flaggedForCancellations();
        for (Customer c : flaggedClients) {
            addFlaggedClientAlert(c);
        }
        long notStarted = orders.stream().filter(o -> o.getStatus() == OrderStatus.PENDING).count();
        long failedDeliveries = deliveries.stream().filter(d -> d.getStatus() == DeliveryStatus.FAILED
                && d.getOrder().getStatus() != OrderStatus.CANCELLED).count();
        long unverifiedSuppliers = sups.stream().filter(sp -> !sp.isVerified()).count();
        long noRider = deliveries.stream().filter(d -> d.getStatus() == DeliveryStatus.PENDING && !d.hasDispatch()
                && d.getOrder().getStatus() != OrderStatus.CANCELLED).count();
        int unreadSupMsgs = services.chat.totalUnreadCount(services.administrators.currentAdministrator());
        long openReports = services.reports.openCount();
        if (unreadSupMsgs > 0) {
            attentionRow(unreadSupMsgs, "Unread supplier messages", "Open Messages to reply to supplier", "chat", null);
        }
        if (failedDeliveries > 0) {
            attentionRow(failedDeliveries, "Failed / returned deliveries", "Coordinate re-dispatch or cancellation with supplier",
                    "deliveries", DeliveryStatus.FAILED.toString());
        }
        if (unverifiedSuppliers > 0) {
            attentionRow(unverifiedSuppliers, "Unverified suppliers awaiting approval", "Inspect permit & verify on the Suppliers page",
                    "suppliers", "Unverified");
        }
        if (openReports > 0) {
            attentionRow(openReports, "User reports awaiting resolution", "Send feedback on the Reports page",
                    "reports", ReportStatus.OPEN.toString());
        }
        if (notStarted > 0) {
            attentionRow(notStarted, "Pending orders not started", "Waiting for supplier preparation",
                    "orders", OrderStatus.PENDING.toString());
        }
        if (noRider > 0) {
            attentionRow(noRider, "Deliveries without a rider", "Waiting for the supplier to assign a rider",
                    "deliveries", "Unassigned");
        }
        if (pend > 0) {
            attentionRow(pend, "Membership applications", "Approve or deny on the Customers page",
                    "customers", "Pending Verification");
        }
        if (attention.getComponentCount() == 0) {
            JPanel clear = new JPanel(new BorderLayout(8, 0));
            clear.setOpaque(false);
            clear.setAlignmentX(LEFT_ALIGNMENT);
            clear.setBorder(new EmptyBorder(12, 8, 12, 8));
            JLabel ok = new JLabel("All operations clear — zero pending bottlenecks");
            ok.setFont(Theme.font(Font.BOLD, 12));
            ok.setForeground(Theme.successText());
            clear.add(ok, BorderLayout.CENTER);
            clear.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
            attention.add(clear);
        }
        attention.revalidate();
        attention.repaint();

        // Top 3 products sold (platform analytics)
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
            none.setForeground(Theme.muted());
            topProducts.add(none);
        }
        topProducts.revalidate();
        topProducts.repaint();

        logoStrip.removeAll();
        if (sups.isEmpty()) {
            JLabel none = new JLabel("No registered suppliers yet.");
            none.setFont(Theme.font(Font.PLAIN, 12));
            none.setForeground(Theme.muted());
            logoStrip.add(none);
        } else {
            for (Supplier s : sups) {
                logoStrip.add(logoTile(s));
            }
        }
        logoStrip.revalidate();

        Administrator admin = services.administrators.currentAdministrator();
        int hour = LocalTime.now().getHour();
        String part = hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening";
        String first = admin == null ? "" : ", " + admin.getFullName().split(" ")[0];
        greeting.setText(part + first);
        summary.setText(count(inactiveRiders.size(), "inactive rider") + ", "
                + count(flaggedClients.size(), "flagged client") + ", and "
                + count((int) pend, "membership review") + ".");
        revalidate();
        repaint();
    }

    private static String count(int n, String noun) {
        return n + " " + noun + (n == 1 ? "" : "s");
    }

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
            g2.setColor(Theme.surfaceAlt());
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
            g2.setColor(Theme.border());
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
            g2.setColor(Theme.muted());
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(text, 9, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }

    private static final class CountPill extends JComponent {
        private final String text;

        CountPill(long count) {
            this.text = String.valueOf(count);
            setPreferredSize(new Dimension(32, 24));
            setFont(Theme.mono(Font.BOLD, 12));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setColor(com.javarice.gwds.ui.theme.ThemePalette.withAlpha(Theme.warningText(), Theme.isDark() ? 36 : 22));
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 9, 9);
            g2.setColor(com.javarice.gwds.ui.theme.ThemePalette.withAlpha(Theme.warningText(), Theme.isDark() ? 90 : 70));
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 9, 9);
            g2.setColor(Theme.warningText());
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(text, (getWidth() - fm.stringWidth(text)) / 2, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }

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

    static final class StatCard extends Card {
        private final JLabel value = new JLabel("-");
        private final JLabel caption = new JLabel(" ");
        private final String title;
        private boolean hover;
        private Runnable action;

        StatCard(String title, String glyph) {
            super(new BorderLayout(14, 0), Theme.SPACE_MD);
            this.title = title;
            setBorder(new EmptyBorder(16, 18, 18, 16));
            JComponent badge = new JComponent() {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    java.awt.geom.RoundRectangle2D sq = new java.awt.geom.RoundRectangle2D.Float(
                            0.5f, 0.5f, 41f, 41f, 14f, 14f);
                    g2.setPaint(new java.awt.GradientPaint(0, 0, Theme.brandTint(),
                            42, 42, com.javarice.gwds.ui.theme.ThemePalette.withAlpha(Theme.brand(), Theme.isDark() ? 38 : 16)));
                    g2.fill(sq);
                    g2.setColor(com.javarice.gwds.ui.theme.ThemePalette.withAlpha(Theme.brand(), Theme.isDark() ? 86 : 52));
                    g2.draw(sq);
                    Glyphs.of(glyph, Theme.brand(), 20).paintIcon(this, g2, 11, 11);
                    g2.dispose();
                }
            };
            badge.setPreferredSize(new Dimension(42, 42));
            JPanel badgeWrap = new JPanel(new BorderLayout());
            badgeWrap.setOpaque(false);
            badgeWrap.add(badge, BorderLayout.NORTH);
            JPanel text = new JPanel(new BorderLayout(0, 2));
            text.setOpaque(false);
            JLabel t = new JLabel(title);
            t.setFont(Theme.font(Font.PLAIN, 13));
            t.setForeground(Theme.muted());
            value.setFont(Theme.mono(Font.BOLD, 25));
            value.setForeground(Theme.text());
            caption.setFont(Theme.font(Font.PLAIN, 12));
            caption.setForeground(Theme.muted());
            text.add(t, BorderLayout.NORTH);
            text.add(value, BorderLayout.CENTER);
            text.add(caption, BorderLayout.SOUTH);
            add(badgeWrap, BorderLayout.WEST);
            add(text, BorderLayout.CENTER);
        }

        void onClick(Runnable r) {
            this.action = r;
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setFocusable(true);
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
                    if (action != null) {
                        action.run();
                    }
                }
            });
            getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("ENTER"), "open");
            getActionMap().put("open", new javax.swing.AbstractAction() {
                @Override
                public void actionPerformed(java.awt.event.ActionEvent e) {
                    if (action != null) {
                        action.run();
                    }
                }
            });
        }

        @Override
        protected Color currentBorderColor() {
            if (hover) {
                return com.javarice.gwds.ui.theme.ThemePalette.withAlpha(
                        Theme.brand(), Theme.isDark() ? 140 : 120);
            }
            return super.currentBorderColor();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (hover) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(com.javarice.gwds.ui.theme.ThemePalette.withAlpha(Theme.brand(), Theme.isDark() ? 16 : 8));
                g2.fillRoundRect(1, 1, getWidth() - 2, getHeight() - 2, Theme.ARC_CARD, Theme.ARC_CARD);
                g2.dispose();
            }
        }

        void set(String v, String c) {
            value.setText(v);
            caption.setText(c);
            getAccessibleContext().setAccessibleName(title + ": " + v + (c == null || c.isBlank() ? "" : ", " + c));
        }
    }
}
