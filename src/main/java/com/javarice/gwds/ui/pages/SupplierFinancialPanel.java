package com.javarice.gwds.ui.pages;

import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.model.SupplierExpense;
import com.javarice.gwds.service.Services;
import com.javarice.gwds.service.SupplierExpenseService;
import com.javarice.gwds.service.SupplierExpenseService.FinancialSummary;
import com.javarice.gwds.service.SupplierExpenseService.LedgerEntry;
import com.javarice.gwds.service.SupplierExpenseService.Period;
import com.javarice.gwds.ui.common.Refreshable;
import com.javarice.gwds.ui.components.AppButton;
import com.javarice.gwds.ui.components.BarChart;
import com.javarice.gwds.ui.components.Card;
import com.javarice.gwds.ui.components.Fields;
import com.javarice.gwds.ui.components.FormDialog;
import com.javarice.gwds.ui.components.FormPanel;
import com.javarice.gwds.ui.components.Toast;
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
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

/**
 * Supplier Financial Dashboard: tracks gross sales Revenue, Expenses (restock + operational),
 * and Net Income (Revenue - Expenses) filterable by Day, Month, and Year.
 */
public class SupplierFinancialPanel extends JPanel implements Refreshable, Theme.Themed {

    private final Services services;
    private final Supplier supplier;
    private final JComboBox<Period> periodCombo = Fields.combo(Arrays.asList(Period.values()));
    private final JLabel periodLabel = new JLabel();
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
    private LocalDate refDate = LocalDate.now();

    public SupplierFinancialPanel(Services services, Supplier supplier) {
        this.services = services;
        this.supplier = supplier;
        setLayout(new BorderLayout(0, 16));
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
        title.setForeground(Theme.TEXT);
        JLabel desc = new JLabel("Track Revenue, Expenses (restocks & operational), and Net Income by Day, Month, or Year.");
        desc.setFont(Theme.font(Font.PLAIN, 13));
        desc.setForeground(Theme.MUTED);
        titles.add(title);
        titles.add(Box.createVerticalStrut(3));
        titles.add(desc);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        controls.setOpaque(false);
        periodCombo.setName("supplier.financial.period");
        periodCombo.setSelectedItem(Period.MONTH);
        periodCombo.setPreferredSize(new Dimension(110, 36));
        AppButton prev = new AppButton("Prev", AppButton.Variant.SECONDARY).compact();
        AppButton today = new AppButton("Current", AppButton.Variant.SECONDARY).compact();
        AppButton next = new AppButton("Next", AppButton.Variant.SECONDARY).compact();
        AppButton addExpense = new AppButton("+ Record Expense", AppButton.Variant.ACCENT);
        addExpense.setName("supplier.financial.addExpense");
        periodLabel.setFont(Theme.font(Font.BOLD, 13));
        periodLabel.setForeground(Theme.TEXT);

        controls.add(periodCombo);
        controls.add(prev);
        controls.add(periodLabel);
        controls.add(next);
        controls.add(today);
        controls.add(addExpense);

        header.add(titles, BorderLayout.CENTER);
        header.add(controls, BorderLayout.EAST);

        // ---- KPI cards
        JPanel kpis = new JPanel(new GridLayout(1, 3, Theme.SPACE_MD, 0));
        kpis.setOpaque(false);
        revenueValue.setName("supplier.financial.revenue");
        expensesValue.setName("supplier.financial.expenses");
        netIncomeValue.setName("supplier.financial.netIncome");
        kpis.add(kpiCard("Revenue", revenueValue, revenueCaption, Theme.brand()));
        kpis.add(kpiCard("Expenses", expensesValue, expensesCaption, Theme.warningText()));
        kpis.add(kpiCard("Net Income", netIncomeValue, netIncomeCaption, Theme.successText()));

        // ---- chart + ledger
        Card chartCard = new Card(new BorderLayout(0, 10), 18);
        JLabel chartTitle = new JLabel("Revenue breakdown");
        chartTitle.setFont(Theme.font(Font.BOLD, 15));
        chartTitle.setForeground(Theme.TEXT);
        chartCard.add(chartTitle, BorderLayout.NORTH);
        chart.setPreferredSize(new Dimension(300, 210));
        chartCard.add(chart, BorderLayout.CENTER);

        ledgerModel = new RecordTableModel<>(List.of(
                Column.of("Date", Column.Kind.DATE, 105, LedgerEntry::date),
                Column.of("Type", Column.Kind.STATUS, 145, LedgerEntry::type),
                Column.text("Reference", 100, LedgerEntry::reference),
                Column.text("Description", 340, LedgerEntry::description),
                Column.of("Amount", Column.Kind.CURRENCY, 130, LedgerEntry::amount)));
        ledgerTable = new FitTable(ledgerModel);
        ledgerTable.setName("supplier.financial.table");
        TableStyler.apply(ledgerTable, ledgerModel.getColumns());
        ledgerScroll = new JScrollPane(ledgerTable);
        ledgerScroll.setBorder(BorderFactory.createLineBorder(Theme.border()));
        ledgerScroll.getViewport().setBackground(Theme.surface());
        ledgerScroll.setPreferredSize(new Dimension(300, 220));

        Card ledgerCard = new Card(new BorderLayout(0, 10), 18);
        JLabel ledgerTitle = new JLabel("Transactions in selected period");
        ledgerTitle.setFont(Theme.font(Font.BOLD, 15));
        ledgerTitle.setForeground(Theme.TEXT);
        ledgerCard.add(ledgerTitle, BorderLayout.NORTH);
        ledgerCard.add(ledgerScroll, BorderLayout.CENTER);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.add(kpis);
        body.add(Box.createVerticalStrut(Theme.SPACE_MD));
        body.add(chartCard);
        body.add(Box.createVerticalStrut(Theme.SPACE_MD));
        body.add(ledgerCard);

        JScrollPane pageScroll = new JScrollPane(body);
        pageScroll.setBorder(BorderFactory.createEmptyBorder());
        pageScroll.setOpaque(false);
        pageScroll.getViewport().setOpaque(false);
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
        addExpense.addActionListener(e -> recordExpense());

        refresh();
    }

