package com.javarice.gwds.ui.pages;

import com.javarice.gwds.model.Product;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.model.SupplierExpense;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.SupplierExpenseService.FinancialSummary;
import com.javarice.gwds.service.SupplierExpenseService.LedgerEntry;
import com.javarice.gwds.service.SupplierExpenseService.Period;
import com.javarice.gwds.ui.common.Refreshable;
import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.components.BarChart;
import com.javarice.gwds.ui.components.Card;
import com.javarice.gwds.ui.components.Dialogs;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.FormDialog;
import com.javarice.gwds.ui.components.FormPanel;
import com.javarice.gwds.ui.components.RoundedPanel;
import com.javarice.gwds.ui.components.Toast;
import com.javarice.gwds.ui.table.Column;
import com.javarice.gwds.ui.table.FitTable;
import com.javarice.gwds.ui.table.RecordTableModel;
import com.javarice.gwds.ui.table.TableStyler;
import com.javarice.gwds.ui.theme.Theme;
import com.javarice.gwds.util.ExportUtil;
import com.javarice.gwds.util.Format;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

/**
 * Supplier Financial Dashboard: tracks gross sales Revenue, Expenses (restock + operational),
 * Net Income (Revenue - Expenses) by Day/Month/Year, proactive low-stock alerts, operational
 * expense editing/deletion, and CSV ledger exports.
 */
public class SupplierFinancialPanel extends JPanel implements Refreshable, Theme.Themed {

    private final Services services;
    private final Supplier supplier;
    private final java.util.function.Consumer<String> navigator;
    private final JComboBox<Period> periodCombo = Fields.combo(Arrays.asList(Period.values()));
    private final JLabel periodLabel = new JLabel();
    private final RoundedPanel lowStockBanner = new RoundedPanel(new BorderLayout(12, 0),
            Theme.accentTint(), Theme.warningText(), Theme.ARC_CARD, 12);
    private final JLabel lowStockLabel = new JLabel();
    private final JLabel revenueValue = new JLabel("—");
    private final JLabel revenueCaption = new JLabel("Gross sales of your products");
    private final JLabel expensesValue = new JLabel("—");
    private final JLabel expensesCaption = new JLabel("Restocks + operational costs");
    private final JLabel netIncomeValue = new JLabel("—");
    private final JLabel netIncomeCaption = new JLabel("Revenue minus expenses");
    private final BarChart chart = new BarChart(false, Format::peso);
    private final RecordTableModel<LedgerEntry> ledgerModel;
    private final JTable ledgerTable;
    private final JScrollPane ledgerScroll;
    private final CardLayout ledgerCards = new CardLayout();
    private final JPanel ledgerHolder = new JPanel(ledgerCards);
    private final AppButton editExpenseBtn = new AppButton("Edit Expense", AppButton.Variant.SECONDARY).compact();
    private final AppButton deleteExpenseBtn = new AppButton("Delete", AppButton.Variant.DANGER).compact();
    private LocalDate refDate = LocalDate.now();

    public SupplierFinancialPanel(Services services, Supplier supplier) {
        this(services, supplier, null);
    }

