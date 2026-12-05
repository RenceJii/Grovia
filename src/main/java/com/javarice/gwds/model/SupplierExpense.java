package com.javarice.gwds.model;

import java.time.LocalDate;

/**
 * Operational expense recorded by a supplier (packaging, utilities, storage, logistics, etc.),
 * combined with restock costs in the Supplier Financial Dashboard.
 */
public class SupplierExpense implements Identifiable {

    private int expenseId;
    private Supplier supplier;
    private String category = "";
    private String description = "";
    private double amount;
    private LocalDate expenseDate = LocalDate.now();

    public SupplierExpense() {
    }

    @Override
    public int getId() {
        return expenseId;
    }

    @Override
    public void setId(int id) {
        this.expenseId = id;
    }

    public String getCode() {
        return "EXP-" + expenseId;
    }

    public Supplier getSupplier() {
        return supplier;
    }

    public void setSupplier(Supplier supplier) {
        this.supplier = supplier;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }

    public LocalDate getExpenseDate() {
        return expenseDate;
    }

    public void setExpenseDate(LocalDate expenseDate) {
        this.expenseDate = expenseDate;
    }
}