    private static Card kpiCard(String title, JLabel value, JLabel caption, Color accent) {
        Card c = new Card(null, 18);
        c.setAccentBar(accent);
        c.setLayout(new BoxLayout(c, BoxLayout.Y_AXIS));
        JLabel t = new JLabel(title);
        t.setFont(Theme.font(Font.BOLD, 13));
        t.setForeground(Theme.MUTED);
        value.setFont(Theme.mono(Font.BOLD, 28));
        value.setForeground(accent);
        caption.setFont(Theme.font(Font.PLAIN, 12));
        caption.setForeground(Theme.MUTED);
        c.add(t);
        c.add(Box.createVerticalStrut(6));
        c.add(value);
        c.add(Box.createVerticalStrut(4));
        c.add(caption);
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

    private void recordExpense() {
        FormPanel form = new FormPanel(2);
        JComboBox<String> category = form.addField("Category", Fields.combo(
                Arrays.asList("Packaging & Supplies", "Utilities", "Warehouse & Storage", "Spoilage / Loss", "Other")), true);
        category.setEditable(true);
        JTextField amount = form.addField("Amount (₱)", Fields.text(""), true);
        JTextField date = form.addField("Expense Date", Fields.text(LocalDate.now().toString()), true, 1, "YYYY-MM-DD");
        JTextField description = form.addField("Description", Fields.text(""), false);

        FormDialog dlg = new FormDialog(SwingUtilities.getWindowAncestor(this), "Record Operational Expense",
                "Log an expense under " + supplier.getCompanyName() + ".", form, "Save Expense");
        dlg.setSaveAction(() -> {
            SupplierExpense ex = new SupplierExpense();
            Object cat = category.getEditor().getItem();
            ex.setCategory(cat == null ? "" : cat.toString().trim());
            ex.setAmount(Fields.parseDouble(amount, "Amount"));
            ex.setExpenseDate(Fields.parseDate(date, "Expense date"));
            ex.setDescription(Fields.value(description));
            services.expenses.create(supplier, ex);
        });
        if (dlg.open()) {
            refresh();
            Toast.success(this, "Operational expense recorded.");
        }
    }

    @Override
    public void refresh() {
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
        revalidate();
        repaint();
    }

    @Override
    public void refreshTheme() {
        ledgerTable.setBackground(Theme.surface());
        ledgerScroll.setBorder(BorderFactory.createLineBorder(Theme.border()));
        ledgerScroll.getViewport().setBackground(Theme.surface());
        refresh();
    }
}
