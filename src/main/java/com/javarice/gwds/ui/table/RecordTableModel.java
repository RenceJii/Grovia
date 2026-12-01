package com.javarice.gwds.ui.table;

import java.util.ArrayList;
import java.util.List;
import javax.swing.table.AbstractTableModel;

/**
 * Generic read-only Swing table model backed by a list of records.
 * {@link #setRows(List)} replaces the contents with a fresh copy of the in-memory collection.
 */
public class RecordTableModel<T> extends AbstractTableModel {

    private final List<Column<T>> columns;
    private final List<T> rows = new ArrayList<>();

    public RecordTableModel(List<Column<T>> columns) {
        this.columns = columns;
    }

    public void setRows(List<T> data) {
        rows.clear();
        rows.addAll(data);
        fireTableDataChanged();
    }

    public T getRow(int modelIndex) {
        return rows.get(modelIndex);
    }

    public int indexOf(T record) {
        return rows.indexOf(record);
    }

    public List<T> getRows() {
        return new ArrayList<>(rows);
    }

    public List<Column<T>> getColumns() {
        return columns;
    }

    @Override
    public int getRowCount() {
        return rows.size();
    }

    @Override
    public int getColumnCount() {
        return columns.size();
    }

    @Override
    public String getColumnName(int column) {
        return columns.get(column).header();
    }

    @Override
    public Class<?> getColumnClass(int column) {
        return columns.get(column).type();
    }

    @Override
    public Object getValueAt(int row, int column) {
        return columns.get(column).value(rows.get(row));
    }

    @Override
    public boolean isCellEditable(int row, int column) {
        return false;
    }
}