    public SupplierFinancialPanel(Services services, Supplier supplier, java.util.function.Consumer<String> navigator) {
        this.services = services;
        this.supplier = supplier;
        this.navigator = navigator;
        setLayout(new BorderLayout(0, 14));
        setOpaque(false);
        setBorder(new EmptyBorder(22, Theme.SPACE_XL, 18, Theme.SPACE_XL));

        // ---- header + controls
        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setOpaque(false);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Supplier Financial Dashboard");
        title.setFont(Theme.display(28));
        title.setForeground(Theme.text());
        JLabel desc = new JLabel("Track Revenue, Expenses (restocks & operational), and Net Income by Day, Month, or Year.");
        desc.setFont(Theme.font(Font.PLAIN, 13));
        desc.setForeground(Theme.muted());
        titles.add(title);
        titles.add(Box.createVerticalStrut(3));
        titles.add(desc);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        controls.setOpaque(false);
        periodCombo.setName("supplier.financial.period");
        periodCombo.setSelectedItem(Period.MONTH);
        periodCombo.setPreferredSize(new Dimension(105, 36));
        AppButton prev = new AppButton("Prev", AppButton.Variant.SECONDARY).compact();
        AppButton today = new AppButton("Current", AppButton.Variant.SECONDARY).compact();
        AppButton next = new AppButton("Next", AppButton.Variant.SECONDARY).compact();
        AppButton addExpense = new AppButton("+ Record Expense", AppButton.Variant.ACCENT);
        addExpense.setName("supplier.financial.addExpense");
        periodLabel.setFont(Theme.font(Font.BOLD, 13));
        periodLabel.setForeground(Theme.text());

        controls.add(periodCombo);
        controls.add(prev);
        controls.add(periodLabel);
        controls.add(next);
        controls.add(today);
        controls.add(addExpense);

        header.add(titles, BorderLayout.CENTER);
        header.add(controls, BorderLayout.EAST);

        // ---- low-stock proactive alert strip
        lowStockLabel.setFont(Theme.font(Font.BOLD, 12));
        lowStockLabel.setForeground(Theme.warningText());
        lowStockBanner.add(lowStockLabel, BorderLayout.CENTER);
        if (navigator != null) {
            AppButton openProducts = new AppButton("Review Low Stock", AppButton.Variant.SECONDARY).compact();
            openProducts.addActionListener(e -> navigator.accept("products"));
            lowStockBanner.add(openProducts, BorderLayout.EAST);
        }
        lowStockBanner.setMaximumSize(new Dimension(Integer.MAX_VALUE, 52));
        lowStockBanner.setVisible(false);

        // ---- KPI cards
        JPanel kpis = new JPanel(new GridLayout(1, 3, Theme.SPACE_MD, 0));
        kpis.setOpaque(false);
        revenueValue.setName("supplier.financial.revenue");
        expensesValue.setName("supplier.financial.expenses");
        netIncomeValue.setName("supplier.financial.netIncome");
        kpis.add(kpiCard("Revenue", "money", revenueValue, revenueCaption, Theme::brand));
        kpis.add(kpiCard("Expenses", "restocks", expensesValue, expensesCaption, Theme::warningText));
        kpis.add(kpiCard("Net Income", "sales", netIncomeValue, netIncomeCaption, Theme::successText));
        kpis.setMaximumSize(new Dimension(Integer.MAX_VALUE, 128));

        // ---- chart + ledger
        Card chartCard = new Card(new BorderLayout(0, 10), 18);
        JLabel chartTitle = new JLabel("Revenue breakdown");
        chartTitle.setFont(Theme.font(Font.BOLD, 15));
        chartTitle.setForeground(Theme.text());
        chartCard.add(chartTitle, BorderLayout.NORTH);
        chart.setPreferredSize(new Dimension(300, 210));
        chartCard.add(chart, BorderLayout.CENTER);
        chartCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 270));

        ledgerModel = new RecordTableModel<>(List.of(
                Column.of("Date", Column.Kind.DATE, 105, LedgerEntry::date),
                Column.of("Type", Column.Kind.STATUS, 150, LedgerEntry::type),
                Column.text("Reference", 100, LedgerEntry::reference),
                Column.text("Description", 340, LedgerEntry::description),
                Column.of("Amount", Column.Kind.CURRENCY, 130, LedgerEntry::amount)));
        ledgerTable = new FitTable(ledgerModel);
        ledgerTable.setName("supplier.financial.table");
        TableStyler.apply(ledgerTable, ledgerModel.getColumns());
        ledgerScroll = new JScrollPane(ledgerTable);
        ledgerScroll.setBorder(BorderFactory.createLineBorder(Theme.border()));
        TableStyler.styleScrollPane(ledgerScroll);
        ledgerScroll.setPreferredSize(new Dimension(300, 230));

        JLabel emptyLedger = new JLabel("No revenue, restock, or expense entries in this period.", SwingConstants.CENTER);
        emptyLedger.setFont(Theme.font(Font.PLAIN, 13));
        emptyLedger.setForeground(Theme.muted());
        emptyLedger.setPreferredSize(new Dimension(300, 160));
        ledgerHolder.setOpaque(false);
        ledgerHolder.add(ledgerScroll, "table");
        ledgerHolder.add(emptyLedger, "empty");

        Card ledgerCard = new Card(new BorderLayout(0, 10), 18);
        JPanel ledgerHead = new JPanel(new BorderLayout());
        ledgerHead.setOpaque(false);
        JLabel ledgerTitle = new JLabel("Transactions in selected period");
        ledgerTitle.setFont(Theme.font(Font.BOLD, 15));
        ledgerTitle.setForeground(Theme.text());
        JPanel ledgerActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        ledgerActions.setOpaque(false);
        editExpenseBtn.setEnabled(false);
        deleteExpenseBtn.setEnabled(false);
        AppButton exportCsv = new AppButton("Export CSV", AppButton.Variant.SECONDARY).compact();
        exportCsv.addActionListener(e -> ExportUtil.exportTableToCsv(this, ledgerTable, "supplier-ledger"));
        ledgerActions.add(editExpenseBtn);
        ledgerActions.add(deleteExpenseBtn);
        ledgerActions.add(exportCsv);
        ledgerHead.add(ledgerTitle, BorderLayout.WEST);
        ledgerHead.add(ledgerActions, BorderLayout.EAST);
        ledgerCard.add(ledgerHead, BorderLayout.NORTH);
        ledgerCard.add(ledgerHolder, BorderLayout.CENTER);

        class ScrollBody extends JPanel implements Scrollable {
            ScrollBody() {
                setOpaque(false);
                setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            }

            @Override
            public Dimension getPreferredScrollableViewportSize() {
                return getPreferredSize();
            }

            @Override
            public int getScrollableUnitIncrement(Rectangle r, int o, int d) {
                return 20;
            }

            @Override
            public int getScrollableBlockIncrement(Rectangle r, int o, int d) {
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
        ScrollBody body = new ScrollBody();
        body.add(lowStockBanner);
        body.add(Box.createVerticalStrut(10));
        body.add(kpis);
        body.add(Box.createVerticalStrut(Theme.SPACE_MD));
        body.add(chartCard);
        body.add(Box.createVerticalStrut(Theme.SPACE_MD));
        body.add(ledgerCard);

        JScrollPane pageScroll = new JScrollPane(body);
        Theme.stripScrollPaneChrome(pageScroll);
        pageScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        pageScroll.getVerticalScrollBar().setUnitIncrement(20);

        add(header, BorderLayout.NORTH);
        add(pageScroll, BorderLayout.CENTER);

        periodCombo.addActionListener(e -> refresh());
        prev.addActionListener(e -> {
            step(-1);
            refresh();
        });
        next.addActionListener(e -> {
            step(1);
            refresh();
        });
        today.addActionListener(e -> {
            refDate = LocalDate.now();
            refresh();
        });
        addExpense.addActionListener(e -> openExpenseDialog(null));
        ledgerTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                boolean isOp = selectedOperationalExpense() != null;
                editExpenseBtn.setEnabled(isOp);
                deleteExpenseBtn.setEnabled(isOp);
            }
        });
        editExpenseBtn.addActionListener(e -> {
            SupplierExpense ex = selectedOperationalExpense();
            if (ex != null) {
                openExpenseDialog(ex);
            }
        });
        deleteExpenseBtn.addActionListener(e -> deleteSelectedExpense());

        refresh();
    }

    private SupplierExpense selectedOperationalExpense() {
        int row = ledgerTable.getSelectedRow();
        if (row < 0) {
            return null;
        }
        LedgerEntry entry = ledgerModel.getRow(ledgerTable.convertRowIndexToModel(row));
        if (!"Operational Expense".equals(entry.type())) {
            return null;
        }
        for (SupplierExpense ex : services.expenses.expensesOf(supplier)) {
            if (ex.getCode().equals(entry.reference())) {
                return ex;
            }
        }
        return null;
    }

    private void deleteSelectedExpense() {
        SupplierExpense ex = selectedOperationalExpense();
        if (ex == null) {
            return;
        }
        if (!Dialogs.confirm(SwingUtilities.getWindowAncestor(this), "Delete Expense",
                "Delete operational expense " + ex.getCode() + " (" + Format.peso(ex.getAmount()) + ")?", "Delete")) {
            return;
        }
        com.javarice.gwds.ui.common.UiAsync.run(this, services.savesToDatabase(),
                () -> {
                    services.expenses.delete(supplier, ex.getId());
                    return Boolean.TRUE;
                },
                ok -> {
                    refresh();
                    Toast.success(this, "Operational expense " + ex.getCode() + " deleted.");
                },
                err -> Dialogs.error(SwingUtilities.getWindowAncestor(this), "Delete Expense", err.getMessage()),
                null,
                deleteExpenseBtn);
    }

    private static Card kpiCard(String title, String glyph, JLabel value, JLabel caption,
                                java.util.function.Supplier<Color> accent) {
        Card c = new Card(new BorderLayout(14, 0), Theme.SPACE_MD);
        c.setBorder(new javax.swing.border.EmptyBorder(16, 18, 16, 18));
        c.setAccentBar(accent);
        javax.swing.JComponent badge = new javax.swing.JComponent() {
            @Override
            protected void paintComponent(java.awt.Graphics g) {
                java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
                g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                Color ac = accent.get();
                java.awt.geom.RoundRectangle2D sq = new java.awt.geom.RoundRectangle2D.Float(
                        0.5f, 0.5f, 41f, 41f, 14f, 14f);
                g2.setPaint(new java.awt.GradientPaint(0, 0,
                        com.javarice.gwds.ui.theme.ThemePalette.withAlpha(ac, Theme.isDark() ? 42 : 24),
                        42, 42,
                        com.javarice.gwds.ui.theme.ThemePalette.withAlpha(ac, Theme.isDark() ? 20 : 10)));
                g2.fill(sq);
                g2.setColor(com.javarice.gwds.ui.theme.ThemePalette.withAlpha(ac, Theme.isDark() ? 90 : 56));
                g2.draw(sq);
                com.javarice.gwds.ui.components.Glyphs.of(glyph, ac, 20).paintIcon(this, g2, 11, 11);
                g2.dispose();
            }
        };
        badge.setPreferredSize(new Dimension(42, 42));
        JPanel badgeWrap = new JPanel(new BorderLayout());
        badgeWrap.setOpaque(false);
        badgeWrap.add(badge, BorderLayout.NORTH);

        JPanel text = new JPanel(new BorderLayout(0, 3));
        text.setOpaque(false);
        JLabel t = new JLabel(title);
        t.setFont(Theme.font(Font.BOLD, 13));
        t.setForeground(Theme.muted());
        value.setFont(Theme.mono(Font.BOLD, 24));
        value.setForeground(accent.get());
        caption.setFont(Theme.font(Font.PLAIN, 12));
        caption.setForeground(Theme.muted());
        text.add(t, BorderLayout.NORTH);
        text.add(value, BorderLayout.CENTER);
        text.add(caption, BorderLayout.SOUTH);
        c.add(badgeWrap, BorderLayout.WEST);
        c.add(text, BorderLayout.CENTER);
        return c;
    }

    private void step(int delta) {
        Period p = selectedPeriod();
        refDate = switch (p) {
            case DAY -> refDate.plusDays(delta);
            case MONTH -> refDate.plusMonths(delta);
            case YEAR -> refDate.plusYears(delta);
        };
    }

    private Period selectedPeriod() {
        Period p = (Period) periodCombo.getSelectedItem();
        return p == null ? Period.MONTH : p;
    }

    private void openExpenseDialog(SupplierExpense existing) {
        boolean edit = existing != null;
        FormPanel form = new FormPanel(2);
        JComboBox<String> category = form.addField("Category", Fields.combo(
                Arrays.asList("Packaging & Supplies", "Utilities", "Warehouse & Storage", "Spoilage / Loss", "Other")), true);
        category.setEditable(true);
        if (edit) {
            category.setSelectedItem(existing.getCategory());
        }
        JTextField amount = form.addField("Amount (₱)", Fields.text(edit ? Format.number(existing.getAmount()) : ""), true);
        JTextField date = form.addField("Expense Date",
                Fields.text((edit ? existing.getExpenseDate() : LocalDate.now()).toString()), true, 1, "YYYY-MM-DD");
        JTextField description = form.addField("Description", Fields.text(edit ? existing.getDescription() : ""), false);

        FormDialog dlg = new FormDialog(SwingUtilities.getWindowAncestor(this),
                edit ? "Edit Expense " + existing.getCode() : "Record Operational Expense",
                (edit ? "Update operational expense details under " : "Log an expense under ") + supplier.getCompanyName() + ".",
                form, edit ? "Save Changes" : "Save Expense");
        dlg.setAsync(services.savesToDatabase());
        dlg.setSaveAction(() -> {
            SupplierExpense ex = new SupplierExpense();
            Object cat = category.getEditor().getItem();
            ex.setCategory(cat == null ? "" : cat.toString().trim());
            ex.setAmount(Fields.parseDouble(amount, "Amount"));
            ex.setExpenseDate(Fields.parseDate(date, "Expense date"));
            ex.setDescription(Fields.value(description));
            if (edit) {
                services.expenses.update(supplier, existing.getId(), ex);
            } else {
                services.expenses.create(supplier, ex);
            }
        });
        if (dlg.open()) {
            refresh();
            Toast.success(this, edit ? "Operational expense updated." : "Operational expense recorded.");
        }
    }

    @Override
    public void refresh() {
        List<Product> lowStock = services.products.productsOf(supplier).stream()
                .filter(Product::isLowStock)
                .collect(Collectors.toList());
        if (!lowStock.isEmpty()) {
            String names = lowStock.stream().limit(3).map(p -> p.getName() + " (" + p.getStockQuantity() + ")")
                    .collect(Collectors.joining(", "));
            lowStockLabel.setText("Low Stock Alert: " + lowStock.size() + " SKU(s) at or below reorder level — " + names
                    + (lowStock.size() > 3 ? " +" + (lowStock.size() - 3) + " more" : ""));
            lowStockBanner.setVisible(true);
        } else {
            lowStockBanner.setVisible(false);
        }

        Period p = selectedPeriod();
        periodLabel.setText(switch (p) {
            case DAY -> refDate.format(DateTimeFormatter.ofPattern("MMM d, yyyy"));
            case MONTH -> refDate.format(DateTimeFormatter.ofPattern("MMMM yyyy"));
            case YEAR -> String.valueOf(refDate.getYear());
        });
        FinancialSummary summary = services.expenses.financialSummary(supplier, p, refDate);
        revenueValue.setText(Format.peso(summary.grossRevenue()));
        expensesValue.setText(Format.peso(summary.totalExpenses()));
        expensesCaption.setText("Restocks " + Format.peso(summary.restockExpenses())
                + " + Ops " + Format.peso(summary.operationalExpenses()));
        revenueValue.setForeground(Theme.brand());
        expensesValue.setForeground(Theme.warningText());
        netIncomeValue.setText(Format.peso(summary.netIncome()));
        netIncomeValue.setForeground(summary.netIncome() >= 0 ? Theme.successText() : Theme.dangerText());
        chart.setData(summary.revenueSeries());
        ledgerModel.setRows(summary.entries());
        ledgerCards.show(ledgerHolder, summary.entries().isEmpty() ? "empty" : "table");
        editExpenseBtn.setEnabled(false);
        deleteExpenseBtn.setEnabled(false);
        revalidate();
        repaint();
    }

    @Override
    public void refreshTheme() {
        ledgerTable.setBackground(Theme.surface());
        ledgerScroll.setBorder(BorderFactory.createLineBorder(Theme.border()));
        TableStyler.styleScrollPane(ledgerScroll);
        lowStockBanner.setFill(Theme.accentTint());
        lowStockBanner.setBorderColor(Theme.warningText());
        lowStockLabel.setForeground(Theme.warningText());
        refresh();
    }
}
