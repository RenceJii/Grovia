package com.javarice.gwds.service;

import com.javarice.gwds.data.DataStore;
import com.javarice.gwds.model.Order;
import com.javarice.gwds.model.OrderItem;
import com.javarice.gwds.model.OrderStatus;
import com.javarice.gwds.model.RestockTransaction;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.model.SupplierExpense;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Supplier operational expenses and financial aggregation (Revenue, Expenses, Net Income)
 * filterable by Day, Month, and Year.
 */
public class SupplierExpenseService {

    public enum Period {
        DAY("Day"),
        MONTH("Month"),
        YEAR("Year");

        private final String label;

        Period(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public record LedgerEntry(LocalDate date, String type, String reference, String description, double amount) {
    }

    public record FinancialSummary(double grossRevenue, double restockExpenses, double operationalExpenses,
                                   double totalExpenses, double netIncome,
                                   Map<String, Double> revenueSeries, List<LedgerEntry> entries) {
    }

    private final DataStore store;
    private final RoleGuard guard = new RoleGuard();

    public SupplierExpenseService(DataStore store) {
        this.store = store;
    }

    void configureGuard(java.util.function.Supplier<com.javarice.gwds.model.User> user, java.util.function.BooleanSupplier strict) {
        guard.configure(user, strict);
    }

    public SupplierExpense create(Supplier supplier, SupplierExpense draft) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireSupplier(supplier, "Only suppliers can record operational expenses.",
                    "You can only record expenses for your own supplier account.");
            Validators.require(supplier != null && store.suppliers().exists(supplier.getId()),
                    "Sign in as a supplier to record an expense.");
            Validators.require(draft != null, "No expense data was provided.");
            draft.setSupplier(supplier);
            draft.setCategory(Validators.requireText(draft.getCategory(), "Category", 60));
            draft.setDescription(Validators.optionalText(draft.getDescription(), "Description", 200));
            draft.setAmount(Validators.cents(draft.getAmount()));
            Validators.requireRange(draft.getAmount(), 0.01, 10_000_000, "Amount");
            Validators.requireSelected(draft.getExpenseDate(), "the expense date");
            Validators.require(!draft.getExpenseDate().isAfter(LocalDate.now()), "The expense date cannot be in the future.");
            return store.supplierExpenses().insert(draft);
        });
    }

    public List<SupplierExpense> expensesOf(Supplier supplier) {
        List<SupplierExpense> list = new ArrayList<>();
        for (SupplierExpense ex : store.supplierExpenses().findAll()) {
            if (supplier != null && ex.getSupplier() == supplier) {
                list.add(ex);
            }
        }
        list.sort(Comparator.comparing(SupplierExpense::getExpenseDate).reversed());
        return list;
    }

    public Optional<SupplierExpense> findById(int id) {
        return store.supplierExpenses().findById(id);
    }

    public SupplierExpense update(Supplier supplier, int id, SupplierExpense draft) throws ValidationException {
        return Tx.run(store, () -> {
            guard.requireSupplier(supplier, "Only suppliers can edit operational expenses.",
                    "You can only edit expenses belonging to your own supplier account.");
            SupplierExpense ex = store.supplierExpenses().findById(id)
                    .orElseThrow(() -> new ValidationException("Expense #" + id + " no longer exists."));
            Validators.require(supplier != null && ex.getSupplier() == supplier, "This expense does not belong to you.");
            Validators.require(draft != null, "No expense data was provided.");
            ex.setCategory(Validators.requireText(draft.getCategory(), "Category", 60));
            ex.setDescription(Validators.optionalText(draft.getDescription(), "Description", 200));
            double amt = Validators.cents(draft.getAmount());
            Validators.requireRange(amt, 0.01, 10_000_000, "Amount");
            ex.setAmount(amt);
            Validators.requireSelected(draft.getExpenseDate(), "the expense date");
            Validators.require(!draft.getExpenseDate().isAfter(LocalDate.now()), "The expense date cannot be in the future.");
            ex.setExpenseDate(draft.getExpenseDate());
            return ex;
        });
    }

    public void delete(Supplier supplier, int id) throws ValidationException {
        Tx.run(store, () -> {
            guard.requireSupplier(supplier, "Only suppliers can delete operational expenses.",
                    "You can only delete expenses belonging to your own supplier account.");
            SupplierExpense ex = store.supplierExpenses().findById(id)
                    .orElseThrow(() -> new ValidationException("Expense #" + id + " no longer exists."));
            Validators.require(supplier != null && ex.getSupplier() == supplier, "This expense does not belong to you.");
            store.supplierExpenses().delete(id);
            return null;
        });
    }

    public FinancialSummary financialSummary(Supplier supplier, Period period, LocalDate refDate) {
        LocalDate ref = refDate == null ? LocalDate.now() : refDate;
        Period p = period == null ? Period.MONTH : period;

        double grossRevenue = 0;
        double restockExpenses = 0;
        double operationalExpenses = 0;
        List<LedgerEntry> entries = new ArrayList<>();
        Map<String, Double> chart = initSeries(p, ref);

        for (Order o : store.orders().findAll()) {
            if (o.getStatus() == OrderStatus.CANCELLED
                    || (o.getDelivery() != null && o.getDelivery().getStatus() == com.javarice.gwds.model.DeliveryStatus.FAILED)) {
                continue;
            }
            LocalDate d = o.getOrderDate().toLocalDate();
            if (!inPeriod(d, p, ref)) {
                continue;
            }
            double orderRev = 0;
            int units = 0;
            for (OrderItem it : o.getItems()) {
                if (supplier != null && it.getProduct() != null && it.getProduct().getSupplier() == supplier) {
                    orderRev += it.getLineTotal();
                    units += it.getQuantity();
                }
            }
            if (orderRev > 0) {
                orderRev = Validators.cents(orderRev);
                grossRevenue += orderRev;
                String bucket = bucketKey(o, p);
                chart.merge(bucket, orderRev, Double::sum);
                entries.add(new LedgerEntry(d, "Revenue", o.getCode(),
                        units + " unit(s) to " + (o.getCustomer() == null ? "Client" : o.getCustomer().getFullName())
                                + " • " + o.getStatus(),
                        orderRev));
            }
        }

        for (RestockTransaction r : store.restocks().findAll()) {
            if (supplier == null || r.getSupplier() != supplier) {
                continue;
            }
            LocalDate d = r.getRestockDate();
            if (!inPeriod(d, p, ref)) {
                continue;
            }
            double cost = Validators.cents(r.getRestockCost());
            restockExpenses += cost;
            entries.add(new LedgerEntry(d, "Restock Expense", r.getCode(),
                    r.getQuantityAdded() + " × " + (r.getProduct() == null ? "Item" : r.getProduct().getName()),
                    -cost));
        }

        for (SupplierExpense ex : store.supplierExpenses().findAll()) {
            if (supplier == null || ex.getSupplier() != supplier) {
                continue;
            }
            LocalDate d = ex.getExpenseDate();
            if (!inPeriod(d, p, ref)) {
                continue;
            }
            double amt = Validators.cents(ex.getAmount());
            operationalExpenses += amt;
            entries.add(new LedgerEntry(d, "Operational Expense", ex.getCode(),
                    ex.getCategory() + (ex.getDescription().isBlank() ? "" : " — " + ex.getDescription()),
                    -amt));
        }

        grossRevenue = Validators.cents(grossRevenue);
        restockExpenses = Validators.cents(restockExpenses);
        operationalExpenses = Validators.cents(operationalExpenses);
        double totalExpenses = Validators.cents(restockExpenses + operationalExpenses);
        double netIncome = Validators.cents(grossRevenue - totalExpenses);
        entries.sort(Comparator.comparing(LedgerEntry::date).reversed());

        return new FinancialSummary(grossRevenue, restockExpenses, operationalExpenses, totalExpenses, netIncome, chart, entries);
    }

    private static boolean inPeriod(LocalDate d, Period p, LocalDate ref) {
        return switch (p) {
            case DAY -> d.equals(ref);
            case MONTH -> d.getYear() == ref.getYear() && d.getMonth() == ref.getMonth();
            case YEAR -> d.getYear() == ref.getYear();
        };
    }

    private static Map<String, Double> initSeries(Period p, LocalDate ref) {
        Map<String, Double> map = new LinkedHashMap<>();
        switch (p) {
            case DAY -> {
                map.put("Morning", 0.0);
                map.put("Afternoon", 0.0);
                map.put("Evening", 0.0);
            }
            case MONTH -> {
                int len = YearMonth.from(ref).lengthOfMonth();
                DateTimeFormatter fmt = DateTimeFormatter.ofPattern("d");
                for (int day = 1; day <= len; day++) {
                    map.put(LocalDate.of(ref.getYear(), ref.getMonth(), day).format(fmt), 0.0);
                }
            }
            case YEAR -> {
                for (Month m : Month.values()) {
                    map.put(m.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), 0.0);
                }
            }
        }
        return map;
    }

    private static String bucketKey(Order o, Period p) {
        return switch (p) {
            case DAY -> {
                int h = o.getOrderDate().getHour();
                yield h < 12 ? "Morning" : h < 18 ? "Afternoon" : "Evening";
            }
            case MONTH -> String.valueOf(o.getOrderDate().getDayOfMonth());
            case YEAR -> o.getOrderDate().getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
        };
    }
}
